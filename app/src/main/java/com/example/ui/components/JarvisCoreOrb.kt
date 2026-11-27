package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.AnimationIntensity
import com.example.ui.theme.LocalJarvisColors
import com.example.viewmodel.JarvisCoreState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun JarvisCoreOrb(
    coreState: JarvisCoreState,
    rmsAmplitude: Float,
    animationIntensity: AnimationIntensity,
    batterySaverMode: Boolean,
    orbSize: Dp = 180.dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalJarvisColors.current

    val stateColor by animateColorAsState(
        targetValue = when (coreState) {
            JarvisCoreState.IDLE -> colors.accent
            JarvisCoreState.LISTENING -> colors.accentGlow
            JarvisCoreState.THINKING -> colors.secondaryAccent
            JarvisCoreState.SPEAKING -> colors.accent
            JarvisCoreState.PROCESSING_COMMAND -> colors.success
            JarvisCoreState.ERROR -> colors.danger
        },
        animationSpec = tween(350),
        label = "orb_state_color"
    )

    val reactiveBoost by animateFloatAsState(
        targetValue = when (coreState) {
            JarvisCoreState.LISTENING -> 0.12f + rmsAmplitude * 0.35f
            JarvisCoreState.SPEAKING -> 0.22f
            JarvisCoreState.THINKING -> 0.16f
            JarvisCoreState.PROCESSING_COMMAND -> 0.20f
            JarvisCoreState.ERROR -> 0.14f
            JarvisCoreState.IDLE -> 0.0f
        },
        animationSpec = spring(stiffness = 380f),
        label = "orb_reactive_boost"
    )

    val speedFactor = when {
        batterySaverMode -> 0.3f
        coreState == JarvisCoreState.THINKING || coreState == JarvisCoreState.PROCESSING_COMMAND -> 2.4f
        coreState == JarvisCoreState.LISTENING || coreState == JarvisCoreState.SPEAKING -> 1.8f
        else -> 1.0f
    } * animationIntensity.speedMultiplier

    val transition = rememberInfiniteTransition(label = "jarvis_core_anim")
    val outerAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (11000 / speedFactor).toInt().coerceAtLeast(2400),
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_angle"
    )

    val innerAngle by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (7200 / speedFactor).toInt().coerceAtLeast(1800),
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_angle"
    )

    val pulse by transition.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (coreState == JarvisCoreState.SPEAKING) 520 else 1600,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "core_pulse"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(orbSize)
                .clip(CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = stateColor),
                    onClick = onClick
                )
                .testTag("jarvis_core_orb")
                .semantics {
                    contentDescription = "JARVIS Yapay Zeka Çekirdeği, Durum: ${coreState.labelTr}"
                }
        ) {
            Canvas(modifier = Modifier.size(orbSize)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension / 2f

                // Outer volumetric radial halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            stateColor.copy(alpha = 0.28f + reactiveBoost * 0.4f),
                            stateColor.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = maxR
                    ),
                    center = center,
                    radius = maxR
                )

                // Outermost segmented telemetry ring
                rotate(degrees = outerAngle, pivot = center) {
                    val r1 = maxR * 0.88f
                    val arcRectSize = Size(r1 * 2, r1 * 2)
                    val topLeft = Offset(center.x - r1, center.y - r1)
                    for (i in 0 until 4) {
                        drawArc(
                            color = stateColor.copy(alpha = 0.72f),
                            startAngle = i * 90f + 10f,
                            sweepAngle = 56f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcRectSize,
                            style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                        )
                    }
                    // Orbital dots
                    for (i in 0 until 8) {
                        val rad = (i * 45.0) * PI / 180.0
                        val px = center.x + (r1 * 1.06f * cos(rad)).toFloat()
                        val py = center.y + (r1 * 1.06f * sin(rad)).toFloat()
                        drawCircle(
                            color = stateColor.copy(alpha = if (i % 2 == 0) 0.9f else 0.35f),
                            radius = if (i % 2 == 0) 3.4f else 2f,
                            center = Offset(px, py)
                        )
                    }
                }

                // Middle counter-rotating holographic energy ring
                rotate(degrees = innerAngle, pivot = center) {
                    val r2 = maxR * (0.71f + reactiveBoost * 0.08f)
                    val arcRectSize = Size(r2 * 2, r2 * 2)
                    val topLeft = Offset(center.x - r2, center.y - r2)
                    for (i in 0 until 3) {
                        drawArc(
                            color = colors.secondaryAccent.copy(alpha = 0.85f),
                            startAngle = i * 120f + 16f,
                            sweepAngle = 78f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcRectSize,
                            style = Stroke(width = 4.2f, cap = StrokeCap.Round)
                        )
                    }
                    drawCircle(
                        color = stateColor.copy(alpha = 0.25f),
                        radius = r2 * 0.86f,
                        center = center,
                        style = Stroke(width = 1.5f)
                    )
                }

                // Audio-reactive wave ring when listening or speaking
                if (coreState == JarvisCoreState.LISTENING || coreState == JarvisCoreState.SPEAKING) {
                    val waveR = maxR * (0.56f + reactiveBoost * 0.24f) * pulse
                    drawCircle(
                        color = stateColor.copy(alpha = 0.48f),
                        radius = waveR,
                        center = center,
                        style = Stroke(width = 2.8f)
                    )
                }

                // Central luminous arc reactor core
                val coreRadius = maxR * 0.36f * pulse * (1f + reactiveBoost * 0.2f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.95f),
                            stateColor.copy(alpha = 0.88f),
                            colors.secondaryAccent.copy(alpha = 0.55f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = coreRadius * 1.45f
                    ),
                    center = center,
                    radius = coreRadius * 1.45f
                )

                drawCircle(
                    color = stateColor.copy(alpha = 0.95f),
                    radius = coreRadius * 0.52f,
                    center = center,
                    style = Stroke(width = 3f)
                )
            }

            // Center label inside the core
            Text(
                text = "J.A.R.V.I.S",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White.copy(alpha = 0.92f)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = coreState.labelTr.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = stateColor
        )
    }
}
