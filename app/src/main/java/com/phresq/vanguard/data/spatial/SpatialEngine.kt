package com.phresq.vanguard.data.spatial

import com.phresq.vanguard.data.geo.BarangayRepository
import kotlin.math.*

data class BarangayLocation(
    val id: String, val name: String, val municipality: String, val province: String,
    val latitude: Double, val longitude: Double,
)

/** Backed by the real 42,026-barangay PSA/NAMRIA dataset. */
class SpatialEngine {
    /** Caller primes the dataset in IO scope (no Activity context captured here). */
    suspend fun prime(context: android.content.Context) {
        BarangayRepository.load(context.applicationContext)
        BarangayRepository.seedDatabase(context.applicationContext)
    }

    fun calculateHaversineDistanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double =
        BarangayRepository.haversine(lat1, lon1, lat2, lon2)

    fun findNearestBarangay(currentLat: Double, currentLon: Double): BarangayLocation? =
        BarangayRepository.nearest(currentLat, currentLon)?.let {
            BarangayLocation(it.id, it.name, it.municipality, it.province, it.lat, it.lon)
        }

    fun searchBarangay(query: String): List<BarangayLocation> =
        BarangayRepository.search(query).map {
            BarangayLocation(it.id, it.name, it.municipality, it.province, it.lat, it.lon)
        }

    fun barangayCount(): Int = BarangayRepository.search("a", 50000).size
}
