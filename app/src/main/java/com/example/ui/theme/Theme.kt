package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val SwingPlaneDarkColorScheme = darkColorScheme(
    primary = FairwayEmerald,
    onPrimary = FairwayEmeraldDark,
    primaryContainer = FairwayEmeraldContainer,
    onPrimaryContainer = OnFairwayEmeraldContainer,
    secondary = TourGold,
    onSecondary = TourGoldDark,
    secondaryContainer = TourGoldContainer,
    onSecondaryContainer = OnTourGoldContainer,
    tertiary = LaserCyan,
    onTertiary = Color(0xFF003733),
    tertiaryContainer = LaserCyanContainer,
    onTertiaryContainer = OnLaserCyanContainer,
    error = SignalCrimson,
    onError = Color(0xFF420408),
    errorContainer = SignalCrimsonContainer,
    onErrorContainer = Color(0xFFFFDADA),
    background = PineObsidian,
    onBackground = ChalkWhite,
    surface = PineSurface,
    onSurface = ChalkWhite,
    surfaceVariant = PineSurfaceElevated,
    onSurfaceVariant = MistSage,
    surfaceContainerLowest = PineObsidian,
    surfaceContainerLow = PineSurface,
    surfaceContainer = PineSurfaceElevated,
    surfaceContainerHigh = PineSurfaceHighest,
    surfaceContainerHighest = Color(0xFF253B30),
    outline = PineBorder,
    outlineVariant = Color(0xFF1D2E25),
)

private val SwingPlaneLightColorScheme = lightColorScheme(
    primary = DeepFairwayPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC2F5D4),
    onPrimaryContainer = Color(0xFF00210E),
    secondary = DeepGoldSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE5A8),
    onSecondaryContainer = Color(0xFF2F1F00),
    tertiary = DeepCyanTertiary,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFA7F3EC),
    onTertiaryContainer = Color(0xFF00201D),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    background = IvoryBackground,
    onBackground = CharcoalInk,
    surface = IvorySurface,
    onSurface = CharcoalInk,
    surfaceVariant = IvorySurfaceVariant,
    onSurfaceVariant = SlateInk,
    outline = Color(0xFFC5D5CB),
)

private val SwingPlaneShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SwingPlaneTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) SwingPlaneDarkColorScheme else SwingPlaneLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SwingPlaneTypography,
        shapes = SwingPlaneShapes,
        content = content,
    )
}
