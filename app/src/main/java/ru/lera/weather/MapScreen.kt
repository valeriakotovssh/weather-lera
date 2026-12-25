package ru.lera.weather

// Экран с картой (карта OpenStreetMap, библиотека osmdroid)
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker

// КАРТА
/** Карта OpenStreetMap: тыкаешь в точку и видишь там погоду. */
@Composable
fun MapScreen(vm: WeatherViewModel) {
    val context = LocalContext.current
    val close = { vm.closePin(); vm.message = null; vm.screen = Screen.HOME }
    BackHandler { if (vm.pin != null) vm.closePin() else close() }

    // Метка на карте
    val marker = remember { arrayOfNulls<Marker>(1) }
    // Создаём карту один раз и настраиваем
    val map = remember {
        // load() кладёт кэш карты в папку приложения: разрешение на память не нужно
        Configuration.getInstance().load(context, context.getSharedPreferences("osmdroid", 0))
        Configuration.getInstance().userAgentValue = context.packageName
        MapView(context).apply {
            // Откуда брать картинки карты и можно ли увеличивать пальцами
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            isTilesScaledToDpi = true
            minZoomLevel = 3.0
            maxZoomLevel = 18.0
            setVerticalMapRepetitionEnabled(false)
            // Открываем карту на выбранном городе
            val start = vm.pin?.let { GeoPoint(it.lat, it.lon) } ?: GeoPoint(vm.city.lat, vm.city.lon)
            controller.setZoom(6.0)
            controller.setCenter(start)
            // Слушаем нажатия: передаём координаты точки в ViewModel
            overlays.add(MapEventsOverlay(object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                    vm.tapMap(p.latitude, p.longitude)
                    return true
                }

                override fun longPressHelper(p: GeoPoint) = false
            }))
        }
    }
    // Включаем карту при открытии экрана и выключаем при уходе
    DisposableEffect(map) {
        map.onResume()
        onDispose {
            map.onPause()
            map.onDetach()
        }
    }

    // Кнопка "Где я" на карте: переезжаем к себе и показываем погоду
    val locate = rememberLocate(vm) {
        vm.withLocation {
            map.controller.setZoom(11.0)
            map.controller.animateTo(GeoPoint(it.latitude, it.longitude))
            vm.tapMap(it.latitude, it.longitude)
        }
    }

    Box(Modifier.fillMaxSize().background(Dark).safeDrawingPadding()) {
        // Вставляем обычную карту Android внутрь экрана на Compose
        AndroidView(
            factory = { map },
            modifier = Modifier.fillMaxSize().clipToBounds(),
            update = { view ->
                // Убираем старую метку и ставим новую
                val pin = vm.pin
                marker[0]?.let { view.overlays.remove(it) }
                marker[0] = null
                if (pin != null) {
                    marker[0] = Marker(view).apply {
                        position = GeoPoint(pin.lat, pin.lon)
                        icon = pinIcon(view)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        infoWindow = null
                    }
                    view.overlays.add(marker[0])
                }
                view.invalidate()
            },
        )
        // Кнопка "назад" и подсказка сверху
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(close, Modifier.shadow(6.dp, CircleShape), color = Dark) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = Cream) }
            Spacer(Modifier.width(10.dp))
            Text(if (vm.loading) "Ищу тебя…" else vm.message ?: "Ткни в любое место", Modifier.clip(CircleShape).background(Dark).padding(horizontal = 18.dp, vertical = 11.dp), style = style(15, 800, Cream))
        }
        // Снизу: "Где я", подпись карты и карточка погоды
        Column(Modifier.align(Alignment.BottomCenter).padding(14.dp)) {
            RoundButton(locate, Modifier.align(Alignment.End).padding(bottom = 8.dp).shadow(6.dp, CircleShape), color = Dark) { LocateIcon() }
            // подпись обязательна по правилам OpenStreetMap
            Text("© OpenStreetMap", Modifier.background(Color(0xCCFFFFFF)).padding(horizontal = 6.dp), style = style(11, 600))
            vm.pin?.let { PinCard(vm, it) }
        }
    }
}

// Карточка с погодой в выбранной точке
@Composable
private fun PinCard(vm: WeatherViewModel, pin: Pin) {
    Column(Modifier.padding(top = 8.dp).fillMaxWidth().shadow(10.dp, RoundedCornerShape(28.dp)).clip(RoundedCornerShape(28.dp)).background(Cream).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(pin.city?.name ?: "Смотрю…", style = style(20, 900), maxLines = 1, overflow = TextOverflow.Ellipsis)
                pin.city?.let { Text(it.subtitle, style = style(13, 700, Muted), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            RoundButton(vm::closePin, color = Color(0x18000000)) { Icon(Icons.Filled.Close, "Закрыть", tint = Ink) }
        }
        val f = pin.forecast
        // Три состояния: ошибка, загрузка, готово
        when {
            pin.error != null -> Text(pin.error, Modifier.padding(top = 10.dp), style = style(14, 800, Red))
            f == null -> Box(Modifier.fillMaxWidth().height(90.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Green) }
            else -> {
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    SkyIcon(f.code, f.isDay, Modifier.size(60.dp))
                    Text(signed(f.temp), Modifier.padding(horizontal = 14.dp), style = style(48, 900), maxLines = 1)
                    Column(Modifier.weight(1f)) {
                        Text(describe(f.code), style = style(15, 900))
                        Text("как ${signed(f.feels)} · ветер ${f.wind} м/с", style = style(13, 700, Muted))
                    }
                }
                pin.city?.let { city -> PillButton("Подробный прогноз", Modifier.fillMaxWidth().padding(top = 10.dp)) { vm.closePin(); vm.open(city) } }
            }
        }
    }
}

// Рисуем красную точку для метки
private fun pinIcon(view: MapView): BitmapDrawable {
    val d = view.resources.displayMetrics.density
    val side = (34 * d).toInt()
    val bitmap = android.graphics.Bitmap.createBitmap(side, side, android.graphics.Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val c = side / 2f
    listOf(c to 0x55C8321F, c * 0.66f to 0xFFFFFFFF.toInt(), c * 0.46f to 0xFFC8321F.toInt()).forEach { (radius, color) ->
        paint.color = color
        canvas.drawCircle(c, c, radius, paint)
    }
    return BitmapDrawable(view.resources, bitmap)
}
