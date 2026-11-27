package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalJarvisColors

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    backgroundColor: Color = LocalJarvisColors.current.glassSurface,
    borderWidth: Dp = 1.dp,
    glowAccent: Color = LocalJarvisColors.current.accent,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = backgroundColor,
        border = BorderStroke(
            width = borderWidth,
            brush = Brush.linearGradient(
                colors = listOf(
                    glowAccent.copy(alpha = 0.48f),
                    glowAccent.copy(alpha = 0.14f),
                    LocalJarvisColors.current.secondaryAccent.copy(alpha = 0.32f)
                )
            )
        ),
        tonalElevation = 4.dp,
        content = content
    )
}
