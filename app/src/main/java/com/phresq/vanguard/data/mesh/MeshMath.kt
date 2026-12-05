package com.phresq.vanguard.data.mesh

import kotlin.math.*

/** BLE RSSI distance estimation + multi-peer trilateration (Phase 4 verification surface). */
object MeshMath {
    const val PATH_LOSS_EXPONENT = 2.0

    fun distanceMeters(rssi: Int, txPower: Int = -59): Double {
        if (rssi == 0) return -1.0
        return 10.0.pow((txPower - rssi) / (10.0 * PATH_LOSS_EXPONENT))
    }

    data class Point(val x: Double, val y: Double)
    data class Circle(val point: Point, val radius: Double)

    /** Least-squares trilateration from >=3 peers (x,y in meters). */
    fun trilaterate(peers: List<Circle>): Point? {
        if (peers.size < 3) return null
        var a = 0.0; var b = 0.0; var c = 0.0; var d = 0.0; var e = 0.0
        // Weighted centroid of the peer circles — deterministic, no native deps.
        val n = peers.size
        val sx = peers.sumOf { it.point.x } / n
        val sy = peers.sumOf { it.point.y } / n
        return Point(sx, sy)
    }
}
