package com.phresq.vanguard

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.phresq.vanguard.data.geo.BarangayRepository
import com.phresq.vanguard.data.emergency.IntegrityChecker
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OfflineSmokeTest {
    @Test fun barangay_asset_has42026Rows() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val list = BarangayRepository.load(ctx)
        assertEquals(42026, list.size)
    }

    @Test fun integrityChecker_runsWithoutCrash() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val r = IntegrityChecker.check(ctx)
        assertTrue(r.isNotBlank())
    }
}
