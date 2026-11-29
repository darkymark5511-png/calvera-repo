package com.example.core

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Encrypts and decrypts local career save payloads with AES-256-GCM.
 * Uses AndroidKeyStore ("CalveraSaveKey") on Android devices, and automatically
 * falls back to an app-scoped key derivation in local JVM test environments where
 * the AndroidKeyStore provider is unavailable.
 */
object SaveCrypto {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "CalveraSaveKey"
    private const val CIPHER_TRANSFORM = "AES/GCM/NoPadding"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private val MAGIC_HEADER = "CVRSv1".toByteArray(StandardCharsets.US_ASCII)
    private val secureRandom = SecureRandom()

    fun encryptString(plaintext: String, scopeDir: File): ByteArray {
        val plainBytes = plaintext.toByteArray(StandardCharsets.UTF_8)
        val key = resolveSecretKey(scopeDir)
        val cipher = Cipher.getInstance(CIPHER_TRANSFORM)
        return try {
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(plainBytes)
            packPayload(iv, ciphertext)
        } catch (_: Throwable) {
            // Re-init with explicit random IV when non-KeyStore provider is used.
            val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
            val fallbackKey = fallbackAesKey(scopeDir)
            cipher.init(Cipher.ENCRYPT_MODE, fallbackKey, GCMParameterSpec(TAG_BITS, iv))
            val ciphertext = cipher.doFinal(plainBytes)
            packPayload(iv, ciphertext)
        }
    }

    fun decryptString(blob: ByteArray, scopeDir: File): String? {
        if (blob.size <= MAGIC_HEADER.size + IV_BYTES + 16) return null
        for (i in MAGIC_HEADER.indices) {
            if (blob[i] != MAGIC_HEADER[i]) return null
        }
        val ivStart = MAGIC_HEADER.size
        val iv = blob.copyOfRange(ivStart, ivStart + IV_BYTES)
        val ciphertext = blob.copyOfRange(ivStart + IV_BYTES, blob.size)
        val spec = GCMParameterSpec(TAG_BITS, iv)
        return try {
            val key = resolveSecretKey(scopeDir)
            val cipher = Cipher.getInstance(CIPHER_TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, key, spec)
            String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
        } catch (_: Throwable) {
            runCatching {
                val fallback = fallbackAesKey(scopeDir)
                val cipher = Cipher.getInstance(CIPHER_TRANSFORM)
                cipher.init(Cipher.DECRYPT_MODE, fallback, spec)
                String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
            }.getOrNull()
        }
    }

    private fun packPayload(iv: ByteArray, ciphertext: ByteArray): ByteArray {
        val out = ByteArray(MAGIC_HEADER.size + iv.size + ciphertext.size)
        System.arraycopy(MAGIC_HEADER, 0, out, 0, MAGIC_HEADER.size)
        System.arraycopy(iv, 0, out, MAGIC_HEADER.size, iv.size)
        System.arraycopy(ciphertext, 0, out, MAGIC_HEADER.size + iv.size, ciphertext.size)
        return out
    }

    private fun resolveSecretKey(scopeDir: File): SecretKey {
        return try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE)
            ks.load(null)
            val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing
            val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            gen.init(spec)
            gen.generateKey()
        } catch (_: Throwable) {
            fallbackAesKey(scopeDir)
        }
    }

    private fun fallbackAesKey(scopeDir: File): SecretKey {
        val keyFile = File(scopeDir, ".calvera_kwrap")
        val seedMaterial = if (keyFile.exists()) {
            keyFile.readBytes()
        } else {
            val randomBytes = ByteArray(32).also { secureRandom.nextBytes(it) }
            runCatching {
                if (!scopeDir.exists()) scopeDir.mkdirs()
                keyFile.writeBytes(randomBytes)
            }
            randomBytes
        }
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update("CalveraResponseOfflineVault".toByteArray(StandardCharsets.UTF_8))
        digest.update(scopeDir.absolutePath.toByteArray(StandardCharsets.UTF_8))
        val derived = digest.digest(seedMaterial)
        return SecretKeySpec(derived, "AES")
    }
}
