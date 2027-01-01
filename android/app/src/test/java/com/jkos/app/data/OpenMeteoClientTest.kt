package com.jkos.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException

class OpenMeteoClientTest {

    @Test
    fun parseForecastJson_extractsCurrentAndDailyValues() {
        val sampleJson = """
            {
              "latitude": 48.86,
              "longitude": 2.34,
              "current": {
                "temperature_2m": 17.6,
                "apparent_temperature": 16.9,
                "relative_humidity_2m": 62,
                "weather_code": 2,
                "wind_speed_10m": 14.3
              },
              "daily": {
                "temperature_2m_max": [21.4],
                "temperature_2m_min": [11.2]
              }
            }
        """.trimIndent()

        val forecast = OpenMeteoClient.parseForecastJson(sampleJson)

        assertEquals(17.6, forecast.temperatureC, 0.001)
        assertEquals(16.9, forecast.apparentTemperatureC, 0.001)
        assertEquals(62, forecast.humidityPercent)
        assertEquals(2, forecast.weatherCode)
        assertEquals(14.3, forecast.windSpeedKmh, 0.001)
        assertEquals(11.2, forecast.tempMinC, 0.001)
        assertEquals(21.4, forecast.tempMaxC, 0.001)
        assertEquals("18°", OpenMeteoClient.formatTemperature(forecast.temperatureC))
        assertEquals("Min 11° • Max 21° • 14 km/h", OpenMeteoClient.formatDetailsLine(forecast))
    }

    @Test
    fun parseForecastJson_fallsBackGracefullyWhenDailyMissing() {
        val minimalJson = """
            {
              "current": {
                "temperature_2m": 9.2,
                "weather_code": 61
              }
            }
        """.trimIndent()

        val forecast = OpenMeteoClient.parseForecastJson(minimalJson)

        assertEquals(9.2, forecast.temperatureC, 0.001)
        assertEquals(9.2, forecast.tempMinC, 0.001)
        assertEquals(9.2, forecast.tempMaxC, 0.001)
        assertEquals("Pluie faible", OpenMeteoClient.wmoCodeToFrenchDescription(forecast.weatherCode))
        assertEquals("🌧", OpenMeteoClient.wmoCodeToGlyph(forecast.weatherCode))
    }

    @Test
    fun parseGeocodingJson_parsesFrenchCityMatches() {
        val geoJson = """
            {
              "results": [
                {
                  "name": "Lyon",
                  "admin1": "Auvergne-Rhône-Alpes",
                  "country": "France",
                  "latitude": 45.74846,
                  "longitude": 4.84671
                },
                {
                  "name": "Lyon",
                  "country": "États-Unis",
                  "latitude": 34.21,
                  "longitude": -90.54
                }
              ]
            }
        """.trimIndent()

        val results = OpenMeteoClient.parseGeocodingJson(geoJson)

        assertEquals(2, results.size)
        assertEquals("Lyon, France", results[0].displayLabel())
        assertEquals(45.74846, results[0].latitude, 0.0001)
        assertEquals(4.84671, results[0].longitude, 0.0001)
    }

    @Test
    fun parseGeocodingJson_returnsEmptyListWhenNoResultsKey() {
        val empty = OpenMeteoClient.parseGeocodingJson("""{"generationtime_ms": 0.4}""")
        assertTrue(empty.isEmpty())
    }

    @Test
    fun wmoCodeMappings_coverKeyFrenchWeatherStates() {
        assertEquals("Ciel dégagé", OpenMeteoClient.wmoCodeToFrenchDescription(0))
        assertEquals("Couvert", OpenMeteoClient.wmoCodeToFrenchDescription(3))
        assertEquals("Brouillard", OpenMeteoClient.wmoCodeToFrenchDescription(45))
        assertEquals("Neige", OpenMeteoClient.wmoCodeToFrenchDescription(73))
        assertEquals("Orage", OpenMeteoClient.wmoCodeToFrenchDescription(95))
        assertEquals("⚡", OpenMeteoClient.wmoCodeToGlyph(95))
    }

    @Test
    fun buildUrls_encodeQueryAndCapLengthAt100Chars() {
        val geoUrl = OpenMeteoClient.buildGeocodingUrl("Saint-Étienne")
        assertTrue(geoUrl.startsWith("https://geocoding-api.open-meteo.com/v1/search?name="))
        assertTrue(geoUrl.contains("language=fr"))

        val oversized = "A".repeat(160)
        assertEquals(100, OpenMeteoClient.sanitizeQuery("  $oversized  ").length)
        assertTrue(OpenMeteoClient.buildGeocodingUrl(oversized).contains("name=${"A".repeat(100)}&"))

        val forecastUrl = OpenMeteoClient.buildForecastUrl(48.8566, 2.3522)
        assertTrue(forecastUrl.startsWith("https://api.open-meteo.com/v1/forecast?latitude=48.8566&longitude=2.3522"))
    }

    @Test
    fun readBoundedStream_acceptsWithinCapAndRejectsOversizedPayload() {
        val exactCap = ByteArray(OpenMeteoClient.MAX_RESPONSE_BYTES) { 'x'.code.toByte() }
        val ok = OpenMeteoClient.readBoundedStream(ByteArrayInputStream(exactCap))
        assertEquals(OpenMeteoClient.MAX_RESPONSE_BYTES, ok.length)

        val tooBig = ByteArray(OpenMeteoClient.MAX_RESPONSE_BYTES + 1) { 'x'.code.toByte() }
        try {
            OpenMeteoClient.readBoundedStream(ByteArrayInputStream(tooBig))
            fail("Expected IOException when stream exceeds MAX_RESPONSE_BYTES")
        } catch (expected: IOException) {
            assertTrue(expected.message.orEmpty().contains("exceeded"))
        }
    }
}
