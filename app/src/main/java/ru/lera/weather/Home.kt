package ru.lera.weather

// Главный экран и экран поиска
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalDateTime

// Русские названия месяцев и дней недели
private val MONTHS = listOf("января", "февраля", "марта", "апреля", "мая", "июня", "июля", "августа", "сентября", "октября", "ноября", "декабря")
private val WEEK_LONG = listOf("Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье")
private val WEEK = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

// Делает подпись вида "Пятница, 25 декабря"
private fun dateTitle(time: String): String {
    val d = LocalDateTime.parse(time)
    return "${WEEK_LONG[d.dayOfWeek.value - 1]}, ${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}"
}

// Кнопка "Где я": сначала просит разрешение на геолокацию
/** Действие «определить, где я»: спрашивает разрешение, если его ещё нет. */
@Composable
fun rememberLocate(vm: WeatherViewModel, onGranted: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) onGranted() else vm.message = "Без разрешения не узнать, где ты"
    }
    return {
        val wanted = arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
        if (wanted.any { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) onGranted() else permission.launch(wanted)
    }
}

// ГЛАВНЫЙ ЭКРАН
@Composable
fun HomeScreen(vm: WeatherViewModel) {
    val locate = rememberLocate(vm, vm::useMyLocation)
    // При самом первом запуске определяем место сами
    LaunchedEffect(Unit) { if (vm.takeFirstLaunch()) locate() }

    // Список, который прокручивается сверху вниз
    LazyColumn(
        Modifier.fillMaxSize().background(Dark).safeDrawingPadding().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            // Строка поиска и кнопка карты
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.weight(1f).height(46.dp).clip(CircleShape).background(Panel).clickable { vm.screen = Screen.SEARCH }.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Search, null, tint = Cream)
                    Text("Найти город", Modifier.padding(start = 10.dp), style = style(15, 600, Color(0xFFB7A79D)), maxLines = 1)
                }
                RoundButton({ vm.screen = Screen.MAP }, color = Green) { MapIcon() }
            }
        }
        item {
            // Кнопка "Где я" и избранные города
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Row(
                        Modifier.height(38.dp).clip(CircleShape).background(Panel).clickable(onClick = locate).padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LocateIcon()
                        Text("Где я", Modifier.padding(start = 6.dp), style = style(14, 800, Cream), maxLines = 1)
                    }
                }
                items(vm.favorites) { fav ->
                    val selected = fav.key == vm.city.key
                    Box(
                        Modifier.height(38.dp).clip(CircleShape).background(if (selected) Cream else Panel).clickable { vm.open(fav) }.padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(fav.name, style = style(14, 800, if (selected) Ink else Cream), maxLines = 1)
                    }
                }
            }
        }
        // Сообщение об ошибке, если есть
        vm.message?.let { text ->
            item {
                Text(text, Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Red).padding(14.dp), style = style(14, 800, Color.White))
            }
        }

        // Если прогноза ещё нет: кружок загрузки или кнопка "повторить"
        val f = vm.forecast
        if (f == null) {
            item {
                Column(Modifier.fillMaxWidth().padding(top = 120.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (vm.loading) CircularProgressIndicator(color = Cream) else PillButton("Попробовать снова", onClick = vm::refresh)
                }
            }
        } else {
            // Большая карточка с погодой сейчас
            item { Hero(vm, f) }
            item {
                // Совет "что надеть"
                Card(color = Green) {
                    Text("Что надеть", style = style(13, 700, Color(0xFFBFE3CD)))
                    Text(advice(f), Modifier.padding(top = 2.dp), style = style(17, 800, Color.White))
                }
            }
            item {
                Card {
                    // Прогноз по часам, листается вбок
                    Text("По часам", style = style(18, 900))
                    LazyRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        itemsIndexed(f.hours) { i, hour ->
                            Column(Modifier.width(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if (i == 0) "Сейчас" else hour.time, style = style(12, 700, if (i == 0) Green else Muted), maxLines = 1)
                                SkyIcon(hour.code, hour.isDay, Modifier.padding(vertical = 8.dp).size(30.dp))
                                Text(signed(hour.temp), style = style(16, 900))
                                Text(if (hour.rain >= 10) "${hour.rain}%" else " ", style = style(11, 700, Color(0xFF2F76B5)))
                            }
                        }
                    }
                }
            }
            // Прогноз на неделю
            item { WeekCard(f) }
            item {
                // Плитки: ветер, влажность, давление, УФ, восход, закат
                val cells = listOf(
                    "Ветер" to "${f.wind} м/с", "Влажность" to "${f.humidity}%",
                    "Давление" to "${f.pressure} мм", "УФ-индекс" to "${f.uv}",
                    "Восход" to f.sunrise, "Закат" to f.sunset,
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    cells.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { (label, value) ->
                                Column(Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(Panel).padding(16.dp)) {
                                    Text(label, style = style(13, 700, Color(0xFFB7A79D)))
                                    Text(value, style = style(22, 900, Cream), maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    "Данные Open-Meteo · обновлено ${f.time.takeLast(5)}",
                    Modifier.fillMaxWidth().padding(bottom = 16.dp), style = style(12, 600, Color(0xFF8C7F77)), textAlign = TextAlign.Center,
                )
            }
        }
    }
}

// Карточка с закруглёнными углами
@Composable
fun Card(color: Color = Cream, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(color).padding(18.dp)) { content() }
}

