package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val RepStandardLightColorScheme = lightColorScheme(
    primary = CharcoalHero,
    onPrimary = InkOnDark,
    primaryContainer = WarmCanvasAlt,
    onPrimaryContainer = InkPrimary,
    secondary = AmberAccent,
    onSecondary = CharcoalHero,
    secondaryContainer = AmberSoft,
    onSecondaryContainer = AmberDeep,
    tertiary = TierGold,
    onTertiary = InkOnDark,
    background = WarmCanvas,
    onBackground = InkPrimary,
    surface = SurfaceWhite,
    onSurface = InkPrimary,
    surfaceVariant = WarmCanvasAlt,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = SurfaceWhite,
    surfaceContainerLow = WarmCanvas,
    surfaceContainer = SurfaceWhite,
    surfaceContainerHigh = WarmCanvasAlt,
    surfaceContainerHighest = CardBorder,
    outline = CardBorderStrong,
    outlineVariant = CardBorder,
    error = StatusError,
    onError = InkOnDark,
    errorContainer = StatusErrorSoft,
    onErrorContainer = StatusError
)

// Clean 8-point grid radii matching the screenshot reference
val RepStandardShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun RepStandardTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RepStandardLightColorScheme,
        typography = RepStandardTypography,
        shapes = RepStandardShapes,
        content = content
    )
}

@Composable
fun RepForgeTheme(content: @Composable () -> Unit) = RepStandardTheme(content)
