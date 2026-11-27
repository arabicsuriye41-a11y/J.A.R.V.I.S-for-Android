package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalJarvisColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun SoundWaveform(
    isActive: Boolean,
    amplitude: Float,
    color: Color = LocalJarvisColors.current.accent,
    barCount: Int = 28,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "waveform")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
    ) {
        val totalWidth = size.width
        val slot = totalWidth / barCount
        val barWidth = (slot * 0.48f).coerceAtLeast(3f)
        val centerY = size.height / 2f
        val effectiveAmp = if (isActive) amplitude.coerceIn(0.22f, 1.0f) else 0.1f

        for (i in 0 until barCount) {
            val centerFactor = 1f - abs((i - barCount / 2f) / (barCount / 2f)) * 0.55f
            val wave = if (isActive) {
                0.35f + 0.65f * abs(sin(phase + i * 0.45f))
            } else {
                0.2f
            }
            val barH = (size.height * effectiveAmp * wave * centerFactor).coerceIn(4f, size.height)
            val x = i * slot + (slot - barWidth) / 2f
            drawRoundRect(
                color = color.copy(alpha = if (isActive) 0.88f else 0.35f),
                topLeft = Offset(x, centerY - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
