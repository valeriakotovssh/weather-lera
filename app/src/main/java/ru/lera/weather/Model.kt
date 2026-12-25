package ru.lera.weather

// Данные о погоде и всё, что с ними делается без экрана
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

// Город: название, область со страной, широта и долгота
data class City(val name: String, val subtitle: String, val lat: Double, val lon: Double) {
    // Короткий "номер" города по координатам, чтобы не путать одинаковые
    /** Один и тот же город может прийти с чуть разными координатами. */
    val key: String get() = "%.2f;%.2f".format(Locale.US, lat, lon)

    // Город в текст (JSON), чтобы сохранить на телефоне
    fun toJson(): JSONObject = JSONObject().put("name", name).put("subtitle", subtitle).put("lat", lat).put("lon", lon)

    // И обратно: из текста в город
    companion object {
        fun fromJson(o: JSONObject) = City(o.getString("name"), o.optString("subtitle"), o.getDouble("lat"), o.getDouble("lon"))
    }
}

// Один час прогноза
data class Hour(val time: String, val temp: Int, val code: Int, val rain: Int, val isDay: Boolean)

// Один день прогноза
data class Day(val date: String, val min: Int, val max: Int, val code: Int, val rain: Int)

// Весь прогноз: погода сейчас, по часам и по дням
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

// Достаёт число из списка и округляет (если пусто, то 0)
private fun JSONArray.int(i: Int): Int = if (isNull(i)) 0 else getDouble(i).roundToInt()

// ГЛАВНЫЙ РАЗБОР: превращает ответ сервиса в наши объекты
/** Разбор ответа Open-Meteo /v1/forecast. */
fun parseForecast(body: String): Forecast {
    val json = JSONObject(body)
    val now = json.getJSONObject("current")
    val h = json.getJSONObject("hourly")
    val d = json.getJSONObject("daily")

    // Ищем в списке часов текущий, чтобы не показывать прошедшие
    val times = h.getJSONArray("time")
    val currentHour = now.getString("time").take(13)
    var start = 0
    for (i in 0 until times.length()) if (times.getString(i).startsWith(currentHour)) { start = i; break }
    // Берём 24 часа, начиная с текущего
    val hours = (start until minOf(start + 24, times.length())).map { i ->
        Hour(
            time = times.getString(i).substring(11, 16),
            temp = h.getJSONArray("temperature_2m").int(i),
            code = h.getJSONArray("weather_code").int(i),
            rain = h.getJSONArray("precipitation_probability").int(i),
            isDay = h.getJSONArray("is_day").int(i) == 1,
        )
    }
    // Собираем дни недели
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
    // Складываем всё вместе
    return Forecast(
        temp = now.getDouble("temperature_2m").roundToInt(),
        feels = now.getDouble("apparent_temperature").roundToInt(),
        humidity = now.getDouble("relative_humidity_2m").roundToInt(),
        wind = now.getDouble("wind_speed_10m").roundToInt(),
        // Давление переводим из гектопаскалей в мм ртутного столба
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

// Виды неба, от них зависит картинка
enum class Sky { CLEAR, CLOUDY, OVERCAST, FOG, RAIN, SNOW, STORM }

// Сервис присылает код погоды числом, здесь переводим его в вид неба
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

// Тот же код словами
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

// Совет "что надеть"
/** Короткий совет «что надеть». */
fun advice(f: Forecast): String {
    // Нужен ли зонт: сейчас дождь или он вероятен в ближайшие 8 часов
    val wet = sky(f.code) == Sky.RAIN || sky(f.code) == Sky.STORM || f.hours.take(8).any { it.rain >= 60 && it.temp > 0 }
    // Одежда зависит от того, на сколько градусов ощущается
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

// Добавляет плюс к положительной температуре
fun signed(t: Int): String = if (t > 0) "+$t°" else "$t°"
