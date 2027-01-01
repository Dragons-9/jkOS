package com.jkos.app.data

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.roundToInt

data class GeocodingResult(
    val name: String,
    val admin1: String?,
    val country: String?,
    val latitude: Double,
    val longitude: Double
) {
    fun displayLabel(): String {
        val parts = listOfNotNull(
            name.takeIf { it.isNotBlank() },
            country?.takeIf { it.isNotBlank() }
        )
        return parts.joinToString(", ")
    }
}

data class WeatherForecast(
    val temperatureC: Double,
    val apparentTemperatureC: Double,
    val tempMinC: Double,
    val tempMaxC: Double,
    val humidityPercent: Int,
    val windSpeedKmh: Double,
    val weatherCode: Int
)

/**
 * 100% free Open-Meteo HTTPS API client (zero API keys required).
 * Hardened (SEC-03): bounded response size (256 KB), redirects disabled, query capped at 100 chars.
 * Parsing and stream-bounding functions are pure Kotlin + org.json for direct JVM unit testing.
 */
object OpenMeteoClient {

    private const val CONNECT_TIMEOUT_MS = 8000
    private const val READ_TIMEOUT_MS = 8000
    const val MAX_QUERY_LENGTH = 100
    const val MAX_RESPONSE_BYTES = 256 * 1024 // 256 KB

    fun sanitizeQuery(query: String): String =
        query.trim().take(MAX_QUERY_LENGTH)

    fun buildGeocodingUrl(query: String): String {
        val sanitized = sanitizeQuery(query)
        val encoded = URLEncoder.encode(sanitized, "UTF-8")
        return "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=5&language=fr&format=json"
    }

    fun buildForecastUrl(latitude: Double, longitude: Double): String {
        val lat = String.format(Locale.US, "%.4f", latitude)
        val lon = String.format(Locale.US, "%.4f", longitude)
        return "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m" +
            "&daily=temperature_2m_max,temperature_2m_min" +
            "&timezone=auto&forecast_days=1"
    }

    fun searchCity(query: String): List<GeocodingResult> {
        val sanitized = sanitizeQuery(query)
        if (sanitized.isBlank()) return emptyList()
        val body = httpGet(buildGeocodingUrl(sanitized))
        return parseGeocodingJson(body)
    }

    fun fetchForecast(latitude: Double, longitude: Double): WeatherForecast {
        val body = httpGet(buildForecastUrl(latitude, longitude))
        return parseForecastJson(body)
    }

    fun parseGeocodingJson(jsonString: String): List<GeocodingResult> {
        val root = JSONObject(jsonString)
        val results = root.optJSONArray("results") ?: return emptyList()
        val list = mutableListOf<GeocodingResult>()
        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val name = item.optString("name", "").trim()
            if (name.isEmpty()) continue
            val lat = item.optDouble("latitude", Double.NaN)
            val lon = item.optDouble("longitude", Double.NaN)
            if (lat.isNaN() || lon.isNaN()) continue
            list += GeocodingResult(
                name = name,
                admin1 = item.optString("admin1", "").takeIf { it.isNotBlank() },
                country = item.optString("country", "").takeIf { it.isNotBlank() },
                latitude = lat,
                longitude = lon
            )
        }
        return list
    }

    fun parseForecastJson(jsonString: String): WeatherForecast {
        val root = JSONObject(jsonString)
        val current = root.getJSONObject("current")
        val temp = current.getDouble("temperature_2m")
        val apparent = current.optDouble("apparent_temperature", temp)
        val humidity = current.optInt("relative_humidity_2m", 0)
        val wind = current.optDouble("wind_speed_10m", 0.0)
        val code = current.optInt("weather_code", 0)

        val daily = root.optJSONObject("daily")
        val minArr = daily?.optJSONArray("temperature_2m_min")
        val maxArr = daily?.optJSONArray("temperature_2m_max")
        val tempMin = if (minArr != null && minArr.length() > 0) minArr.optDouble(0, temp) else temp
        val tempMax = if (maxArr != null && maxArr.length() > 0) maxArr.optDouble(0, temp) else temp

        return WeatherForecast(
            temperatureC = temp,
            apparentTemperatureC = apparent,
            tempMinC = tempMin,
            tempMaxC = tempMax,
            humidityPercent = humidity,
            windSpeedKmh = wind,
            weatherCode = code
        )
    }

    fun wmoCodeToFrenchDescription(code: Int): String = when (code) {
        0 -> "Ciel dégagé"
        1 -> "Peu nuageux"
        2 -> "Partiellement nuageux"
        3 -> "Couvert"
        45, 48 -> "Brouillard"
        51, 53, 55 -> "Bruine"
        56, 57 -> "Bruine verglaçante"
        61 -> "Pluie faible"
        63 -> "Pluie modérée"
        65 -> "Pluie forte"
        66, 67 -> "Pluie verglaçante"
        71, 73, 75, 77 -> "Neige"
        80, 81, 82 -> "Averses"
        85, 86 -> "Averses de neige"
        95 -> "Orage"
        96, 99 -> "Orage avec grêle"
        else -> "Conditions variables"
    }

    fun wmoCodeToGlyph(code: Int): String = when (code) {
        0 -> "☀"
        1, 2 -> "⛅"
        3 -> "☁"
        45, 48 -> "🌫"
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> "🌧"
        71, 73, 75, 77, 85, 86 -> "❄"
        95, 96, 99 -> "⚡"
        else -> "◈"
    }

    fun formatTemperature(tempC: Double): String = "${tempC.roundToInt()}°"

    fun formatDetailsLine(forecast: WeatherForecast): String {
        val min = forecast.tempMinC.roundToInt()
        val max = forecast.tempMaxC.roundToInt()
        val wind = forecast.windSpeedKmh.roundToInt()
        return "Min ${min}° • Max ${max}° • ${wind} km/h"
    }

    /**
     * Reads UTF-8 text from [input] strictly up to [maxBytes], failing fast if exceeded.
     */
    fun readBoundedStream(input: InputStream, maxBytes: Int = MAX_RESPONSE_BYTES): String {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                throw IOException("Open-Meteo response exceeded $maxBytes bytes")
            }
            out.write(buffer, 0, read)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = false
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("User-Agent", "jkOS-Android/2.0")
        }
        try {
            val status = conn.responseCode
            if (status !in 200..299) {
                throw IllegalStateException("Open-Meteo HTTP $status")
            }
            conn.inputStream.use { stream ->
                return readBoundedStream(stream, MAX_RESPONSE_BYTES)
            }
        } finally {
            conn.disconnect()
        }
    }
}
