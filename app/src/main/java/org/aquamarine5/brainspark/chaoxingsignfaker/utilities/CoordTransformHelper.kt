package org.aquamarine5.brainspark.chaoxingsignfaker.utilities

import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class CoordSystem(val label: String) {
    BD09("BD-09 (百度)"),
    GCJ02("GCJ-02 (高德/腾讯)"),
    WGS84("WGS-84 (GPS)")
}

object CoordTransformHelper {
    private const val X_PI = PI * 3000.0 / 180.0
    private const val AXIS = 6378245.0
    private const val EE = 0.00669342162296594323
    private const val EARTH_RADIUS_METERS = 6371000.0
    private const val BAIDU_SENTINEL_COORD = 4.9E-324
    private val COORD_SPLIT_REGEX = Regex("[,，;；\\s]+")

    fun isValidCoordinates(lat: Double, lng: Double): Boolean =
        lat.isFinite() &&
            lng.isFinite() &&
            abs(lat) <= 90.0 &&
            abs(lng) <= 180.0 &&
            !(lat == 0.0 && lng == 0.0) &&
            lat != BAIDU_SENTINEL_COORD &&
            lng != BAIDU_SENTINEL_COORD

    fun wgs84ToGcj02(lat: Double, lng: Double): Pair<Double, Double> {
        if (!isValidCoordinates(lat, lng) || isOutOfChina(lat, lng)) return lat to lng
        var dLat = transformLat(lng - 105.0, lat - 35.0)
        var dLng = transformLng(lng - 105.0, lat - 35.0)
        val radLat = lat / 180.0 * PI
        var magic = sin(radLat)
        magic = 1.0 - EE * magic * magic
        val sqrtMagic = sqrt(magic)
        dLat = (dLat * 180.0) / ((AXIS * (1.0 - EE)) / (magic * sqrtMagic) * PI)
        dLng = (dLng * 180.0) / (AXIS / sqrtMagic * cos(radLat) * PI)
        return (lat + dLat) to (lng + dLng)
    }

    fun gcj02ToWgs84(lat: Double, lng: Double): Pair<Double, Double> {
        if (!isValidCoordinates(lat, lng) || isOutOfChina(lat, lng)) return lat to lng
        var wgsLat = lat
        var wgsLng = lng
        repeat(10) {
            val (gcjLat, gcjLng) = wgs84ToGcj02(wgsLat, wgsLng)
            val dLat = gcjLat - lat
            val dLng = gcjLng - lng
            wgsLat -= dLat
            wgsLng -= dLng
            if (abs(dLat) < 1e-8 && abs(dLng) < 1e-8) {
                return wgsLat to wgsLng
            }
        }
        return wgsLat to wgsLng
    }

    fun gcj02ToBd09(lat: Double, lng: Double): Pair<Double, Double> {
        if (!isValidCoordinates(lat, lng) || isOutOfChina(lat, lng)) return lat to lng
        val z = sqrt(lng * lng + lat * lat) + 0.00002 * sin(lat * X_PI)
        val theta = atan2(lat, lng) + 0.000003 * cos(lng * X_PI)
        val bdLng = z * cos(theta) + 0.0065
        val bdLat = z * sin(theta) + 0.006
        return bdLat to bdLng
    }

    fun bd09ToGcj02(lat: Double, lng: Double): Pair<Double, Double> {
        if (!isValidCoordinates(lat, lng) || isOutOfChina(lat, lng)) return lat to lng
        val x = lng - 0.0065
        val y = lat - 0.006
        val z = sqrt(x * x + y * y) - 0.00002 * sin(y * X_PI)
        val theta = atan2(y, x) - 0.000003 * cos(x * X_PI)
        val gcjLng = z * cos(theta)
        val gcjLat = z * sin(theta)
        return gcjLat to gcjLng
    }

    fun wgs84ToBd09(lat: Double, lng: Double): Pair<Double, Double> {
        val (gcjLat, gcjLng) = wgs84ToGcj02(lat, lng)
        return gcj02ToBd09(gcjLat, gcjLng)
    }

    fun bd09ToWgs84(lat: Double, lng: Double): Pair<Double, Double> {
        val (gcjLat, gcjLng) = bd09ToGcj02(lat, lng)
        return gcj02ToWgs84(gcjLat, gcjLng)
    }

    fun toBd09(lat: Double, lng: Double, crs: CoordSystem): Pair<Double, Double> =
        when (crs) {
            CoordSystem.BD09 -> lat to lng
            CoordSystem.GCJ02 -> gcj02ToBd09(lat, lng)
            CoordSystem.WGS84 -> wgs84ToBd09(lat, lng)
        }

    fun toWgs84(lat: Double, lng: Double, crs: CoordSystem): Pair<Double, Double> =
        when (crs) {
            CoordSystem.BD09 -> bd09ToWgs84(lat, lng)
            CoordSystem.GCJ02 -> gcj02ToWgs84(lat, lng)
            CoordSystem.WGS84 -> lat to lng
        }

    fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val radLat1 = Math.toRadians(lat1)
        val radLat2 = Math.toRadians(lat2)
        val sinDLat = sin(dLat / 2.0)
        val sinDLng = sin(dLng / 2.0)
        val a = sinDLat * sinDLat + cos(radLat1) * cos(radLat2) * sinDLng * sinDLng
        val c = 2.0 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        return EARTH_RADIUS_METERS * c
    }

    fun formatDistance(meters: Double): String {
        if (!meters.isFinite() || meters < 0.0) return "0 m"
        if (meters < 999.5) return "${meters.roundToInt()} m"
        return String.format(Locale.US, "%.1f km", meters / 1000.0)
    }

    fun tryParseCoordinatePair(raw: String): Pair<Double, Double>? {
        val cleaned = raw.trim().trimStart('(', '（').trimEnd(')', '）').trim()
        if (cleaned.isEmpty()) return null
        val parts = cleaned.split(COORD_SPLIT_REGEX).filter { it.isNotEmpty() }
        if (parts.size != 2) return null
        val first = parts[0].toDoubleOrNull() ?: return null
        val second = parts[1].toDoubleOrNull() ?: return null
        if (!first.isFinite() || !second.isFinite()) return null
        val candidate = when {
            abs(first) <= 90.0 && abs(second) <= 180.0 -> first to second
            abs(first) > 90.0 && abs(first) <= 180.0 && abs(second) <= 90.0 -> second to first
            else -> null
        } ?: return null
        return candidate.takeIf { isValidCoordinates(it.first, it.second) }
    }

    private fun isOutOfChina(lat: Double, lng: Double): Boolean =
        !lat.isFinite() ||
            !lng.isFinite() ||
            lng < 72.004 || lng > 137.8347 || lat < 0.8293 || lat > 55.8271

    private fun transformLat(x: Double, y: Double): Double {
        var ret = -100.0 + 2.0 * x + 3.0 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(y * PI) + 40.0 * sin(y / 3.0 * PI)) * 2.0 / 3.0
        ret += (160.0 * sin(y / 12.0 * PI) + 320.0 * sin(y * PI / 30.0)) * 2.0 / 3.0
        return ret
    }

    private fun transformLng(x: Double, y: Double): Double {
        var ret = 300.0 + x + 2.0 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(x * PI) + 40.0 * sin(x / 3.0 * PI)) * 2.0 / 3.0
        ret += (150.0 * sin(x / 12.0 * PI) + 300.0 * sin(x / 30.0 * PI)) * 2.0 / 3.0
        return ret
    }
}
