package com.example.firebase

import java.security.MessageDigest

object AdminBootstrap {
    const val BOOTSTRAPPED_ADMIN_EMAIL = "imamrahmayadi1650@gmail.com"

    fun isBootstrappedAdminEmail(email: String?, emailVerified: Boolean): Boolean {
        return emailVerified && email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
    }

    fun isValidNewPasscode(passcode: String, confirm: String): Boolean {
        return passcode.length >= 8 && passcode == confirm && passcode.any { !it.isWhitespace() }
    }

    fun hashPasscode(uid: String, passcode: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "calvera_admin_${uid}_${passcode}".toByteArray(Charsets.UTF_8)
        val bytes = digest.digest(input)
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val hex = (b.toInt() and 0xFF).toString(16)
            if (hex.length == 1) sb.append('0')
            sb.append(hex)
        }
        return sb.toString()
    }
}
