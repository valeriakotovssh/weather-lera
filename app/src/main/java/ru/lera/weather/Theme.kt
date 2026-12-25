package ru.lera.weather

// Оформление: цвета, шрифт и общие кнопки
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Цвета приложения
val Dark = Color(0xFF2B2523)
val Panel = Color(0xFF3A322F)
val Line = Color(0xFF5A4E48)
val Cream = Color(0xFFFFDCBF)
val Green = Color(0xFF1F7A45)
val Amber = Color(0xFFE59A3C)
val Red = Color(0xFFC8321F)
val Ink = Color(0xFF3A2A22)
val Muted = Color(0xFF8A7466)

// Шрифт Nunito разной толщины
@OptIn(ExperimentalTextApi::class)
private fun nunito(w: Int) = Font(R.font.nunito, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

val Nunito = FontFamily(nunito(300), nunito(600), nunito(700), nunito(800), nunito(900))

// Помощник: быстро задать размер, толщину и цвет текста
fun style(size: Int, weight: Int = 700, color: Color = Ink) =
    TextStyle(fontFamily = Nunito, fontSize = size.sp, fontWeight = FontWeight(weight), color = color)

// Общая тема приложения
@Composable
fun WeatherTheme(content: @Composable () -> Unit) {
    val base = Typography()
    MaterialTheme(
        colorScheme = darkColorScheme(primary = Green, background = Dark, surface = Cream, onSurface = Ink),
        typography = base.copy(bodyLarge = base.bodyLarge.copy(fontFamily = Nunito)),
        content = content,
    )
}

// Круглая кнопка
@Composable
fun RoundButton(onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Panel, content: @Composable () -> Unit) {
    Box(modifier.size(46.dp).clip(CircleShape).background(color).clickable(onClick = onClick), contentAlignment = Alignment.Center) { content() }
}

// Длинная кнопка с надписью
@Composable
fun PillButton(label: String, modifier: Modifier = Modifier, color: Color = Green, onClick: () -> Unit) {
    Box(
        modifier.height(50.dp).clip(CircleShape).background(color).clickable(onClick = onClick).padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = style(16, 800, Color.White), maxLines = 1) }
}
