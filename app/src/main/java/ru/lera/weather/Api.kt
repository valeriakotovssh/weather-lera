package ru.lera.weather

// Всё, что касается интернета: запрос погоды, поиск города, название места
import android.content.Context
import android.location.Geocoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

// object: один общий объект на всё приложение
/** Open-Meteo: бесплатный сервис погоды, ключ не нужен. */
object Api {
    // Скачивает текст по ссылке. suspend: работает в фоне, экран не зависает
    private suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val c = URL(url).openConnection() as HttpURLConnection
        // Ждём соединения 15 секунд, ответа 20 секунд
        c.connectTimeout = 15_000
        c.readTimeout = 20_000
        try {
            // Код 200 значит "всё хорошо", иначе сообщаем об ошибке
            if (c.responseCode != 200) error("Сервис погоды ответил ${c.responseCode}")
            c.inputStream.bufferedReader().readText()
        } finally {
            // Соединение закрываем в любом случае
            c.disconnect()
        }
    }

    // Прогноз по координатам. В ссылке перечислено, что именно нам нужно
    suspend fun forecast(lat: Double, lon: Double): String = get(
        "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            // Погода прямо сейчас
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m,surface_pressure" +
            // По часам
            "&hourly=temperature_2m,precipitation_probability,weather_code,is_day" +
            // По дням
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,uv_index_max,precipitation_probability_max" +
            // Ветер в м/с, прогноз на 7 дней, часовой пояс того места
            "&wind_speed_unit=ms&forecast_days=7&timezone=auto"
    )

    // Поиск города по названию (до 8 вариантов, на русском)
    suspend fun search(query: String): List<City> {
        // Кодируем русские буквы, чтобы их можно было вставить в ссылку
        val q = URLEncoder.encode(query, "UTF-8")
        val body = get("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=8&language=ru&format=json")
        // Если ничего не нашлось, возвращаем пустой список
        val results = JSONObject(body).optJSONArray("results") ?: return emptyList()
        // Превращаем каждый найденный вариант в объект City
        return (0 until results.length()).map { i ->
            val o = results.getJSONObject(i)
            val subtitle = listOf(o.optString("admin1"), o.optString("country")).filter { it.isNotBlank() }.joinToString(", ")
            City(o.getString("name"), subtitle, o.getDouble("latitude"), o.getDouble("longitude"))
        }
    }

    // Узнаём название места по координатам средствами самого Android
    /** Название места по координатам (для карты и «моего местоположения»). */
    @Suppress("DEPRECATION")
    suspend fun placeName(context: Context, lat: Double, lon: Double): City = withContext(Dispatchers.IO) {
        val address = runCatching {
            Geocoder(context, Locale("ru")).getFromLocation(lat, lon, 1)?.firstOrNull()
        }.getOrNull()
        // Берём самое точное из доступного: город, район, область или страну
        val name = address?.let { it.locality ?: it.subAdminArea ?: it.adminArea ?: it.countryName }
        val subtitle = listOfNotNull(address?.adminArea, address?.countryName).filter { it != name }.distinct().joinToString(", ")
        // Если названия нет, пишем "Точка на карте" и координаты
        City(
            name ?: "Точка на карте",
            subtitle.ifBlank { "%.3f, %.3f".format(Locale.US, lat, lon) },
            lat, lon,
        )
    }
}
