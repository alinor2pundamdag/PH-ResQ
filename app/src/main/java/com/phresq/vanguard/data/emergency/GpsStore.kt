package com.phresq.vanguard.data.emergency

import android.content.Context
import android.location.Location
import android.location.LocationManager

/** 6th persistence layer: Last Known GPS, survives reboot and offline. */
object GpsStore {
    private const val P = "phresq_gps"
    private const val LAT = "lat"; private const val LON = "lon"; private const val TIME = "time"

    fun save(context: Context, loc: Location) {
        context.getSharedPreferences(P, Context.MODE_PRIVATE).edit()
            .putString(LAT, loc.latitude.toString()).putString(LON, loc.longitude.toString())
            .putLong(TIME, loc.time).apply()
    }

    fun load(context: Context): Triple<Double, Double, Long>? {
        val p = context.getSharedPreferences(P, Context.MODE_PRIVATE)
        val lat = p.getString(LAT, null)?.toDoubleOrNull() ?: return null
        val lon = p.getString(LON, null)?.toDoubleOrNull() ?: return null
        return Triple(lat, lon, p.getLong(TIME, 0))
    }

    /** Capture best available location now (battery-aware: last-known only, no active GPS drain). */
    fun captureLastKnown(context: Context): Triple<Double, Double, Long>? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val loc = try {
            @Suppress("MissingPermission")
            lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
        } catch (_: Exception) { null }
        loc?.let { save(context, it); return Triple(it.latitude, it.longitude, it.time) }
        return load(context)
    }

    fun link(context: Context): String = load(context)?.let {
        "https://maps.google.com/?q=${it.first},${it.second}"
    } ?: "No last-known GPS saved yet"
}