// Большая карточка: небо, город, температура
@Composable
private fun Hero(vm: WeatherViewModel, f: Forecast) {
    Box(Modifier.fillMaxWidth().height(340.dp).clip(RoundedCornerShape(30.dp)).background(skyBrush(f.code, f.isDay))) {
        SkyScene(f.code, f.isDay, Modifier.fillMaxWidth().height(190.dp).offset(y = 112.dp))
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(dateTitle(f.time), Modifier.weight(1f), style = style(13, 700, Color(0xDDFFFFFF)), maxLines = 1)
                RoundButton(vm::toggleFavorite, color = Color(0x33FFFFFF)) {
                    Icon(if (vm.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "В избранное", tint = Color.White)
                }
                Spacer(Modifier.width(8.dp))
                RoundButton(vm::refresh, color = Color(0x33FFFFFF)) {
                    if (vm.loading) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    else Icon(Icons.Filled.Refresh, "Обновить", tint = Color.White)
                }
            }
            // название занимает всю ширину: длинные уменьшаются или переносятся по словам
            Text(
                vm.city.name, Modifier.padding(top = 6.dp),
                style = style(if (vm.city.name.length > 16) 22 else 28, 900, Color.White), maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.weight(1f))
            Text(signed(f.temp), style = style(86, 300, Color.White), maxLines = 1)
            Text(describe(f.code), style = style(18, 900, Color.White), maxLines = 1)
            Text("Ощущается как ${signed(f.feels)}", style = style(14, 700, Color(0xDDFFFFFF)), maxLines = 1)
        }
    }
}

// Неделя
/** Неделя: полоска показывает, где день лежит между самым холодным и самым тёплым. */
@Composable
private fun WeekCard(f: Forecast) {
    // Самая низкая температура и разброс за неделю, по ним рисуются полоски
    val low = f.days.minOfOrNull { it.min } ?: 0
    val span = ((f.days.maxOfOrNull { it.max } ?: 1) - low).coerceAtLeast(1).toFloat()
    Card {
        Text("Неделя", style = style(18, 900))
        f.days.forEachIndexed { i, day ->
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (i == 0) "Сегодня" else WEEK[LocalDate.parse(day.date).dayOfWeek.value - 1], Modifier.width(72.dp), style = style(14, 800), maxLines = 1)
                SkyIcon(day.code, true, Modifier.size(28.dp))
                Text(signed(day.min), Modifier.width(46.dp), style = style(14, 700, Muted), textAlign = TextAlign.End, maxLines = 1)
                Row(Modifier.weight(1f).padding(horizontal = 10.dp).height(8.dp).clip(CircleShape).background(Color(0x22000000))) {
                    val before = (day.min - low) / span
                    val length = ((day.max - day.min) / span).coerceAtLeast(0.08f)
                    val after = (1f - before - length).coerceAtLeast(0f)
                    if (before > 0f) Spacer(Modifier.weight(before))
                    Box(Modifier.weight(length).height(8.dp).clip(CircleShape).background(Brush.horizontalGradient(listOf(Color(0xFF3E8ED0), Amber))))
                    if (after > 0f) Spacer(Modifier.weight(after))
                }
                Text(signed(day.max), Modifier.width(42.dp), style = style(14, 900), maxLines = 1)
            }
        }
    }
}

// ЭКРАН ПОИСКА
@Composable
fun SearchScreen(vm: WeatherViewModel) {
    // Кнопка "назад" на телефоне возвращает на главный экран
    BackHandler { vm.screen = Screen.HOME; vm.onQuery("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(Modifier.fillMaxSize().background(Dark).safeDrawingPadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RoundButton({ vm.screen = Screen.HOME; vm.onQuery("") }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = Cream) }
            Row(Modifier.weight(1f).height(50.dp).clip(CircleShape).background(Cream).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    if (vm.query.isEmpty()) Text("Название города", style = style(16, 600, Muted))
                    BasicTextField(
                        vm.query, vm::onQuery, Modifier.fillMaxWidth().focusRequester(focus),
                        textStyle = style(16, 800), singleLine = true, cursorBrush = SolidColor(Green),
                    )
                }
                if (vm.query.isNotEmpty()) Icon(Icons.Filled.Close, "Очистить", Modifier.clickable { vm.onQuery("") }, tint = Ink)
            }
        }
        // Подсказка под строкой поиска
        val note = when {
            vm.searchError != null -> vm.searchError
            vm.searching -> "Ищу…"
            vm.query.trim().length >= 2 && vm.results.isEmpty() -> "Такого города не нашлось"
            vm.query.isEmpty() && vm.favorites.isNotEmpty() -> "Избранное"
            else -> null
        }
        note?.let { Text(it, Modifier.padding(top = 18.dp, start = 4.dp), style = style(14, 800, Color(0xFFB7A79D))) }
        LazyColumn(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Показываем избранное или результаты поиска
            items(if (vm.query.isEmpty()) vm.favorites else vm.results) { city ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Panel).clickable { vm.open(city) }.padding(horizontal = 18.dp, vertical = 12.dp)) {
                    Text(city.name, style = style(17, 900, Cream))
                    if (city.subtitle.isNotBlank()) Text(city.subtitle, style = style(13, 600, Color(0xFFB7A79D)))
                }
            }
        }
    }
}
