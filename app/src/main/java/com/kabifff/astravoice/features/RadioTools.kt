package com.kabifff.astravoice.features

import kotlin.math.floor

/** Local, offline reference calculations. Not a substitute for current band plans. */
object RadioTools {
    fun wavelengthMeters(frequencyMHz: Double): Double {
        require(frequencyMHz > 0.0 && frequencyMHz.isFinite())
        return 299.792458 / frequencyMHz
    }
    fun frequencyMHz(wavelengthMeters: Double): Double {
        require(wavelengthMeters > 0.0 && wavelengthMeters.isFinite())
        return 299.792458 / wavelengthMeters
    }
    fun maidenhead(latitude: Double, longitude: Double): String {
        require(latitude in -90.0..90.0 && longitude in -180.0..180.0)
        val lon = (longitude.coerceAtMost(179.999999) + 180.0)
        val lat = (latitude.coerceAtMost(89.999999) + 90.0)
        val fieldLon = floor(lon / 20).toInt(); val fieldLat = floor(lat / 10).toInt()
        val squareLon = floor((lon % 20) / 2).toInt(); val squareLat = floor(lat % 10).toInt()
        val subLon = floor((lon % 2) * 12).toInt().coerceIn(0, 23)
        val subLat = floor((lat % 1) * 24).toInt().coerceIn(0, 23)
        return "${'A' + fieldLon}${'A' + fieldLat}$squareLon$squareLat${'a' + subLon}${'a' + subLat}"
    }
}
