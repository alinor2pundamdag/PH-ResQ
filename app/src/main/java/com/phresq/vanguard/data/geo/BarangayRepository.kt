package com.phresq.vanguard.data.geo

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlin.math.*
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.util.concurrent.ConcurrentHashMap

/** 42,026 PSA/NAMRIA barangays — compact asset seed, offline, no server. */
object BarangayRepository {
    data class Barangay(val id: String, val name: String, val municipality: String,
                        val province: String, val region: String, val lat: Double, val lon: Double)

    @Volatile private var cache: List<Barangay>? = null
    private val geohashCache = ConcurrentHashMap<String, List<Barangay>>()

    suspend fun load(context: Context): List<Barangay> = withContext(Dispatchers.IO) {
        cache ?: run {
            val arr = JSONArray(context.assets.open("barangays.json").bufferedReader().use { it.readText() })
            val list = ArrayList<Barangay>(arr.length())
            for (i in 0 until arr.length()) {
                val r = arr.getJSONArray(i)
                list.add(Barangay(r.getString(0), r.getString(1), r.getString(2), r.getString(3),
                    r.getString(4), r.getDouble(5), r.getDouble(6)))
            }
            cache = list
            list
        }
    }

    /** Seed SQLite once for 6-layer offline persistence. */
    suspend fun seedDatabase(context: Context): Int = withContext(Dispatchers.IO) {
        val db = com.phresq.vanguard.data.db.AppDatabase.get(context)
        if (db.barangayCount() > 0) return@withContext db.barangayCount()
        val list = load(context)
        db.seedTransaction(list.map {
            com.phresq.vanguard.data.db.AppDatabase.BarangaySeed(
                it.id, it.name, it.municipality, it.province, it.region, it.lat, it.lon)
        })
        db.barangayCount()
    }

    fun clearCache() { cache = null; geohashCache.clear() }

    fun geohash(lat: Double, lon: Double, precision: Int = 5): String {
        val chars = "0123456789bcdefghjkmnpqrstuvwxyz"
        var loLat = -90.0; var hiLat = 90.0; var loLon = -180.0; var hiLon = 180.0
        var even = true; var bits = 0; var base32 = 0; val sb = StringBuilder()
        while (sb.length < precision) {
            if (even) {
                val mid = (loLon + hiLon) / 2
                base32 = base32 shl 1
                if (lon >= mid) { base32 = base32 or 1; loLon = mid } else hiLon = mid
            } else {
                val mid = (loLat + hiLat) / 2
                base32 = base32 shl 1
                if (lat >= mid) { base32 = base32 or 1; loLat = mid } else hiLat = mid
            }
            even = !even
            if (++bits == 5) { sb.append(chars[base32]); bits = 0; base32 = 0 }
        }
        return sb.toString()
    }

    fun search(query: String, limit: Int = 100): List<Barangay> {
        val q = query.trim(); if (q.length < 2) return emptyList()
        return (cache ?: emptyList()).asSequence().filter {
            it.name.contains(q, true) || it.municipality.contains(q, true) ||
                it.province.contains(q, true) || it.id.contains(q, true)
        }.take(limit).toList()
    }

    fun nearest(lat: Double, lon: Double, list: List<Barangay> = cache ?: emptyList()): Barangay? {
        if (list.isEmpty()) return null
        val key = geohash(lat, lon, 3)
        val bucket = geohashCache.getOrPut(key) {
            list.filter { geohash(it.lat, it.lon, 3) == key }.ifEmpty { list }
        }
        return bucket.minByOrNull { haversine(lat, lon, it.lat, it.lon) }
    }

    fun haversine(aLat: Double, aLon: Double, bLat: Double, bLon: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(bLat - aLat); val dLon = Math.toRadians(bLon - aLon)
        val h = Math.sin(dLat / 2).pow(2) + Math.cos(Math.toRadians(aLat)) *
            Math.cos(Math.toRadians(bLat)) * Math.sin(dLon / 2).pow(2)
        return r * 2 * Math.atan2(Math.sqrt(h), Math.sqrt(1 - h))
    }
}
