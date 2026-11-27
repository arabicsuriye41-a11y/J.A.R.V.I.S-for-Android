package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.example.data.local.AnimationIntensity
import com.example.ui.theme.JarvisDeepBlack
import com.example.ui.theme.JarvisMidnightDark
import com.example.ui.theme.LocalJarvisColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class StarParticle(
    val xFraction: Float,
    val yFraction: Float,
    val radius: Float,
    val speed: Float,
    val phase: Float,
    val alpha: Float
)

@Composable
fun HolographicBackground(
    animationIntensity: AnimationIntensity,
    batterySaverMode: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val colors = LocalJarvisColors.current
    val effectiveIntensity = if (batterySaverMode) AnimationIntensity.LOW else animationIntensity

    val particles = remember(effectiveIntensity) {
        val rng = Random(42)
        List(effectiveIntensity.particleCount) {
            StarParticle(
                xFraction = rng.nextFloat(),
                yFraction = rng.nextFloat(),
                radius = 1.2f + rng.nextFloat() * 2.6f,
                speed = 0.25f + rng.nextFloat() * 0.75f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                alpha = 0.18f + rng.nextFloat() * 0.52f
            )
        }
    }

    val phaseProgress = if (batterySaverMode) {
        0.25f
    } else {
        val durationMs = (16000 / effectiveIntensity.speedMultiplier).toInt().coerceAtLeast(6000)
        val transition = rememberInfiniteTransition(label = "bg_particles")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = durationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "bg_phase"
        )
        anim
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        JarvisDeepBlack,
                        JarvisMidnightDark,
                        Color(0xFF040B16),
                        JarvisDeepBlack
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawHolographicGrid(colors.accent, effectiveIntensity)
            drawRadialAtmosphere(colors.accent, colors.secondaryAccent)
            drawParticles(particles, phaseProgress, colors.accent, colors.secondaryAccent)
        }
        content()
    }
}

private fun DrawScope.drawHolographicGrid(accent: Color, intensity: AnimationIntensity) {
    val step = if (intensity == AnimationIntensity.LOW) 96f else 72f
    val gridColor = accent.copy(alpha = 0.045f)
    var x = 0f
    while (x <= size.width) {
        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        x += step
    }
    var y = 0f
    while (y <= size.height) {
        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        y += step
    }
}

private fun DrawScope.drawRadialAtmosphere(accent: Color, secondary: Color) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(accent.copy(alpha = 0.11f), Color.Transparent),
            center = Offset(size.width * 0.5f, size.height * 0.22f),
            radius = size.minDimension * 0.65f
        ),
        center = Offset(size.width * 0.5f, size.height * 0.22f),
        radius = size.minDimension * 0.65f
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(secondary.copy(alpha = 0.09f), Color.Transparent),
            center = Offset(size.width * 0.85f, size.height * 0.82f),
            radius = size.minDimension * 0.55f
        ),
        center = Offset(size.width * 0.85f, size.height * 0.82f),
        radius = size.minDimension * 0.55f
    )
}

private fun DrawScope.drawParticles(
    particles: List<StarParticle>,
    progress: Float,
    accent: Color,
    secondary: Color
) {
    val twoPi = 2f * PI.toFloat()
    particles.forEachIndexed { idx, p ->
        val angle = p.phase + progress * twoPi * p.speed
        val x = ((p.xFraction + cos(angle) * 0.025f) * size.width)
        val y = (((p.yFraction - progress * 0.18f * p.speed) % 1f + 1f) % 1f) * size.height
        val pulseAlpha = p.alpha * (0.65f + 0.35f * sin(angle * 2f))
        val color = if (idx % 3 == 0) secondary else accent
        drawCircle(
            color = color.copy(alpha = pulseAlpha.coerceIn(0.05f, 0.75f)),
            radius = p.radius,
            center = Offset(x, y)
        )
    }
}
