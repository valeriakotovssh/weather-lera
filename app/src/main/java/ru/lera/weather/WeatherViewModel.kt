package ru.lera.weather

// "Мозг" приложения: хранит то, что на экране, и реагирует на нажатия
import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume

// Три экрана: главный, поиск и карта
enum class Screen { HOME, SEARCH, MAP }

// Точка, в которую ткнули на карте, и погода в ней
/** Точка, в которую ткнули на карте. */
data class Pin(val lat: Double, val lon: Double, val city: City? = null, val forecast: Forecast? = null, val error: String? = null)

// ViewModel не теряет данные, пока приложение открыто
class WeatherViewModel(app: Application) : AndroidViewModel(app) {
    // Маленькое хранилище на телефоне: город, избранное, последний прогноз
    private val prefs = app.getSharedPreferences("weather", Context.MODE_PRIVATE)

    // Что сейчас на экране (когда значение меняется, экран обновляется сам)
    var screen by mutableStateOf(Screen.HOME)
    var city by mutableStateOf(savedCity())
        private set
    var forecast by mutableStateOf<Forecast?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
    var favorites by mutableStateOf(loadFavorites())
        private set

    // Всё для поиска города
    var query by mutableStateOf("")
        private set
    var results by mutableStateOf<List<City>>(emptyList())
        private set
    var searching by mutableStateOf(false)
        private set
    var searchError by mutableStateOf<String?>(null)
        private set

    // Выбранная точка на карте
    var pin by mutableStateOf<Pin?>(null)
        private set

    // Фоновые задачи, чтобы отменять старые запросы
    private var loadJob: Job? = null
    private var searchJob: Job? = null
    private var pinJob: Job? = null

    // При запуске
    init {
        // Сначала показываем сохранённый прогноз: он виден даже без интернета.
        prefs.getString("cache_${city.key}", null)?.let { forecast = runCatching { parseForecast(it) }.getOrNull() }
        refresh()
    }

    // Обновить прогноз
    fun refresh() {
        loadJob?.cancel()
        loading = true
        message = null
        loadJob = viewModelScope.launch {
            val target = city
            try {
                // Скачиваем, разбираем и запоминаем на случай отсутствия интернета
                val body = Api.forecast(target.lat, target.lon)
                forecast = parseForecast(body)
                prefs.edit().putString("cache_${target.key}", body).apply()
            } catch (e: CancellationException) {
                throw e
            // Интернета нет: пишем об этом
            } catch (e: Exception) {
                message = if (forecast == null) "Нет связи. Проверь интернет" else "Нет связи, показываю прошлый прогноз"
            }
            loading = false
        }
    }

    // Выбрали другой город
    fun open(next: City) {
        city = next
        prefs.edit().putString("city", next.toJson().toString()).apply()
        forecast = prefs.getString("cache_${next.key}", null)?.let { runCatching { parseForecast(it) }.getOrNull() }
        screen = Screen.HOME
        onQuery("")
        refresh()
    }

    // Есть ли город в избранном
    val isFavorite get() = favorites.any { it.key == city.key }

    // Нажали на сердечко: добавить или убрать
    fun toggleFavorite() {
        favorites = if (isFavorite) favorites.filter { it.key != city.key } else favorites + city
        val array = JSONArray()
        favorites.forEach { array.put(it.toJson()) }
        prefs.edit().putString("favorites", array.toString()).apply()
    }

    // Печатают в строке поиска
    fun onQuery(value: String) {
        query = value
        searchJob?.cancel()
        results = emptyList()
        searchError = null
        // Ищем только от двух букв
        searching = value.trim().length >= 2
        if (!searching) return
        searchJob = viewModelScope.launch {
            // Небольшая пауза, чтобы не слать запрос на каждую букву
            delay(350) // ждём, пока человек допечатает
            try {
                results = Api.search(value.trim())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                searchError = "Нет связи. Проверь интернет"
            }
            searching = false
        }
    }

    // Ткнули в карту: ставим точку, узнаём название, потом погоду
    fun tapMap(lat: Double, lon: Double) {
        pinJob?.cancel()
        pin = Pin(lat, lon)
        pinJob = viewModelScope.launch {
            val place = Api.placeName(getApplication(), lat, lon)
            pin = Pin(lat, lon, place)
            pin = try {
                Pin(lat, lon, place, parseForecast(Api.forecast(lat, lon)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Pin(lat, lon, place, error = "Не удалось узнать погоду. Проверь интернет")
            }
        }
    }

    // Закрыли карточку на карте
    fun closePin() {
        pinJob?.cancel()
        pin = null
    }

    // ГЕОЛОКАЦИЯ
    /** true только при самом первом запуске: тогда место определяется само. */
    fun takeFirstLaunch(): Boolean {
        val first = !prefs.getBoolean("asked_location", false) && !prefs.contains("city")
        prefs.edit().putBoolean("asked_location", true).apply()
        return first
    }

    /** Вызывается после того, как разрешение на геолокацию получено. */
    fun useMyLocation() = withLocation { open(Api.placeName(getApplication(), it.latitude, it.longitude)) }

    // Определяет место и передаёт координаты дальше
    fun withLocation(onFound: suspend (Location) -> Unit) {
        loading = true
        message = null
        viewModelScope.launch {
            val location = currentLocation()
            loading = false
            if (location == null) message = "Не получилось определить место. Включи геолокацию"
            else onFound(location)
        }
    }

    // Спрашивает у Android, где телефон
    @SuppressLint("MissingPermission")
    private suspend fun currentLocation(): Location? {
        val manager = getApplication<Application>().getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = manager.getProviders(true).filter { it != LocationManager.PASSIVE_PROVIDER }
        // Сначала берём последнее известное место
        val last = runCatching {
            providers.mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.time }
        }.getOrNull()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return last
        val provider = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER).firstOrNull { it in providers } ?: return last
        // Потом пробуем получить свежее, ждём не дольше 12 секунд
        val fresh = withTimeoutOrNull(12_000) {
            suspendCancellableCoroutine<Location?> { cont ->
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                runCatching {
                    manager.getCurrentLocation(provider, signal, getApplication<Application>().mainExecutor) { cont.resume(it) }
                }.onFailure { cont.resume(null) }
            }
        }
        return fresh ?: last
    }

    // Город с прошлого раза, а в первый запуск Москва
    private fun savedCity(): City = prefs.getString("city", null)
        ?.let { runCatching { City.fromJson(JSONObject(it)) }.getOrNull() }
        ?: City("Москва", "Россия", 55.7558, 37.6173)

    // Читаем список избранного из памяти
    private fun loadFavorites(): List<City> = runCatching {
        val array = JSONArray(prefs.getString("favorites", "[]"))
        (0 until array.length()).map { City.fromJson(array.getJSONObject(it)) }
    }.getOrDefault(emptyList())
}
