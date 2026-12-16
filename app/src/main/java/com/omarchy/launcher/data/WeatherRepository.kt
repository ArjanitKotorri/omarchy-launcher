package com.omarchy.launcher.data

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

@Immutable
data class WeatherCity(
    val id: String,
    val name: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
)

@Immutable
data class CityWeather(
    val city: WeatherCity,
    val tempC: Int,
    val feelsLikeC: Int,
    val highC: Int,
    val lowC: Int,
    val humidityPercent: Int,
    val windKmh: Int,
    val conditionLabel: String,
    val isDay: Boolean,
    val localTimeLabel: String,
)

/**
 * Zero-dependency Open-Meteo weather + city geocoding client (no API key required).
 * Supports multi-location world weather + local time per city (Omarchy Quattro style).
 */
class WeatherRepository {

    suspend fun fetchAllCities(cities: List<WeatherCity>): List<CityWeather> = withContext(Dispatchers.IO) {
        val fetched = coroutineScope {
            cities.map { city ->
                async { runCatching { fetchSingleCity(city) }.getOrNull() }
            }.awaitAll().filterNotNull()
        }
        if (fetched.isNotEmpty()) {
            _cachedWeather.value = fetched
        }
        _cachedWeather.value
    }

    suspend fun searchCities(query: String): List<WeatherCity> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext emptyList()
        val encoded = URLEncoder.encode(clean, "UTF-8")

