package com.phresq.vanguard.data.geo

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

/** Simplified offline vector map of 1,485 PH municipalities (PSA/NAMRIA). */
object OfflineMap {
    data class Shape(val name: String, val province: String, val rings: List<List<Pair<Float, Float>>>)

    @Volatile private var cache: List<Shape>? = null

    suspend fun load(context: Context): List<Shape> = withContext(Dispatchers.IO) {
        cache ?: run {
            val arr = JSONArray(context.assets.open("ph_municipalities.json").bufferedReader().use { it.readText() })
            val list = ArrayList<Shape>(arr.length())
            for (i in 0 until arr.length()) {
                val e = arr.getJSONArray(i)
                val rings = ArrayList<List<Pair<Float, Float>>>()
                for (r in 0 until e.getJSONArray(2).length()) {
                    val ra = e.getJSONArray(2).getJSONArray(r)
                    val pts = ArrayList<Pair<Float, Float>>(ra.length())
                    for (p in 0 until ra.length()) {
                        val pt = ra.getJSONArray(p)
                        pts.add(pt.getDouble(0).toFloat() to pt.getDouble(1).toFloat())
                    }
                    if (pts.size >= 3) rings.add(pts)
                }
                list.add(Shape(e.getString(0), e.getString(1), rings))
            }
            cache = list
            list
        }
    }

    fun clearCache() { cache = null }

    fun bounds(): FloatArray {
        var minLon = 180f; var maxLon = -180f; var minLat = 90f; var maxLat = -90f
        (cache ?: emptyList()).forEach { s -> s.rings.forEach { r -> r.forEach { (lon, lat) ->
            if (lon < minLon) minLon = lon; if (lon > maxLon) maxLon = lon
            if (lat < minLat) minLat = lat; if (lat > maxLat) maxLat = lat
        } } }
        return floatArrayOf(minLon, maxLon, minLat, maxLat)
    }
}
