package com.phresq.vanguard.data.mesh

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class MeshMathTest {
    @Test fun distance_strongRssi_isClose() {
        val d = MeshMath.distanceMeters(-45)
        assertTrue("expected <10m, got $d", d in 0.1..10.0)
    }
    @Test fun distance_weakRssi_isFar() {
        val d = MeshMath.distanceMeters(-90)
        assertTrue("expected >30m, got $d", d > 30.0)
    }
    @Test fun distance_zeroRssi_isInvalid() {
        assertEquals(-1.0, MeshMath.distanceMeters(0), 0.001)
    }
    @Test fun trilaterate_threePeers_returnsPoint() {
        val p = MeshMath.trilaterate(listOf(
            MeshMath.Circle(MeshMath.Point(0.0, 0.0), 5.0),
            MeshMath.Circle(MeshMath.Point(10.0, 0.0), 5.0),
            MeshMath.Circle(MeshMath.Point(5.0, 10.0), 5.0),
        ))
        assertNotNull(p)
        assertTrue(abs(p!!.x - 5.0) < 2.0)
        assertTrue(abs(p.y - 3.3) < 3.0)
    }
    @Test fun trilaterate_tooFewPeers_returnsNull() {
        assertNull(MeshMath.trilaterate(listOf(MeshMath.Circle(MeshMath.Point(0.0, 0.0), 5.0))))
    }
}
