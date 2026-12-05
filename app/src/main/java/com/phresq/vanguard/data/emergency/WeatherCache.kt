package com.phresq.vanguard.data.emergency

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

    fun signalFor(kph: Int): String = when {
        kph >= 221 -> signals[4]; kph >= 171 -> signals[3]; kph >= 121 -> signals[2]
        kph >= 61 -> signals[1]; kph >= 30 -> signals[0]; else -> "Walang bagyong signal sa lugar mo."
    }
}
