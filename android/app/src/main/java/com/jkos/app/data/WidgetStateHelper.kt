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

    /**
     * Builds the ordered photo pool from user photos + optional built-in Doom visuals.
     * Falls back to built-in visuals if user opted out of built-in AND has no custom photos yet.
     */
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

    /** Safely normalizes an index into [0, poolSize - 1], returning 0 for empty pools. */
    fun safePhotoIndex(currentIndex: Int, poolSize: Int): Int {
        if (poolSize <= 0) return 0
        val mod = currentIndex % poolSize
        return if (mod < 0) mod + poolSize else mod
    }

    /** Advances photo index by +1 with wrap-around. */
    fun nextPhotoIndex(currentIndex: Int, poolSize: Int): Int {
        if (poolSize <= 0) return 0
        return (safePhotoIndex(currentIndex, poolSize) + 1) % poolSize
    }

    fun formatPhotoBadge(currentIndex: Int, poolSize: Int): String {
        if (poolSize <= 0) return "0/0"
        return "${safePhotoIndex(currentIndex, poolSize) + 1}/$poolSize"
    }

    /** Formats armor-reactor battery status line in French. */
    fun formatBatteryStatus(percent: Int, isCharging: Boolean): String {
        val clamped = percent.coerceIn(0, 100)
        return when {
            isCharging && clamped >= 100 -> "⚡ CHARGE COMPLÈTE"
            isCharging -> "⚡ RÉACTEUR EN CHARGE"
            clamped <= 15 -> "⚠ ÉNERGIE CRITIQUE"
            clamped <= 30 -> "ÉNERGIE FAIBLE"
            clamped >= 85 -> "ARMURE OPTIMALE"
            else -> "ARMURE STABLE"
        }
    }

    /** Parses direct coordinate input like "48.8566, 2.3522" or returns null for city names. */
    fun parseCoordinateInput(raw: String): Pair<Double, Double>? {
        val parts = raw.trim().split(",")
        if (parts.size != 2) return null
        val lat = parts[0].trim().toDoubleOrNull() ?: return null
        val lon = parts[1].trim().toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        return lat to lon
    }

    // --- Weather Cooldown & Battery-Safe Auto-Refresh Logic ---

    /**
     * Enforces a 60s cooldown on manual tap-to-refresh so Open-Meteo is never spammed.
     */
    fun canManualRefreshWeather(nowMs: Long, lastAttemptMs: Long): Boolean {
        if (lastAttemptMs <= 0L) return true
        val elapsed = nowMs - lastAttemptMs
        return elapsed < 0L || elapsed >= MANUAL_WEATHER_COOLDOWN_MS
    }

    /**
     * Battery-friendly wake/home-return weather staleness check:
     * - Strict 5 min minimum gap between auto attempts (prevents retry loops when offline or rapidly waking).
     * - Stale threshold: >= 30 min in Normal mode, >= 60 min in Éco mode (or immediately if no cache yet).
     */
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

    // --- Gemini Local Manual Quota Counter ---

    fun incrementGeminiCounter(currentUsed: Int): Int =
        (currentUsed.coerceAtLeast(0)) + 1

    fun resetGeminiCounter(): Int = 0

    fun formatGeminiCounterLine(used: Int, limit: Int): String {
        val safeUsed = used.coerceAtLeast(0)
        val safeLimit = limit.coerceAtLeast(1)
        return "$safeUsed/$safeLimit • Ouvrir"
    }
}
