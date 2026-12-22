package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VibeSpotDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = OnCyan,
    primaryContainer = CyanMuted,
    onPrimaryContainer = TextPrimary,
    secondary = NeonCoral,
    onSecondary = OnCoral,
    secondaryContainer = SurfaceElevated,
    onSecondaryContainer = CoralSoft,
    tertiary = SolarGold,
    onTertiary = OnGold,
    background = MidnightVoid,
    onBackground = TextPrimary,
    surface = DeepIndigo,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceIndigo,
    onSurfaceVariant = TextSecondary,
    outline = OutlineSubtle,
    outlineVariant = OutlineGlow,
    error = ErrorRed,
    onError = OnCoral
)

val VibeSpotShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun VibeSpotTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VibeSpotDarkColorScheme,
        typography = VibeSpotTypography,
        shapes = VibeSpotShapes,
        content = content
    )
}
