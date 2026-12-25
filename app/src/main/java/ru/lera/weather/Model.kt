package ru.lera.weather

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

data class City(val name: String, val subtitle: String, val lat: Double, val lon: Double) {
    /** Один и тот же город может прийти с чуть разными координатами. */
    val key: String get() = "%.2f;%.2f".format(Locale.US, lat, lon)

    fun toJson(): JSONObject = JSONObject().put("name", name).put("subtitle", subtitle).put("lat", lat).put("lon", lon)

    companion object {
        fun fromJson(o: JSONObject) = City(o.getString("name"), o.optString("subtitle"), o.getDouble("lat"), o.getDouble("lon"))
    }
}

data class Hour(val time: String, val temp: Int, val code: Int, val rain: Int, val isDay: Boolean)

data class Day(val date: String, val min: Int, val max: Int, val code: Int, val rain: Int)

data class Forecast(
    val temp: Int,
    val feels: Int,
    val humidity: Int,
    val wind: Int,
    val pressure: Int,
    val code: Int,
    val isDay: Boolean,
    val time: String,
    val uv: Int,
    val sunrise: String,
    val sunset: String,
    val hours: List<Hour>,
    val days: List<Day>,
)

private fun JSONArray.int(i: Int): Int = if (isNull(i)) 0 else getDouble(i).roundToInt()

/** Разбор ответа Open-Meteo /v1/forecast. */
fun parseForecast(body: String): Forecast {
    val json = JSONObject(body)
    val now = json.getJSONObject("current")
    val h = json.getJSONObject("hourly")
    val d = json.getJSONObject("daily")

    val times = h.getJSONArray("time")
    val currentHour = now.getString("time").take(13)
    var start = 0
    for (i in 0 until times.length()) if (times.getString(i).startsWith(currentHour)) { start = i; break }
    val hours = (start until minOf(start + 24, times.length())).map { i ->
        Hour(
            time = times.getString(i).substring(11, 16),
            temp = h.getJSONArray("temperature_2m").int(i),
            code = h.getJSONArray("weather_code").int(i),
            rain = h.getJSONArray("precipitation_probability").int(i),
            isDay = h.getJSONArray("is_day").int(i) == 1,
        )
    }
    val dates = d.getJSONArray("time")
    val days = (0 until dates.length()).map { i ->
        Day(
            date = dates.getString(i),
            min = d.getJSONArray("temperature_2m_min").int(i),
            max = d.getJSONArray("temperature_2m_max").int(i),
            code = d.getJSONArray("weather_code").int(i),
            rain = d.getJSONArray("precipitation_probability_max").int(i),
        )
    }
    return Forecast(
        temp = now.getDouble("temperature_2m").roundToInt(),
        feels = now.getDouble("apparent_temperature").roundToInt(),
        humidity = now.getDouble("relative_humidity_2m").roundToInt(),
        wind = now.getDouble("wind_speed_10m").roundToInt(),
        pressure = (now.getDouble("surface_pressure") * 0.750062).roundToInt(), // гПа → мм рт. ст.
        code = now.getInt("weather_code"),
        isDay = now.getInt("is_day") == 1,
        time = now.getString("time"),
        uv = d.getJSONArray("uv_index_max").int(0),
        sunrise = d.getJSONArray("sunrise").getString(0).takeLast(5),
        sunset = d.getJSONArray("sunset").getString(0).takeLast(5),
        hours = hours,
        days = days,
    )
}

enum class Sky { CLEAR, CLOUDY, OVERCAST, FOG, RAIN, SNOW, STORM }

/** Коды погоды WMO, которые отдаёт Open-Meteo. */
fun sky(code: Int): Sky = when (code) {
    0 -> Sky.CLEAR
    1, 2 -> Sky.CLOUDY
    45, 48 -> Sky.FOG
    in 51..67, in 80..82 -> Sky.RAIN
    in 71..77, 85, 86 -> Sky.SNOW
    in 95..99 -> Sky.STORM
    else -> Sky.OVERCAST
}

fun describe(code: Int): String = when (code) {
    0 -> "Ясно"
    1 -> "Почти ясно"
    2 -> "Переменная облачность"
    3 -> "Пасмурно"
    45, 48 -> "Туман"
    in 51..55 -> "Морось"
    56, 57 -> "Ледяная морось"
    in 61..65 -> "Дождь"
    66, 67 -> "Ледяной дождь"
    in 71..77 -> "Снег"
    in 80..82 -> "Ливень"
    85, 86 -> "Снегопад"
    in 95..99 -> "Гроза"
    else -> "Облачно"
}

/** Короткий совет «что надеть». */
fun advice(f: Forecast): String {
    val wet = sky(f.code) == Sky.RAIN || sky(f.code) == Sky.STORM || f.hours.take(8).any { it.rain >= 60 && it.temp > 0 }
    val clothes = when {
        f.feels <= -20 -> "Мороз! Пуховик, шапка, шарф и тёплые варежки"
        f.feels <= -5 -> "Зимняя куртка, шапка и перчатки"
        f.feels <= 5 -> "Тёплая куртка и шапка"
        f.feels <= 14 -> "Куртка или плотная кофта"
        f.feels <= 21 -> "Хватит лёгкой кофты"
        else -> "Жарко: футболка и вода с собой"
    }
    return if (wet) "$clothes. Захвати зонт" else clothes
}

fun signed(t: Int): String = if (t > 0) "+$t°" else "$t°"
