package ru.lera.weather

// Все рисунки: небо, солнце, луна, облака, значки (картинок нет, всё нарисовано кодом)
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

// Цвет неба зависит от погоды и времени суток
/** Фон неба под текущую погоду. */
fun skyBrush(code: Int, isDay: Boolean): Brush {
    val colors = if (!isDay) listOf(Color(0xFF17213F), Color(0xFF3B3163)) else when (sky(code)) {
        Sky.CLEAR, Sky.CLOUDY -> listOf(Color(0xFF3E8ED0), Color(0xFF8CC7E8))
        Sky.SNOW -> listOf(Color(0xFF5B7896), Color(0xFF9DB4C8))
        Sky.STORM -> listOf(Color(0xFF2E2B45), Color(0xFF585274))
        else -> listOf(Color(0xFF4C6272), Color(0xFF8497A3))
    }
    return Brush.verticalGradient(colors)
}

// Анимированное небо
/** Живое небо: солнце, луна, облака, дождь, снег, туман, молнии. */
@Composable
fun SkyScene(code: Int, isDay: Boolean, modifier: Modifier = Modifier) {
    // Два бесконечных счётчика: медленный и быстрый, они двигают картинку
    val transition = rememberInfiniteTransition(label = "sky")
    val slow by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "slow")
    val fast by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "fast")
    // Canvas: холст, на котором рисуем
    Canvas(modifier) {
        val s = sky(code)
        val u = size.height / 100f
        val wave = sin(slow * 2f * PI.toFloat())
        // Ночью добавляем звёзды
        if (!isDay) stars(slow)
        val orb = Offset(size.width - 34f * u, 34f * u)
        if (s == Sky.CLEAR || s == Sky.CLOUDY) if (isDay) sun(orb, 17f * u, slow) else moon(orb, 16f * u)
        // Что в небе: ничего, облачко или тучи
        when (s) {
            Sky.CLEAR -> Unit
            Sky.CLOUDY -> cloud(Offset(orb.x - 14f * u + wave * 5f * u, 52f * u), 1.0f * u, Color.White)
            else -> {
                val dim = if (s == Sky.STORM) Color(0xFFB9B5CC) else Color(0xFFE9EEF2)
                cloud(Offset(size.width - 62f * u - wave * 4f * u, 24f * u), 0.8f * u, dim.copy(alpha = 0.55f))
                cloud(Offset(size.width - 36f * u + wave * 4f * u, 42f * u), 1.15f * u, dim)
            }
        }
        // Осадки: дождь, снег или туман
        val left = size.width - 68f * u
        when (s) {
            Sky.RAIN, Sky.STORM -> repeat(14) { i ->
                val p = (fast + i * 0.37f) % 1f
                val x = left + i * 4.6f * u - p * 5f * u
                val y = 56f * u + p * 38f * u
                drawLine(Color(0xFFCDEBFF).copy(alpha = 1f - p * 0.7f), Offset(x, y), Offset(x - 2f * u, y + 6f * u), 1.3f * u, StrokeCap.Round)
            }
            Sky.SNOW -> repeat(18) { i ->
                val p = (slow * 3f + i * 0.29f) % 1f
                val x = left + i * 3.6f * u + sin(p * 6f + i) * 3f * u
                drawCircle(Color.White.copy(alpha = 1f - p * 0.6f), (1f + i % 3 * 0.5f) * u, Offset(x, 54f * u + p * 42f * u))
            }
            Sky.FOG -> repeat(4) { i ->
                drawRoundRect(
                    Color.White.copy(alpha = 0.55f - i * 0.09f),
                    Offset(left + wave * (if (i % 2 == 0) 6f else -6f) * u, (58f + i * 9f) * u),
                    Size(64f * u, 4f * u), CornerRadius(2f * u),
                )
            }
            else -> Unit
        }
        // Молния, вспыхивает время от времени
        if (s == Sky.STORM && (slow * 6f) % 1f < 0.18f) {
            val x = size.width - 34f * u
            drawPath(
                Path().apply {
                    moveTo(x, 58f * u); lineTo(x - 9f * u, 76f * u); lineTo(x - 2f * u, 76f * u)
                    lineTo(x - 8f * u, 94f * u); lineTo(x + 8f * u, 70f * u); lineTo(x + 1f * u, 70f * u); close()
                },
                Color(0xFFFFD84D),
            )
        }
    }
}

// Солнце с вращающимися лучами
private fun DrawScope.sun(center: Offset, r: Float, t: Float) {
    val pulse = 1f + 0.06f * sin(t * 6f * PI.toFloat())
    drawCircle(Color(0x33FFF2B0), r * 1.9f * pulse, center)
    drawCircle(Color(0x55FFF2B0), r * 1.45f * pulse, center)
    rotate(t * 360f, center) {
        repeat(8) { i ->
            rotate(i * 45f, center) {
                drawLine(Color(0xFFFFD45E), Offset(center.x, center.y - r * 1.3f), Offset(center.x, center.y - r * 1.65f), r * 0.14f, StrokeCap.Round)
            }
        }
    }
    drawCircle(Color(0xFFFFD45E), r, center)
}

