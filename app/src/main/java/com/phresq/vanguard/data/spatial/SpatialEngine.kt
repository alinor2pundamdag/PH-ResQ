package com.phresq.vanguard.data.spatial

import android.content.Context
import com.phresq.vanguard.data.geo.BarangayRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.*

data class BarangayLocation(
    val id: String, val name: String, val municipality: String, val province: String,
    val latitude: Double, val longitude: Double,
)

/** Backed by the real 42,026-barangay PSA/NAMRIA dataset. */
class SpatialEngine(context: Context? = null) {
    init {
        if (context != null) CoroutineScope(Dispatchers.IO).launch {
            BarangayRepository.load(context)
            BarangayRepository.seedDatabase(context)
        }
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
