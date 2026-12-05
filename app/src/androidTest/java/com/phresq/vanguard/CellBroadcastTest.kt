package com.phresq.vanguard

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.phresq.vanguard.data.db.AppDatabase
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CellBroadcastTest {
    @Test fun receiverLogsInjectedBroadcast() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val before = AppDatabase.get(ctx).allLogs().count { it.eventType == "CELL_BROADCAST" }
        val i = Intent("android.telephony.action.CELL_BROADCAST_RECEIVED").putExtra("message", "TEST NDRRMC ALERT")
        ctx.sendBroadcast(i)
        delay(1200)
        val after = AppDatabase.get(ctx).allLogs().count { it.eventType == "CELL_BROADCAST" }
        assertTrue("receiver did not log broadcast ($before -> $after)", after > before)
    }
}
