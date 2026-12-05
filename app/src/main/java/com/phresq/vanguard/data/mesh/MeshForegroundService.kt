package com.phresq.vanguard.data.mesh

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.phresq.vanguard.data.emergency.SosController

class MeshForegroundService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null
    private lateinit var bleMeshManager: BleMeshManager

    companion object {
        private const val CHANNEL_ID = "PHResQ_Mesh_Channel"
        private const val NOTIFICATION_ID = 2026
        const val ACTION_CHECKIN = "phresq.CHECKIN"
        const val ACTION_CANCEL_SOS = "phresq.CANCEL_SOS"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()

        // Acquire partial CPU wake lock to guarantee background mesh survival during power blackouts
        val powerManager = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PHResQ::MeshWakeLock").apply {
            acquire(12 * 60 * 60 * 1000L) // 12 hours max emergency safeguard
        }

        bleMeshManager = BleMeshManager(applicationContext)
        bleMeshManager.startMeshNode("VanguardNode_${System.currentTimeMillis()}", 0x00, 100)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val controller = SosController(applicationContext)
        val locked = try {
            (getSystemService(KEYGUARD_SERVICE) as android.app.KeyguardManager).isDeviceLocked
        } catch (_: Exception) { false }
        if (!locked) when (intent?.action) {
            ACTION_CHECKIN -> controller.checkIn()
            ACTION_CANCEL_SOS -> controller.deactivate()
        }
        val checkInPi = PendingIntent.getForegroundService(this, 1,
            Intent(this, MeshForegroundService::class.java).setAction(ACTION_CHECKIN),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val cancelPi = PendingIntent.getForegroundService(this, 2,
            Intent(this, MeshForegroundService::class.java).setAction(ACTION_CANCEL_SOS),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("PH-ResQ Mesh Active")
            .setContentText("Emergency P2P relay and BLE scanner running in background.")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_mylocation, "Ligtas Ako", checkInPi)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel SOS", cancelPi)
            .build()

        startForeground(NOTIFICATION_ID, notification)
        return START_STICKY
    }

    private fun createNotificationChannel() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                "PH-ResQ Mesh Service Channel",
                NotificationManager.IMPORTANCE_HIGH
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(serviceChannel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        try {
            wakeLock?.release()
        } catch (_: Exception) {}
        bleMeshManager.stopMesh()
    }
}