// Луна
private fun DrawScope.moon(center: Offset, r: Float) {
    // полумесяц: круг минус смещённый круг
    val full = Path().apply { addOval(androidx.compose.ui.geometry.Rect(center, r)) }
    val bite = Path().apply { addOval(androidx.compose.ui.geometry.Rect(center + Offset(r * 0.55f, -r * 0.3f), r * 0.85f)) }
    drawCircle(Color(0x22FFF4D6), r * 1.6f, center)
    drawPath(Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, full, bite), Color(0xFFFFF1CC), blendMode = BlendMode.SrcOver)
}

// Облако из кругов и прямоугольника
private fun DrawScope.cloud(at: Offset, k: Float, color: Color) {
    val path = Path().apply {
        addOval(androidx.compose.ui.geometry.Rect(at + Offset(-14f * k, 2f * k), 12f * k))
        addOval(androidx.compose.ui.geometry.Rect(at + Offset(2f * k, -6f * k), 17f * k))
        addOval(androidx.compose.ui.geometry.Rect(at + Offset(19f * k, 4f * k), 11f * k))
        addRoundRect(androidx.compose.ui.geometry.RoundRect(at.x - 26f * k, at.y + 2f * k, at.x + 30f * k, at.y + 17f * k, CornerRadius(8f * k)))
    }
    drawPath(path, color)
}

// Мерцающие звёзды
private fun DrawScope.stars(t: Float) {
    val r = Random(5)
    repeat(28) {
        val at = Offset(r.nextFloat() * size.width, r.nextFloat() * size.height * 0.7f)
        val phase = r.nextFloat()
        drawCircle(Color.White.copy(alpha = 0.25f + 0.65f * abs(sin((t * 3f + phase) * PI.toFloat()))), 1f + r.nextFloat() * 2.5f, at)
    }
}

// Маленькие значки для списков по часам и по дням
/** Маленький значок погоды для списков. */
@Composable
fun SkyIcon(code: Int, isDay: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val u = size.minDimension / 100f
        val s = sky(code)
        val gray = Color(0xFFA9A0A8)
        fun sunOrMoon(c: Offset, r: Float) {
            if (isDay) drawCircle(Color(0xFFF2A93B), r, c)
            else {
                val full = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r)) }
                val bite = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c + Offset(r * 0.55f, -r * 0.3f), r * 0.85f)) }
                drawPath(Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, full, bite), Color(0xFF7C6BB0))
            }
        }
        when (s) {
            Sky.CLEAR -> sunOrMoon(Offset(50f * u, 50f * u), 32f * u)
            Sky.CLOUDY -> { sunOrMoon(Offset(64f * u, 34f * u), 24f * u); cloud(Offset(44f * u, 56f * u), 1.4f * u, gray) }
            Sky.OVERCAST -> cloud(Offset(48f * u, 46f * u), 1.6f * u, gray)
            Sky.FOG -> repeat(3) { drawRoundRect(gray, Offset((12f + it * 6f) * u, (28f + it * 18f) * u), Size(70f * u, 9f * u), CornerRadius(5f * u)) }
            else -> {
                cloud(Offset(48f * u, 34f * u), 1.5f * u, if (s == Sky.STORM) Color(0xFF80769C) else gray)
                repeat(3) { i ->
                    val x = (28f + i * 21f) * u
                    if (s == Sky.SNOW) drawCircle(Color(0xFF5AA9D6), 6f * u, Offset(x, (76f + i % 2 * 10f) * u))
                    else if (s == Sky.STORM && i == 1) drawLine(Color(0xFFF2A93B), Offset(x + 4f * u, 66f * u), Offset(x - 4f * u, 94f * u), 9f * u, StrokeCap.Round)
                    else drawLine(Color(0xFF3E8ED0), Offset(x, 70f * u), Offset(x - 6f * u, 88f * u), 7f * u, StrokeCap.Round)
                }
            }
        }
    }
}

// Значок "Где я"
/** «Где я»: прицел. */
@Composable
fun LocateIcon() {
    Canvas(Modifier.size(24.dp).semantics { contentDescription = "Где я" }) {
        val u = size.minDimension / 24f
        drawCircle(Cream, 7f * u, style = Stroke(2f * u))
        drawCircle(Cream, 2.5f * u)
        listOf(Offset(0f, -1f), Offset(0f, 1f), Offset(-1f, 0f), Offset(1f, 0f)).forEach {
            drawLine(Cream, center + it * (7f * u), center + it * (11f * u), 2f * u, StrokeCap.Round)
        }
    }
}

// Значок карты
/** «Карта»: сложенный лист. */
@Composable
fun MapIcon() {
    Canvas(Modifier.size(24.dp).semantics { contentDescription = "Карта" }) {
        val u = size.minDimension / 24f
        val sheet = Path().apply {
            moveTo(2f * u, 6f * u); lineTo(9f * u, 3f * u); lineTo(15f * u, 6f * u); lineTo(22f * u, 3f * u)
            lineTo(22f * u, 18f * u); lineTo(15f * u, 21f * u); lineTo(9f * u, 18f * u); lineTo(2f * u, 21f * u); close()
        }
        drawPath(sheet, Color.White, style = Stroke(2f * u, join = StrokeJoin.Round))
        drawLine(Color.White, Offset(9f * u, 3f * u), Offset(9f * u, 18f * u), 2f * u)
        drawLine(Color.White, Offset(15f * u, 6f * u), Offset(15f * u, 21f * u), 2f * u)
    }
}
