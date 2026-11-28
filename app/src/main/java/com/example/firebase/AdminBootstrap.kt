package com.example.firebase

import java.security.MessageDigest
import java.security.SecureRandom

object AdminBootstrap {
    const val BOOTSTRAPPED_ADMIN_EMAIL = "imamrahmayadi1650@gmail.com"
    private val secureRandom = SecureRandom()

    fun isBootstrappedAdminEmail(email: String?, emailVerified: Boolean): Boolean {
        return emailVerified && email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
    }

    fun isValidUsername(username: String): Boolean {
        val trimmed = username.trim()
        return trimmed.length in 3..32 && trimmed.none { it.isWhitespace() }
    }

    fun isValidNewPasscode(passcode: String, confirm: String): Boolean {
        return passcode.length >= 8 && passcode == confirm && passcode.any { !it.isWhitespace() }
    }

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        secureRandom.nextBytes(bytes)
        return toHex(bytes)
    }

    fun hashPasscode(saltOrUid: String, passcode: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "calvera_admin_${saltOrUid}_${passcode}".toByteArray(Charsets.UTF_8)
        return toHex(digest.digest(input))
    }

    fun verifyPasscode(saltOrUid: String, passcode: String, expectedHash: String): Boolean {
        if (saltOrUid.isBlank() || passcode.isEmpty() || expectedHash.isBlank()) return false
        val actual = hashPasscode(saltOrUid, passcode).toByteArray(Charsets.UTF_8)
        val expected = expectedHash.toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(actual, expected)
    }

    private fun toHex(bytes: ByteArray): String {
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val hex = (b.toInt() and 0xFF).toString(16)
            if (hex.length == 1) sb.append('0')
            sb.append(hex)
        }
        return sb.toString()
    }
}
