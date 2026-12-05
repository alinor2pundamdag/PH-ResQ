package com.phresq.vanguard.data.security

import android.content.Context
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** PBKDF2-HMAC-SHA256 with per-PIN random salt. Stored as salt:hash hex in prefs. */
object PinVault {
    private const val ITERATIONS = 120_000
    private const val P = "phresq_pin_vault"
    private const val REAL = "real"; private const val DURESS = "duress"; private const val SALT = "salt"

    fun set(context: Context, which: String, pin: String) {
        val prefs = context.getSharedPreferences(P, Context.MODE_PRIVATE)
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltHex = hex(salt)
        prefs.edit().putString(which, PBKDF2(pin, saltHex)).putString("${which}_$SALT", saltHex).apply()
    }

    fun verify(context: Context, which: String, pin: String): Boolean {
        val prefs = context.getSharedPreferences(P, Context.MODE_PRIVATE)
        val stored = prefs.getString(which, null) ?: return false
        val salt = prefs.getString("${which}_$SALT", null) ?: return false
        return constantTime(PBKDF2(pin, salt), stored)
    }

    fun configured(context: Context): Boolean =
        context.getSharedPreferences(P, Context.MODE_PRIVATE).getString(REAL, null) != null

    fun clear(context: Context) = context.getSharedPreferences(P, Context.MODE_PRIVATE).edit().clear().apply()

    private fun PBKDF2(pin: String, saltHex: String): String {
        val salt = unhex(saltHex)
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, 256)
        return hex(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded)
    }

    private fun constantTime(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var d = 0; for (i in a.indices) d = d or (a[i].code xor b[i].code)
        return d == 0
    }

    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
    private fun unhex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
}