        // 1. Primary: Open-Meteo geocoder
        val primary = runCatching {
            val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=6&language=en&format=json"
            val json = JSONObject(httpGet(url))
            val results = json.optJSONArray("results") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until results.length()) {
                    val obj = results.getJSONObject(i)
                    val name = obj.optString("name")
                    val country = obj.optString("country_code", obj.optString("country", ""))
                    val lat = obj.optDouble("latitude", Double.NaN)
                    val lon = obj.optDouble("longitude", Double.NaN)
                    if (name.isNotBlank() && !lat.isNaN() && !lon.isNaN()) {
                        add(
                            WeatherCity(
                                id = "${name.lowercase()}_${(lat * 100).roundToInt()}_${(lon * 100).roundToInt()}",
                                name = name,
                                country = country,
                                latitude = lat,
                                longitude = lon,
                            ),
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())

        if (primary.size >= 2) return@withContext primary

        // 2. Fallback: OpenStreetMap Nominatim (finds every town/municipality like Suhareka, Kosovo!)
        val osm = runCatching {
            val url = "https://nominatim.openstreetmap.org/search?q=$encoded&format=json&addressdetails=1&limit=6"
            val arr = JSONArray(httpGet(url))
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val lat = obj.optString("lat").toDoubleOrNull() ?: continue
                    val lon = obj.optString("lon").toDoubleOrNull() ?: continue
                    val addr = obj.optJSONObject("address")
                    val name = addr?.optString("city")?.takeIf { it.isNotBlank() }
                        ?: addr?.optString("town")?.takeIf { it.isNotBlank() }
                        ?: addr?.optString("village")?.takeIf { it.isNotBlank() }
                        ?: addr?.optString("municipality")?.takeIf { it.isNotBlank() }
                        ?: obj.optString("name").takeIf { it.isNotBlank() }
                        ?: obj.optString("display_name").substringBefore(',').trim()
                    val cc = addr?.optString("country_code")?.uppercase().orEmpty()
                    if (name.isNotBlank()) {
                        add(
                            WeatherCity(
                                id = "${name.lowercase()}_${(lat * 100).roundToInt()}_${(lon * 100).roundToInt()}",
                                name = name,
                                country = cc,
                                latitude = lat,
                                longitude = lon,
                            ),
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())

        (primary + osm).distinctBy { "${it.name.lowercase()}_${it.country.lowercase()}" }
    }

    /** Reverse-geocodes device coordinates into a named WeatherCity (e.g. Suhareka, XK). */
    suspend fun reverseGeocode(latitude: Double, longitude: Double): WeatherCity = withContext(Dispatchers.IO) {
        val resolved = runCatching {
            val url = "https://nominatim.openstreetmap.org/reverse?lat=$latitude&lon=$longitude&format=json&addressdetails=1"
            val json = JSONObject(httpGet(url))
            val addr = json.optJSONObject("address")
            val name = addr?.optString("city")?.takeIf { it.isNotBlank() }
                ?: addr?.optString("town")?.takeIf { it.isNotBlank() }
                ?: addr?.optString("village")?.takeIf { it.isNotBlank() }
                ?: addr?.optString("municipality")?.takeIf { it.isNotBlank() }
                ?: addr?.optString("county")?.takeIf { it.isNotBlank() }
                ?: "My Location"
            val cc = addr?.optString("country_code")?.uppercase().orEmpty()
            WeatherCity(
                id = "loc_${(latitude * 100).roundToInt()}_${(longitude * 100).roundToInt()}",
                name = name,
                country = cc,
                latitude = latitude,
                longitude = longitude,
            )
        }.getOrNull()

        resolved ?: WeatherCity(
            id = "loc_${(latitude * 100).roundToInt()}_${(longitude * 100).roundToInt()}",
            name = "My Location",
            country = "",
            latitude = latitude,
            longitude = longitude,
        )
    }

    private fun fetchSingleCity(city: WeatherCity): CityWeather {
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${city.latitude}&longitude=${city.longitude}" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m" +
            "&daily=temperature_2m_max,temperature_2m_min" +
            "&timezone=auto&forecast_days=1"

        val json = JSONObject(httpGet(url))
        val current = json.getJSONObject("current")
        val daily = json.getJSONObject("daily")
        val temp = current.optDouble("temperature_2m", 0.0).roundToInt()
        val feels = current.optDouble("apparent_temperature", temp.toDouble()).roundToInt()
        val humidity = current.optInt("relative_humidity_2m", 0)
        val wind = current.optDouble("wind_speed_10m", 0.0).roundToInt()
        val code = current.optInt("weather_code", 0)
        val isDay = current.optInt("is_day", 1) == 1
        val timeIso = current.optString("time", "")
        val localTime = timeIso.substringAfter('T', "").take(5)

        val high = daily.optJSONArray("temperature_2m_max")?.optDouble(0, temp.toDouble())?.roundToInt() ?: temp
        val low = daily.optJSONArray("temperature_2m_min")?.optDouble(0, temp.toDouble())?.roundToInt() ?: temp

        return CityWeather(
            city = city,
            tempC = temp,
            feelsLikeC = feels,
            highC = high,
            lowC = low,
            humidityPercent = humidity,
            windKmh = wind,
            conditionLabel = decodeWmoCode(code),
            isDay = isDay,
            localTimeLabel = localTime,
        )
    }

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = 7_000
            readTimeout = 7_000
            setRequestProperty("User-Agent", "OmarchyLauncher/0.14")
        }
        return try {
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun decodeWmoCode(code: Int): String = when (code) {
        0 -> "Clear"
        1 -> "Mainly Clear"
        2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Fog"
        51, 53, 55 -> "Drizzle"
        61, 63, 65 -> "Rain"
        66, 67 -> "Freezing Rain"
        71, 73, 75, 77 -> "Snow"
        80, 81, 82 -> "Showers"
        85, 86 -> "Snow Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Cloudy"
    }

    companion object {
        private val _cachedWeather = MutableStateFlow<List<CityWeather>>(emptyList())
        val cachedWeather: StateFlow<List<CityWeather>> = _cachedWeather.asStateFlow()

        val DefaultCities = listOf(
            WeatherCity("pristina", "Pristina", "XK", 42.6629, 21.1655),
            WeatherCity("london", "London", "GB", 51.5072, -0.1276),
            WeatherCity("tokyo", "Tokyo", "JP", 35.6762, 139.6503),
        )
    }
}
