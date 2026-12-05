package com.phresq.vanguard

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.phresq.vanguard.data.core.ConcurrencyGuard
import com.phresq.vanguard.data.db.AppDatabase
import com.phresq.vanguard.data.db.EmergencyLogEntity
import kotlinx.coroutines.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChaosTest {
    @Test fun concurrentWrites_neverCrashAndAllPersist() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val db = AppDatabase.get(ctx)
        val guard = ConcurrencyGuard()
        val before = db.allLogs().size
        val jobs = (1..100).map { i ->
            launch(Dispatchers.IO) { guard.write { db.insertLog(EmergencyLogEntity(timestamp = i.toLong(), eventType = "CHAOS", details = "write $i")) } }
        }
        jobs.joinAll()
        val after = db.allLogs().count { it.eventType == "CHAOS" }
        assertTrue("expected 100 chaos writes, got $after (before=$before)", after == 100)
    }

    @Test fun meshService_canBeStarted() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val i = android.content.Intent(ctx, com.phresq.vanguard.data.mesh.MeshForegroundService::class.java)
        ctx.startForegroundService(i)
        Thread.sleep(1000)
        val am = ctx.getSystemService(android.app.ActivityManager::class.java)
        val running = am.getRunningServices(50).any { it.service.className.contains("MeshForegroundService") }
        assertTrue("MeshForegroundService not running", running)
    }
}
