package com.ryujini.jinijanggi.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.ryujini.jinijanggi.game.WeatherKind
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * 대국 중 가끔 찾아오는 눈·비 연출.
 *
 * [progress] 는 연출이 시작된 뒤 흐른 정도(0 → 1)입니다.
 * 눈송이·빗줄기는 판 위를 지나가되, 알이나 격자선을 가리지 않을 만큼 가늘고 옅습니다.
 */
@Composable
fun WeatherOverlay(
    kind: WeatherKind,
    progress: Float,
    seed: Int,
    modifier: Modifier = Modifier
) {
    if (kind == WeatherKind.NONE) return
    Canvas(modifier = modifier) {
        val p = progress.coerceIn(0f, 1f)
        val envelope = minOf(p / 0.08f, (1f - p) / 0.12f).coerceIn(0f, 1f)
        if (envelope <= 0f) return@Canvas
        when (kind) {
            WeatherKind.SNOW -> drawSnow(p, seed, envelope)
            WeatherKind.RAIN -> drawRain(p, seed, envelope)
            WeatherKind.NONE -> Unit
        }
    }
}

private data class Flake(
    val x: Float,
    val y0: Float,
    val speed: Float,
    val size: Float,
    val drift: Float,
    val phase: Float
)

private fun DrawScope.drawSnow(progress: Float, seed: Int, envelope: Float) {
    val rnd = Random(seed * 131 + 7)
    val flakes = List(78) {
        Flake(
            x = rnd.nextFloat(),
            y0 = rnd.nextFloat(),
            speed = 0.55f + rnd.nextFloat() * 0.85f,
            size = 1.1f + rnd.nextFloat() * 2.0f,
            drift = 0.006f + rnd.nextFloat() * 0.020f,
            phase = rnd.nextFloat() * 6.283f
        )
    }
    flakes.forEach { f ->
        val y = ((f.y0 + progress * f.speed) % 1.08f) * size.height - size.height * 0.04f
        val x = f.x * size.width + sin((progress * 2.6f + f.phase).toDouble() * PI).toFloat() * size.width * f.drift
        val a = (0.42f + 0.42f * (1f - f.speed / 1.4f)) * envelope
        drawCircle(Color.White.copy(alpha = a.coerceIn(0f, 0.9f)), f.size, Offset(x, y))
        // 아주 옅은 번짐 — 눈송이가 부드럽게 보이도록
        drawCircle(Color.White.copy(alpha = a * 0.22f), f.size * 2.4f, Offset(x, y))
    }
}

private fun DrawScope.drawRain(progress: Float, seed: Int, envelope: Float) {
    val rnd = Random(seed * 197 + 11)
    val drops = List(88) {
        Flake(
            x = rnd.nextFloat(),
            y0 = rnd.nextFloat(),
            speed = 1.7f + rnd.nextFloat() * 1.3f,
            size = 0.010f + rnd.nextFloat() * 0.022f,
            drift = -0.10f - rnd.nextFloat() * 0.06f,
            phase = 0f
        )
    }
    drops.forEach { d ->
        val y = ((d.y0 + progress * d.speed) % 1.10f) * size.height - size.height * 0.05f
        val x = d.x * size.width
        val len = size.height * d.size
        drawLine(
            color = Color(0xFFD8ECF6).copy(alpha = (0.30f * envelope).coerceIn(0f, 0.45f)),
            start = Offset(x, y),
            end = Offset(x + size.width * d.drift * 0.35f, y + len),
            strokeWidth = 1.3f,
            cap = StrokeCap.Round
        )
    }
}
