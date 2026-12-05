package com.phresq.vanguard

import android.app.Application
import android.content.ComponentCallbacks2
import android.content.res.Configuration
import com.phresq.vanguard.data.geo.BarangayRepository
import com.phresq.vanguard.data.geo.OfflineMap

/** Phase 6: GC hooks — release heavy offline caches under memory pressure. */
class PhResQApp : Application() {
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) releaseCaches()
    }

    override fun onLowMemory() {
        super.onLowMemory()
        releaseCaches()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        releaseCaches()
    }

    private fun releaseCaches() {
        BarangayRepository.clearCache()
        OfflineMap.clearCache()
    }
}
