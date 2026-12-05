package com.phresq.vanguard.data.geo

import org.junit.Assert.*
import org.junit.Test

class SpatialEngineTest {
    @Test fun haversine_manilaToCebu_isAbout490km() {
        val d = BarangayRepository.haversine(14.5995, 120.9842, 10.3157, 123.8854)
        assertTrue("expected 400-600km, got $d", d in 400.0..600.0)
    }
    @Test fun haversine_samePoint_isZero() {
        assertEquals(0.0, BarangayRepository.haversine(14.5, 121.0, 14.5, 121.0), 0.001)
    }
    @Test fun geohash_isStableAndPrecise() {
        val a = BarangayRepository.geohash(14.5995, 120.9842, 5)
        val b = BarangayRepository.geohash(14.5995, 120.9842, 5)
        assertEquals(a, b); assertEquals(5, a.length)
    }
    @Test fun geohash_nearbyPointsSharePrefix() {
        val a = BarangayRepository.geohash(14.5995, 120.9842, 5)
        val b = BarangayRepository.geohash(14.5996, 120.9843, 5)
        assertTrue(a.zip(b).take(4).all { it.first == it.second })
    }
}
