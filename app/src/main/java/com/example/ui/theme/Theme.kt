package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val JarvisDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = OnCyan,
    primaryContainer = CyanContainer,
    onPrimaryContainer = SkyTelemetry,
    secondary = CobaltPulse,
    onSecondary = OnCobalt,
    secondaryContainer = CobaltContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = StatusEmerald,
    onTertiary = DeepAbyss,
    tertiaryContainer = StatusEmeraldContainer,
    onTertiaryContainer = StatusEmerald,
    background = DeepAbyss,
    onBackground = TextPrimary,
    surface = MidnightNavy,
    onSurface = TextPrimary,
    surfaceVariant = SlateBlueSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = DeepAbyss,
    surfaceContainerLow = MidnightNavy,
    surfaceContainer = SlateBlueSurface,
    surfaceContainerHigh = ElevatedConsole,
    surfaceContainerHighest = InteractivePanel,
    outline = BorderGlow,
    outlineVariant = SubtleDivider,
    error = StatusCrimson,
    onError = TextPrimary,
    errorContainer = StatusCrimsonContainer,
    onErrorContainer = StatusCrimson
)

val JarvisShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun JarvisTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = JarvisDarkColorScheme,
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content
    )
}
