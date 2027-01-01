package com.jkos.app.data

/**
 * Pure Kotlin state & formatting helpers shared by widgets, live wallpaper, and MainActivity.
 * Kept Android-free so every edge case is unit-tested in JVM tests.
 */
object WidgetStateHelper {

    const val MANUAL_WEATHER_COOLDOWN_MS = 60_000L // 60 seconds
    const val AUTO_WEATHER_MIN_ATTEMPT_GAP_MS = 5 * 60_000L // 5 minutes
    const val AUTO_WEATHER_STALE_NORMAL_MS = 30 * 60_000L // 30 minutes (Normal mode)
    const val AUTO_WEATHER_STALE_ECO_MS = 60 * 60_000L // 60 minutes (Éco mode)

    sealed class PhotoSlot {
        data class CustomFile(val path: String) : PhotoSlot()
        data class BuiltInResource(val resourceId: Int, val label: String) : PhotoSlot()
    }

    fun buildPhotoPool(
        customPaths: List<String>,
        useBuiltIn: Boolean,
        builtInItems: List<PhotoSlot.BuiltInResource>
    ): List<PhotoSlot> {
        val pool = mutableListOf<PhotoSlot>()
        customPaths.forEach { path ->
            if (path.isNotBlank()) pool += PhotoSlot.CustomFile(path)
        }
        if (useBuiltIn || pool.isEmpty()) {
            pool += builtInItems
        }
        return pool
    }

    fun safePhotoIndex(currentIndex: Int, poolSize: Int): Int {
        if (poolSize <= 0) return 0
        val mod = currentIndex % poolSize
        return if (mod < 0) mod + poolSize else mod
    }

    fun nextPhotoIndex(currentIndex: Int, poolSize: Int): Int {
        if (poolSize <= 0) return 0
        return (safePhotoIndex(currentIndex, poolSize) + 1) % poolSize
    }

    fun formatPhotoBadge(currentIndex: Int, poolSize: Int): String {
        if (poolSize <= 0) return "0/0"
        return "${safePhotoIndex(currentIndex, poolSize) + 1}/$poolSize"
    }

    /**
     * Formats clean, minimalist French battery status (zero role-play wording).
     */
    fun formatBatteryStatus(percent: Int, isCharging: Boolean): String {
        val clamped = percent.coerceIn(0, 100)
        return when {
            isCharging && clamped >= 100 -> "Chargée"
            isCharging -> "En charge"
            else -> "Débranché"
        }
    }

    fun formatWeatherSummary(cityName: String, condition: String): String {
        val cleanCity = cityName.trim().ifEmpty { "Paris" }
        val cleanCond = condition.trim()
        return if (cleanCond.isEmpty()) cleanCity else "$cleanCity · $cleanCond"
    }

    fun isCompactWeatherSize(widthDp: Int, heightDp: Int): Boolean =
        widthDp < 220 || heightDp < 72

    fun formatWeatherWideSubtitle(cityName: String, windSpeedKmh: Double): String {
        val cleanCity = cityName.trim().ifEmpty { "Paris" }
        val windRounded = kotlin.math.round(windSpeedKmh).toInt().coerceAtLeast(0)
        return "$cleanCity · Vent $windRounded km/h"
    }

    fun parseCoordinateInput(raw: String): Pair<Double, Double>? {
        val parts = raw.trim().split(",")
        if (parts.size != 2) return null
        val lat = parts[0].trim().toDoubleOrNull() ?: return null
        val lon = parts[1].trim().toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        return lat to lon
    }

    fun canManualRefreshWeather(nowMs: Long, lastAttemptMs: Long): Boolean {
        if (lastAttemptMs <= 0L) return true
        val elapsed = nowMs - lastAttemptMs
        return elapsed < 0L || elapsed >= MANUAL_WEATHER_COOLDOWN_MS
    }

    fun shouldAutoRefreshWeather(
        nowMs: Long,
        lastSuccessMs: Long,
        lastAttemptMs: Long,
        isNormalIntensity: Boolean
    ): Boolean {
        if (lastAttemptMs > 0L) {
            val sinceAttempt = nowMs - lastAttemptMs
            if (sinceAttempt in 0L until AUTO_WEATHER_MIN_ATTEMPT_GAP_MS) {
                return false
            }
        }
        if (lastSuccessMs <= 0L) return true
        val staleWindowMs = if (isNormalIntensity) {
            AUTO_WEATHER_STALE_NORMAL_MS
        } else {
            AUTO_WEATHER_STALE_ECO_MS
        }
        val sinceSuccess = nowMs - lastSuccessMs
        return sinceSuccess < 0L || sinceSuccess >= staleWindowMs
    }
}
