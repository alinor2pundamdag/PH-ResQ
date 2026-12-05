package com.phresq.vanguard.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.phresq.vanguard.data.db.AppDatabase
import com.phresq.vanguard.data.db.EmergencyLogEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** RA 10639 — NDRRMC emergency cell broadcast capture. */
class CellBroadcastReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val msg = intent.getStringExtra("message")
            ?: intent.getStringExtra("android.telephony.extra.CELL_BROADCAST_MESSAGE") ?: return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO +
            CoroutineExceptionHandler { _, e -> android.util.Log.e("CellBroadcast", "bg error", e) }).launch {
            try {
                AppDatabase.get(context).insertLog(EmergencyLogEntity(
                    timestamp = System.currentTimeMillis(), eventType = "CELL_BROADCAST", details = msg.take(500)))
            } finally { pending.finish() }
        }
    }
}
