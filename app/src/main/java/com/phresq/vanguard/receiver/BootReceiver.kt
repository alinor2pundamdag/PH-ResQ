package com.phresq.vanguard.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.phresq.vanguard.data.mesh.MeshForegroundService

/** Restart the offline shield after reboot. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val i = Intent(context, MeshForegroundService::class.java)
        try { context.startForegroundService(i) } catch (_: Exception) {}
    }
}
