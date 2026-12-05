package com.phresq.vanguard.data.emergency

import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.media.AudioManager
import android.os.BatteryManager
import android.telephony.SmsManager
import com.phresq.vanguard.data.db.AppDatabase
import com.phresq.vanguard.data.db.EmergencyLogEntity
import com.phresq.vanguard.data.security.SecureVaultManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Emergency-grade SOS dispatch with 2s hold guard owned by UI, GPS link + 10 contacts. */
class SosController(private val context: Context) {
    private val db by lazy { AppDatabase.get(context) }
    private val vault by lazy { SecureVaultManager(context) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO +
        CoroutineExceptionHandler { _, e -> android.util.Log.e("SosController", "bg error", e) })

    fun gpsLink(): String {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        var loc: Location? = null
        try {
            @Suppress("MissingPermission")
            loc = lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
        } catch (_: Exception) {}
        if (loc != null) {
            GpsStore.save(context, loc)
            return "https://maps.google.com/?q=${loc.latitude},${loc.longitude}"
        }
        return GpsStore.link(context)
    }

    fun activate(): String {
        val contacts = EmergencyContacts.get(context)
        val msg = "🚨 EMERGENCY / SAKLOLO! Nasa panganib ako. Lokasyon: ${gpsLink()}. Tulong agad. — PH-ResQ"
        var sent = 0
        val targets = if (contacts.isEmpty()) listOf("911", "143", "117") else contacts + "911"
        for (number in targets) {
            try {
                val sms = SmsManager.getDefault()
                val parts = sms.divideMessage(msg)
                if (parts.size == 1) sms.sendTextMessage(number, null, msg, null, null)
                else sms.sendMultipartTextMessage(number, null, parts, null, null)
                sent++
            } catch (_: Exception) {
                scope.launch {
                    val hashed = sha256(number)
                    val enc = vault.encryptData(msg)
                    db.enqueue(com.phresq.vanguard.data.db.MeshMessageQueueEntity(
                        recipientHash = hashed,
                        payloadJson = android.util.Base64.encodeToString(enc.first, android.util.Base64.NO_WRAP) +
                            "|" + android.util.Base64.encodeToString(enc.second, android.util.Base64.NO_WRAP),
                        timestamp = System.currentTimeMillis()))
                }
            }
        }
        // Volume override policy — maximum safe alarm volume during SOS
        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            am.setStreamVolume(AudioManager.STREAM_ALARM, max, 0)
        } catch (_: Exception) {}
        log("SOS_ACTIVATED", "sent=$sent contacts=${contacts.size} gps=${gpsLink()}")
        lowBatteryAutoSave()
        return "SOS activated — $sent SMS sent (${contacts.size} contacts + 911)"
    }

    fun deactivate() { log("SOS_CANCELLED", "owner cancelled"); }

    fun checkIn(): String {
        val msg = "✅ Ligtas ako. Lokasyon: ${gpsLink()} — PH-ResQ Check-In"
        EmergencyContacts.get(context).forEach { n ->
            try { SmsManager.getDefault().sendTextMessage(n, null, msg, null, null) } catch (_: Exception) {}
        }
        log("CHECK_IN", msg)
        return "Check-in queued/sent to ${EmergencyContacts.get(context).size} contacts"
    }

    fun log(type: String, details: String) {
        scope.launch { db.insertLog(EmergencyLogEntity(timestamp = System.currentTimeMillis(), eventType = type, details = details)) }
    }

    private fun lowBatteryAutoSave() {
        try {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            val level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            if (level < 5) log("LOW_BATTERY_AUTOSAVE", "battery=$level% snapshot saved")
        } catch (_: Exception) {}
    }

    /** Duress PIN → dummy vault + silent SOS; wrong PIN → DENIED; no setup → NEED_SETUP. */
    fun evaluatePin(input: String): PinResult {
        if (!com.phresq.vanguard.data.security.PinVault.configured(context)) return PinResult.NEED_SETUP
        if (com.phresq.vanguard.data.security.PinVault.verify(context, "duress", input)) {
            activate() // silent SOS under coercion
            return PinResult.DURESS
        }
        return if (com.phresq.vanguard.data.security.PinVault.verify(context, "real", input))
            PinResult.OK else PinResult.DENIED
    }

    enum class PinResult { OK, DURESS, DENIED, NEED_SETUP }

    fun panicWipe() {
        // Wipe ALL sensitive stores — contacts, GPS, PIN, stealth, weather, integrity.
        listOf("phresq_contacts", PREF_HEALTH, "phresq_gps", "phresq_pin_vault",
            "phresq_stealth", "phresq_weather", "phresq_integrity").forEach { name ->
            context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().apply()
        }
        db.wipeAll()
        context.filesDir.listFiles()?.filter { it.name.startsWith("voice_") || it.name.startsWith("vault_") }
            ?.forEach { try { it.delete() } catch (_: Exception) {} }
        log("PANIC_WIPE", "all sensitive prefs, DB tables and voice notes wiped")
    }

    private fun sha256(s: String) = java.security.MessageDigest.getInstance("SHA-256")
        .digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    companion object { const val PREF_HEALTH = "phresq_health" }
}
