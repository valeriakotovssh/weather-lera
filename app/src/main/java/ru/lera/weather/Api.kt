package ru.lera.weather

import android.content.Context
import android.location.Geocoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/** Open-Meteo: бесплатный сервис погоды, ключ не нужен. */
object Api {
    private suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 20_000
        try {
            if (c.responseCode != 200) error("Сервис погоды ответил ${c.responseCode}")
            c.inputStream.bufferedReader().readText()
        } finally {
            c.disconnect()
        }
    }

    suspend fun forecast(lat: Double, lon: Double): String = get(
        "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m,surface_pressure" +
            "&hourly=temperature_2m,precipitation_probability,weather_code,is_day" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,uv_index_max,precipitation_probability_max" +
            "&wind_speed_unit=ms&forecast_days=7&timezone=auto"
    )

    suspend fun search(query: String): List<City> {
        val q = URLEncoder.encode(query, "UTF-8")
        val body = get("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=8&language=ru&format=json")
        val results = JSONObject(body).optJSONArray("results") ?: return emptyList()
        return (0 until results.length()).map { i ->
            val o = results.getJSONObject(i)
            val subtitle = listOf(o.optString("admin1"), o.optString("country")).filter { it.isNotBlank() }.joinToString(", ")
            City(o.getString("name"), subtitle, o.getDouble("latitude"), o.getDouble("longitude"))
        }
    }

    /** Название места по координатам (для карты и «моего местоположения»). */
    @Suppress("DEPRECATION")
    suspend fun placeName(context: Context, lat: Double, lon: Double): City = withContext(Dispatchers.IO) {
        val address = runCatching {
            Geocoder(context, Locale("ru")).getFromLocation(lat, lon, 1)?.firstOrNull()
        }.getOrNull()
        val name = address?.let { it.locality ?: it.subAdminArea ?: it.adminArea ?: it.countryName }
        val subtitle = listOfNotNull(address?.adminArea, address?.countryName).filter { it != name }.distinct().joinToString(", ")
        City(
            name ?: "Точка на карте",
            subtitle.ifBlank { "%.3f, %.3f".format(Locale.US, lat, lon) },
            lat, lon,
        )
    }
}
