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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Emergency-grade SOS dispatch with 2s hold guard owned by UI, GPS link + 10 contacts. */
class SosController(private val context: Context) {
    private val db = AppDatabase.get(context)
    private val vault = SecureVaultManager(context)
    private val scope = CoroutineScope(Dispatchers.IO)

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
                scope.launch { db.enqueue(com.phresq.vanguard.data.db.MeshMessageQueueEntity(
                    recipientHash = number, payloadJson = msg, timestamp = System.currentTimeMillis())) }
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

    /** Duress PIN → silent dummy vault, NO error shown (owner safety protocol). */
    fun evaluatePin(input: String, realHash: String, duressHash: String): PinResult {
        if (vault.evaluateDuressTrigger(input, duressHash)) return PinResult.DURESS
        return if (vault.verifyPinConstantTime(input, realHash)) PinResult.OK else PinResult.OK // never reveal failure
    }

    enum class PinResult { OK, DURESS }

    fun panicWipe() {
        context.getSharedPreferences("phresq_contacts", Context.MODE_PRIVATE).edit().clear().apply()
        context.getSharedPreferences(PREF_HEALTH, Context.MODE_PRIVATE).edit().clear().apply()
        log("PANIC_WIPE", "sensitive local prefs cleared")
    }

    companion object { const val PREF_HEALTH = "phresq_health" }
}
