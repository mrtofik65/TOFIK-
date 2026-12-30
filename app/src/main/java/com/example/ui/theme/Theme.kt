package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TofikDarkColorScheme = darkColorScheme(
    primary = EmeraldGlow,
    onPrimary = ObsidianVoid,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = MintNeon,
    secondary = CyanSpeaking,
    onSecondary = ObsidianVoid,
    secondaryContainer = ForestCardElevated,
    onSecondaryContainer = MintWhite,
    tertiary = JadeAccent,
    onTertiary = ObsidianVoid,
    background = ObsidianBg,
    onBackground = MintWhite,
    surface = DeepForestSurface,
    onSurface = MintWhite,
    surfaceVariant = ForestCard,
    onSurfaceVariant = SageTextSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = DeepForestSurface,
    surfaceContainer = ForestCard,
    surfaceContainerHigh = ForestCardElevated,
    surfaceContainerHighest = EmeraldDim,
    outline = ForestOutline,
    outlineVariant = ForestOutlineBright,
    error = CoralAlert,
    onError = ObsidianVoid,
    errorContainer = CoralContainer,
    onErrorContainer = CoralAlert
)

private val TofikShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TofikTheme(
    content: @Composable () -> Unit
) {
    // TOFIK AI is intentionally crafted with a signature premium dark green & obsidian aesthetic.
    MaterialTheme(
        colorScheme = TofikDarkColorScheme,
        typography = AppTypography,
        shapes = TofikShapes,
        content = content
    )
}
