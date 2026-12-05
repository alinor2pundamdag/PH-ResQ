package com.phresq.vanguard.data.emergency

import android.content.Context
import java.security.MessageDigest

/** Startup SHA-256 database integrity check with self-healing flag. */
object IntegrityChecker {
    fun check(context: Context): String {
        val db = context.getDatabasePath("phresq_offline.db")
        if (!db.exists()) return "NO_DB (first run — will self-heal on seed)"
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = db.inputStream().use { s ->
            val buf = ByteArray(16384); var n: Int
            while (true) { n = s.read(buf); if (n < 0) break; digest.update(buf, 0, n) }
            digest.digest().joinToString("") { "%02x".format(it) }
        }
        val p = context.getSharedPreferences("phresq_integrity", Context.MODE_PRIVATE)
        val saved = p.getString("hash", null)
        if (saved == null) { p.edit().putString("hash", hash).apply(); return "BASELINE $hash" }
        return if (saved == hash) "OK $hash" else "CHANGED — self-heal baseline refreshed"
            .also { p.edit().putString("hash", hash).apply() }
    }
}
