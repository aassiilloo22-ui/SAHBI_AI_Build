package com.sahbiai.app

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.sin

@Composable
fun AssilianoAvatar(isListening: Boolean, isSpeaking: Boolean, modifier: Modifier = Modifier) {
    val motion = rememberInfiniteTransition(label = "assiliano_motion")
    val breath by motion.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath")
    val blink by motion.animateFloat(1f, 0.06f, infiniteRepeatable(tween(120, delayMillis = 3100), RepeatMode.Reverse), label = "blink")
    val talk by motion.animateFloat(0.08f, 1f, infiniteRepeatable(tween(150, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "talk")
    val glow = if (isListening) Color(0xFF4BE2D0) else Color(0xFF9D83FF)

    Canvas(modifier) {
        val cx = size.width / 2f
        val cy = size.height * 0.48f
        val u = (size.minDimension / 270f).coerceAtMost(1.25f)
        val bob = sin(breath * Math.PI).toFloat() * 4.5f * u
        val hy = cy - 8f * u + bob
        val headW = 116f * u
        val headH = 146f * u
        val head = Offset(cx, hy)

        // Soft studio halo and subtle orbital rings.
        drawCircle(
            Brush.radialGradient(
                listOf(glow.copy(alpha = if (isListening) 0.30f else 0.20f), Color(0xFF4C5B91).copy(alpha = 0.08f), Color.Transparent),
                head, 150f * u
            ), 150f * u, head
        )
        drawCircle(glow.copy(alpha = 0.16f), 119f * u, head, style = Stroke(1.2f * u))
        if (isListening) {
            drawCircle(glow.copy(alpha = 0.75f), 128f * u, head, style = Stroke(2.2f * u))
            drawCircle(glow.copy(alpha = 0.5f), 5f * u, Offset(cx + 132f*u, hy - 24f*u))
        }

        // Shoulders, jacket and neck.
        drawOval(
            Brush.verticalGradient(listOf(Color(0xFF465078), Color(0xFF151C35))),
            Offset(cx - 112f*u, hy + 100f*u), Size(224f*u, 118f*u)
        )
        drawRoundRect(
            Brush.linearGradient(listOf(Color(0xFF343E62), Color(0xFF11182D))),
            Offset(cx - 78f*u, hy + 88f*u), Size(156f*u, 100f*u), CornerRadius(42f*u)
        )
        drawRoundRect(Color(0xFFB97865), Offset(cx - 17f*u, hy + 64f*u), Size(34f*u, 42f*u), CornerRadius(12f*u))
        drawLine(Color(0xFF9C8BCE).copy(alpha = 0.75f), Offset(cx - 43f*u, hy + 104f*u), Offset(cx, hy + 137f*u), 2f*u)
        drawLine(Color(0xFF9C8BCE).copy(alpha = 0.75f), Offset(cx + 43f*u, hy + 104f*u), Offset(cx, hy + 137f*u), 2f*u)
        drawRoundRect(glow.copy(alpha = 0.85f), Offset(cx - 25f*u, hy + 113f*u), Size(50f*u, 3f*u), CornerRadius(2f*u))

        // Ears and softly shaded face.
        drawOval(Color(0xFFB97865), Offset(cx - 65f*u, hy + 20f*u), Size(19f*u, 32f*u))
        drawOval(Color(0xFFB97865), Offset(cx + 46f*u, hy + 20f*u), Size(19f*u, 32f*u))
        drawOval(
            Brush.linearGradient(listOf(Color(0xFFFFDCC2), Color(0xFFE9B99D), Color(0xFFC98770))),
            Offset(cx - headW/2f, hy - headH/2f), Size(headW, headH)
        )
        drawOval(Color.White.copy(alpha = 0.10f), Offset(cx - 45f*u, hy - 52f*u), Size(26f*u, 65f*u))

        // Hair silhouette and swept fringe.
        drawArc(Color(0xFF171827), 180f, 180f, false,
            Offset(cx - headW/2f - 4f*u, hy - headH/2f - 12f*u),
            Size(headW + 8f*u, 94f*u), style = Stroke(22f*u, cap = StrokeCap.Round))
        drawOval(Color(0xFF171827), Offset(cx - 56f*u, hy - 69f*u), Size(38f*u, 34f*u))
        drawOval(Color(0xFF171827), Offset(cx + 21f*u, hy - 72f*u), Size(39f*u, 35f*u))
        drawArc(Color(0xFF343449), 205f, 105f, false,
            Offset(cx - 51f*u, hy - 80f*u), Size(104f*u, 54f*u),
            style = Stroke(5f*u, cap = StrokeCap.Round))

        // Brows and expressive eyes.
        val eyeY = hy - 4f*u
        drawLine(Color(0xFF49313A), Offset(cx - 39f*u, eyeY - 17f*u), Offset(cx - 17f*u, eyeY - 19f*u), 3f*u, StrokeCap.Round)
        drawLine(Color(0xFF49313A), Offset(cx + 17f*u, eyeY - 19f*u), Offset(cx + 39f*u, eyeY - 17f*u), 3f*u, StrokeCap.Round)
        val eyeHeight = (3f + 10f * blink) * u
        drawOval(Color(0xFFFFF8F1), Offset(cx - 39f*u, eyeY - eyeHeight/2f), Size(23f*u, eyeHeight))
        drawOval(Color(0xFFFFF8F1), Offset(cx + 16f*u, eyeY - eyeHeight/2f), Size(23f*u, eyeHeight))
        if (blink > 0.35f) {
            drawCircle(Color(0xFF68483D), 5.4f*u, Offset(cx - 27f*u, eyeY))
            drawCircle(Color(0xFF68483D), 5.4f*u, Offset(cx + 28f*u, eyeY))
            drawCircle(Color.White, 1.8f*u, Offset(cx - 28f*u, eyeY - 2f*u))
            drawCircle(Color.White, 1.8f*u, Offset(cx + 27f*u, eyeY - 2f*u))
        }

        // Nose, cheeks and mouth animation synced to TTS state.
        drawLine(Color(0xFFB97968).copy(alpha = 0.8f), Offset(cx, hy + 1f*u), Offset(cx - 3f*u, hy + 19f*u), 2f*u, StrokeCap.Round)
        drawArc(Color(0xFFB97968).copy(alpha = 0.65f), 5f, 170f, false,
            Offset(cx - 8f*u, hy + 13f*u), Size(16f*u, 9f*u), style = Stroke(1.5f*u))
        drawOval(Color(0xFFE98F91).copy(alpha = 0.17f), Offset(cx - 48f*u, hy + 20f*u), Size(22f*u, 10f*u))
        drawOval(Color(0xFFE98F91).copy(alpha = 0.17f), Offset(cx + 26f*u, hy + 20f*u), Size(22f*u, 10f*u))
        if (isSpeaking) {
            val mouthH = (5f + talk * 14f) * u
            drawRoundRect(Color(0xFF713D48), Offset(cx - 11f*u, hy + 34f*u - mouthH/2f), Size(22f*u, mouthH), CornerRadius(8f*u))
            if (mouthH > 13f*u) drawRoundRect(Color(0xFFFFE8E1), Offset(cx - 6f*u, hy + 34f*u - mouthH/2f), Size(12f*u, 3f*u), CornerRadius(2f*u))
        } else {
            drawArc(Color(0xFF914E55), 12f, 156f, false,
                Offset(cx - 13f*u, hy + 27f*u), Size(26f*u, 15f*u), style = Stroke(2.5f*u, cap = StrokeCap.Round))
        }
    }
}
