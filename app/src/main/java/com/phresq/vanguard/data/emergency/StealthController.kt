package com.phresq.vanguard.data.emergency

import android.content.Context
import android.media.AudioManager
import com.phresq.vanguard.data.db.AppDatabase
import com.phresq.vanguard.data.db.EmergencyLogEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Stealth Audio Mute: silence all audible alarms instantly while still sending silent GPS. */
class StealthController(private val context: Context) {
    private val am by lazy { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    private val db by lazy { AppDatabase.get(context) }
    private val prefs = context.getSharedPreferences("phresq_stealth", Context.MODE_PRIVATE)

    fun muteNow(): String {
        val savedAlarm = am.getStreamVolume(AudioManager.STREAM_ALARM)
        val savedRing = am.getStreamVolume(AudioManager.STREAM_RING)
        prefs.edit().putInt("alarm", savedAlarm).putInt("ring", savedRing).putBoolean("active", true).apply()
        am.setStreamVolume(AudioManager.STREAM_ALARM, 0, 0)
        am.setStreamVolume(AudioManager.STREAM_RING, 0, 0)
        try { @Suppress("DEPRECATION") am.setRingerMode(AudioManager.RINGER_MODE_SILENT) } catch (_: Exception) {}
        log("STEALTH_MUTE_ON", "alarm=$savedAlarm ring=$savedRing silenced")
        return "🤫 Stealth mute ON — walang tunog, GPS SOS pa rin ipapadala"
    }

    fun restore(): String {
        if (!prefs.getBoolean("active", false)) return "Stealth mute was not active"
        am.setStreamVolume(AudioManager.STREAM_ALARM, prefs.getInt("alarm", 3), 0)
        am.setStreamVolume(AudioManager.STREAM_RING, prefs.getInt("ring", 3), 0)
        try { @Suppress("DEPRECATION") am.setRingerMode(AudioManager.RINGER_MODE_NORMAL) } catch (_: Exception) {}
        prefs.edit().putBoolean("active", false).apply()
        log("STEALTH_MUTE_OFF", "volumes restored")
        return "🔊 Volume restored"
    }

    val isActive: Boolean get() = prefs.getBoolean("active", false)

    fun silentSos(sos: SosController): String = "${muteNow()} | ${sos.activate()}"

    private fun log(type: String, details: String) {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            db.insertLog(EmergencyLogEntity(timestamp = System.currentTimeMillis(), eventType = type, details = details))
        }
    }
}
