package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class JarvisExtendedColors(
    val accent: Color = JarvisCyan,
    val accentGlow: Color = JarvisCyanBright,
    val secondaryAccent: Color = JarvisAzure,
    val glassSurface: Color = JarvisGlassSurface,
    val glassSurfaceStrong: Color = JarvisGlassSurfaceStrong,
    val glassBorder: Color = JarvisBorderCyan,
    val subtleBorder: Color = JarvisBorderSubtle,
    val success: Color = JarvisEmerald,
    val warning: Color = JarvisAmber,
    val danger: Color = JarvisCoral,
    val textPrimary: Color = JarvisTextPrimary,
    val textSecondary: Color = JarvisTextSecondary,
    val textMuted: Color = JarvisTextMuted,
    val deepBackground: Color = JarvisDeepBlack,
    val midnightBackground: Color = JarvisMidnightDark
)

val LocalJarvisColors = staticCompositionLocalOf { JarvisExtendedColors() }

enum class ThemeAccentPreset(val displayNameTr: String, val primary: Color, val glow: Color, val secondary: Color) {
    ELECTRIC_CYAN("Elektrik Camgöbeği", JarvisCyan, JarvisCyanBright, JarvisAzure),
    COBALT_PLASMA("Kobalt Plazma", Color(0xFF40C4FF), Color(0xFF80D8FF), Color(0xFF536DFE)),
    NEURAL_EMERALD("Nöral Zümrüt", Color(0xFF00E5B0), Color(0xFF64FFDA), Color(0xFF00B0FF))
}

private val JarvisShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun JarvisTheme(
    accentPreset: ThemeAccentPreset = ThemeAccentPreset.ELECTRIC_CYAN,
    content: @Composable () -> Unit
) {
    val extendedColors = JarvisExtendedColors(
        accent = accentPreset.primary,
        accentGlow = accentPreset.glow,
        secondaryAccent = accentPreset.secondary,
        glassBorder = accentPreset.primary.copy(alpha = 0.38f)
    )

    val colorScheme = darkColorScheme(
        primary = accentPreset.primary,
        onPrimary = JarvisDeepBlack,
        primaryContainer = JarvisMidnightElevated,
        onPrimaryContainer = accentPreset.glow,
        secondary = accentPreset.secondary,
        onSecondary = JarvisTextPrimary,
        secondaryContainer = JarvisMidnightBlue,
        onSecondaryContainer = JarvisTextPrimary,
        tertiary = JarvisEmerald,
        onTertiary = JarvisDeepBlack,
        background = JarvisDeepBlack,
        onBackground = JarvisTextPrimary,
        surface = JarvisMidnightDark,
        onSurface = JarvisTextPrimary,
        surfaceVariant = JarvisMidnightBlue,
        onSurfaceVariant = JarvisTextSecondary,
        outline = accentPreset.primary.copy(alpha = 0.35f),
        outlineVariant = JarvisBorderSubtle,
        error = JarvisCoral,
        onError = JarvisDeepBlack
    )

    CompositionLocalProvider(LocalJarvisColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = JarvisTypography,
            shapes = JarvisShapes,
            content = content
        )
    }
}
