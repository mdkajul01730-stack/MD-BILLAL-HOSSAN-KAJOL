package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LumoDarkColorScheme = darkColorScheme(
    primary = CoralPrimary,
    onPrimary = OnCoralPrimary,
    primaryContainer = CoralPrimaryContainer,
    onPrimaryContainer = TextPrimary,
    secondary = VioletSecondary,
    onSecondary = OnVioletSecondary,
    secondaryContainer = VioletSecondaryContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = AquaFreeAccent,
    onTertiary = ObsidianBg,
    tertiaryContainer = AquaContainer,
    onTertiaryContainer = AquaFreeAccent,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    outline = OutlineSubtle,
    error = ErrorRose,
    onError = ObsidianBg
)

private val LumoShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun LumoLiveTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LumoDarkColorScheme,
        typography = LumoTypography,
        shapes = LumoShapes,
        content = content
    )
}
