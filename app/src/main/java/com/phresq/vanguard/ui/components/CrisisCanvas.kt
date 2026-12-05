package com.phresq.vanguard.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.*

/** Tunay na watawat ng Pilipinas: asul + pula, puting tatsulok, araw na 8 sinag, 3 bituin.
 *  May LIVE wave animation — gumagalaw ang araw, bituin, at shimmer. */
@Composable
fun PhilippineFlagWaveHeader() {
    val infinite = rememberInfiniteTransition(label = "ph_flag")
    val phase by infinite.animateFloat(
        initialValue = 0f, targetValue = 2f * PI.toFloat(),
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "wave_phase",
    )
    val shimmer by infinite.animateFloat(
        initialValue = -0.3f, targetValue = 1.3f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmer",
    )

    Canvas(Modifier.fillMaxWidth().height(110.dp)) {
        val w = size.width; val h = size.height
        val blue = Color(0xFF0038A3); val red = Color(0xFFCE1126)
        val gold = Color(0xFFFFCD116); val white = Color.White
        val wind = (0.6f + 0.4f * sin(phase * 0.5f).toFloat())
        val wave = 12f * wind * (sin(phase) + 0.35f * sin(2f * phase + 0.7f)).toFloat()

        // Waving stripes — right edge moves with the phase
        fun stripe(top: Float, bottom: Float, color: Color) {
            val p = Path().apply {
                moveTo(0f, top + wave * 0.3f)
                lineTo(w * 0.5f, top - wave)
                lineTo(w, top + wave * 0.5f)
                lineTo(w, bottom + wave * 0.5f)
                lineTo(w * 0.5f, bottom - wave)
                lineTo(0f, bottom + wave * 0.3f)
                close()
            }
            drawPath(p, color)
            // cloth fold shading — moves with the wind phase
            val shade = Path().apply {
                moveTo(w * 0.62f, top + wave * 0.4f)
                quadraticTo(w * 0.78f, (top + bottom) / 2 + wave, w * 0.62f, bottom + wave * 0.4f)
                close()
            }
            drawPath(shade, Color(0x14FFFFFF))
        }
        stripe(0f, h / 2f, blue)
        stripe(h / 2f, h, red)

        // White hoist triangle
        val tri = Path().apply {
            moveTo(0f, -wave)
            lineTo(h * 1.25f, h / 2f)
            lineTo(0f, h + wave)
            close()
        }
        drawPath(tri, white)

        // Sun with 8 rotating rays (clear, visible animation)
        val cx = h * 0.42f; val cy = h / 2f
        val sunR = h * 0.12f
        for (i in 0 until 8) {
            val a = (i * PI / 4 + phase * 0.35).toFloat()
            val x1 = cx + cos(a) * sunR * 1.25f
            val y1 = cy + sin(a) * sunR * 1.25f
            val x2 = cx + cos(a) * sunR * 1.85f
            val y2 = cy + sin(a) * sunR * 1.85f
            drawLine(gold, Offset(x1, y1), Offset(x2, y2), strokeWidth = 2.2f)
        }
        drawCircle(gold, sunR, Offset(cx, cy))

        // 3 stars, gently bobbing
        val starPos = listOf(
            Offset(h * 0.86f, h * 0.18f),
            Offset(h * 0.86f, h * 0.82f),
            Offset(h * 1.08f, h * 0.5f),
        )
        starPos.forEachIndexed { idx, base ->
            val bob = sin(phase + idx * 0.9).toFloat() * 3f
            drawStar(gold, Offset(base.x, base.y + bob), h * 0.045f)
        }

        // Sweeping shimmer across the whole flag
        val sx = shimmer * w
        drawRect(
            color = Color(0x22FFFFFF),
            topLeft = Offset(sx - 40f, 0f),
            size = androidx.compose.ui.geometry.Size(80f, h),
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStar(color: Color, center: Offset, r: Float) {
    val p = Path()
    for (i in 0..9) {
        val a = (i * PI / 5 - PI / 2 + PI / 10).toFloat()
        val rad = if (i % 2 == 0) r else r * 0.42f
        val x = center.x + cos(a) * rad
        val y = center.y + sin(a) * rad
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    drawPath(p, color)
    drawPath(p, color, style = Stroke(width = 0.6f))
}
