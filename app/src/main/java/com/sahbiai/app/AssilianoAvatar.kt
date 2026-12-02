package com.sahbiai.app

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.sin

@Composable
fun AssilianoAvatar(isListening: Boolean, isSpeaking: Boolean, modifier: Modifier = Modifier) {
    val motion = rememberInfiniteTransition(label = "assiliano_motion")
    val breath by motion.animateFloat(0f, 1f, infiniteRepeatable(tween(2100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath")
    val blink by motion.animateFloat(1f, 0.08f, infiniteRepeatable(tween(130, delayMillis = 2600), RepeatMode.Reverse), label = "blink")
    val talk by motion.animateFloat(0.12f, 1f, infiniteRepeatable(tween(180, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "talk")
    val glow = if (isListening) Color(0xFF45D9D0) else Color(0xFF9A75FF)
    Box(modifier = modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.49f
            val u = size.minDimension / 250f
            val bob = sin(breath * Math.PI).toFloat() * 5f * u
            val hy = cy - 8f * u + bob
            val hw = 112f * u
            val hh = 140f * u
            drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.25f + breath * 0.10f), Color.Transparent), Offset(cx, cy), 118f * u), 118f * u, Offset(cx, cy))
            drawRoundRect(Brush.linearGradient(listOf(Color(0xFF252B48), Color(0xFF111827))), Offset(cx - 78f*u, hy + 77f*u), Size(156f*u, 112f*u), CornerRadius(48f*u))
            drawRoundRect(glow.copy(alpha = 0.75f), Offset(cx - 43f*u, hy + 87f*u), Size(86f*u, 3f*u), CornerRadius(2f*u))
            drawRoundRect(Color(0xFFB97861), Offset(cx - 17f*u, hy + 58f*u), Size(34f*u, 38f*u), CornerRadius(12f*u))
            drawOval(Color(0xFFC98770), Offset(cx - 60f*u, hy + 35f*u), Size(20f*u, 34f*u))
            drawOval(Color(0xFFC98770), Offset(cx + 40f*u, hy + 35f*u), Size(20f*u, 34f*u))
            drawOval(Brush.linearGradient(listOf(Color(0xFFF1C5A6), Color(0xFFC98770))), Offset(cx - hw/2, hy - hh/2), Size(hw, hh))
            drawArc(Color(0xFF171522), 180f, 180f, false, Offset(cx - hw/2 - 2f*u, hy - hh/2 - 7f*u), Size(hw + 4f*u, 83f*u), style = Stroke(17f*u, cap = StrokeCap.Round))
            drawOval(Color(0xFF171522), Offset(cx - 43f*u, hy - 70f*u), Size(53f*u, 27f*u))
            val ey = hy - 3f*u
            drawOval(Color(0xFF33252B), Offset(cx - 32f*u, ey - 3f*u*blink), Size(13f*u, 5f*u + 8f*u*blink))
            drawOval(Color(0xFF33252B), Offset(cx + 19f*u, ey - 3f*u*blink), Size(13f*u, 5f*u + 8f*u*blink))
            val mh = if (isSpeaking) (5f + talk*13f)*u else 4f*u
            drawRoundRect(Color(0xFF713D43), Offset(cx - 10f*u, hy + 28f*u - mh/2), Size(20f*u, mh), CornerRadius(8f*u))
            if (isListening) drawCircle(glow.copy(alpha = 0.9f), 103f*u, Offset(cx, cy), style = Stroke(2f*u))
        }
    }
}
