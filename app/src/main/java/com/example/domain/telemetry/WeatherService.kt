package com.example.domain.telemetry

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class WeatherSnapshot(
    val temperatureC: Int? = null,
    val locationLabel: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class WeatherService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()
) {
    /**
     * Fetches real current temperature for the requested city using Open-Meteo's free,
     * keyless Geocoding and Forecast APIs.
     */
    suspend fun fetchWeatherForCity(cityQuery: String): WeatherSnapshot = withContext(Dispatchers.IO) {
        val cleanCity = cityQuery.trim()
        if (cleanCity.isEmpty()) {
            return@withContext WeatherSnapshot(errorMessage = "City not configured")
        }

        try {
            val encoded = URLEncoder.encode(cleanCity, "UTF-8")
            val geoUrl = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json"
            val geoJson = executeGetJson(geoUrl)
                ?: return@withContext WeatherSnapshot(locationLabel = cleanCity, errorMessage = "Unable to reach weather service")

            val results = geoJson.optJSONArray("results")
            if (results == null || results.length() == 0) {
                return@withContext WeatherSnapshot(locationLabel = cleanCity, errorMessage = "City not found")
            }

            val place = results.getJSONObject(0)
            val lat = place.getDouble("latitude")
            val lon = place.getDouble("longitude")
            val placeName = place.optString("name", cleanCity)
            val countryCode = place.optString("country_code", "")
            val displayLocation = if (countryCode.isNotBlank()) "$placeName, $countryCode" else placeName

            val forecastUrl = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m&timezone=auto"
            val forecastJson = executeGetJson(forecastUrl)
                ?: return@withContext WeatherSnapshot(locationLabel = displayLocation, errorMessage = "Forecast unavailable")

            val current = forecastJson.optJSONObject("current")
            val temp = if (current != null && current.has("temperature_2m")) {
                current.getDouble("temperature_2m").roundToInt()
            } else null

            WeatherSnapshot(
                temperatureC = temp,
                locationLabel = displayLocation,
                isLoading = false,
                errorMessage = if (temp == null) "Temperature unavailable" else null
            )
        } catch (e: Exception) {
            WeatherSnapshot(
                locationLabel = cleanCity,
                isLoading = false,
                errorMessage = e.localizedMessage ?: "Weather offline"
            )
        }
    }

    private fun executeGetJson(url: String): JSONObject? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "RC-Android-Assistant/1.0")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body?.string() ?: return null
            return JSONObject(body)
        }
    }
}
