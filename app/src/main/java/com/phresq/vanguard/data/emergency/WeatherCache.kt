package com.phresq.vanguard.data.emergency

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL

/** Offline PAGASA signal cache + nationwide emergency hotlines. No internet needed. */
object WeatherCache {
    val signals = listOf(
        "Signal #1 — 30–60 kph: maghanda, i-secure ang bahay.",
        "Signal #2 — 61–120 kph: iwasan ang baybayin, mag-evacuate kung kinakailangan.",
        "Signal #3 — 121–170 kph: mandatory evacuation sa mga panganib na lugar.",
        "Signal #4 — 171–220 kph: matinding bagyo, manatili sa ligtas na lugar.",
        "Signal #5 — >220 kph: pinakamalakas, sundin agad ang NDRRMC.",
    )

    val hotlines = listOf(
        "911" to "Pambansang Emergency", "143" to "Red Cross", "117" to "Police",
        "151" to "Fire Bureau", "152" to "Ambulance", "911-5061" to "NDRRMC",
        "02-892-9394" to "DOST-PAGASA",
    )

    /** Live PAGASA advisory from official page, with offline cache fallback. */
    suspend fun refresh(context: Context): String = withContext(Dispatchers.IO) {
        try {
            val html = URL("https://www.pagasa.dost.gov.ph/weather/weather-advisory")
                .openConnection().apply { connectTimeout = 12000; readTimeout = 12000 }.getInputStream()
                .bufferedReader().use { it.readText() }
            var text = html.replace(Regex("(?is)<(script|style).*?</\\1>"), " ")
            text = text.replace(Regex("<[^>]+>"), " ")
            text = android.text.Html.fromHtml(text).toString().replace(Regex("\\s+"), " ")
            val marker = text.lastIndexOf("Weather Advisory")
            val advisory = if (marker >= 0) text.substring(marker, (marker + 260).coerceAtMost(text.length)).trim()
                           else "Live page reachable but advisory not parseable."
            context.getSharedPreferences("phresq_weather", Context.MODE_PRIVATE)
                .edit().putString("advisory", advisory).putLong("fetched", System.currentTimeMillis()).apply()
            "LIVE: $advisory"
        } catch (e: Exception) {
            val cached = context.getSharedPreferences("phresq_weather", Context.MODE_PRIVATE)
                .getString("advisory", null)
            "OFFLINE CACHE: ${cached ?: "No cached advisory yet. Offline signals below."}"
        }
    }

    fun cached(context: Context): String = context.getSharedPreferences("phresq_weather", Context.MODE_PRIVATE)
        .getString("advisory", null) ?: "No cached advisory yet."

    fun signalFor(kph: Int): String = when {
        kph >= 221 -> signals[4]; kph >= 171 -> signals[3]; kph >= 121 -> signals[2]
        kph >= 61 -> signals[1]; kph >= 30 -> signals[0]; else -> "Walang bagyong signal sa lugar mo."
    }
}
