package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Pro-Tour Dark Studio Palette
val PineObsidian = Color(0xFF0A110E)
val PineSurface = Color(0xFF101B16)
val PineSurfaceElevated = Color(0xFF16241D)
val PineSurfaceHighest = Color(0xFF1E3128)
val PineBorder = Color(0xFF284034)

val FairwayEmerald = Color(0xFF3BE882)
val FairwayEmeraldDark = Color(0xFF063A1D)
val FairwayEmeraldContainer = Color(0xFF123B26)
val OnFairwayEmeraldContainer = Color(0xFFA8F7C6)

val TourGold = Color(0xFFF5B841)
val TourGoldDark = Color(0xFF3F2C00)
val TourGoldContainer = Color(0xFF3D2E0C)
val OnTourGoldContainer = Color(0xFFFFE1A3)

val LaserCyan = Color(0xFF2EE6D6)
val LaserCyanContainer = Color(0xFF0E3835)
val OnLaserCyanContainer = Color(0xFFA8F7F0)

val SignalCrimson = Color(0xFFFF5A5F)
val SignalCrimsonContainer = Color(0xFF471619)

val ChalkWhite = Color(0xFFF2F7F4)
val MistSage = Color(0xFFA2B5AA)
val MutedPine = Color(0xFF6B8074)

// Daylight Augusta Light Fallback Palette
val IvoryBackground = Color(0xFFF5F8F5)
val IvorySurface = Color(0xFFFFFFFF)
val IvorySurfaceVariant = Color(0xFFE6EFE9)
val DeepFairwayPrimary = Color(0xFF0E7C42)
val DeepGoldSecondary = Color(0xFF9A6B00)
val DeepCyanTertiary = Color(0xFF006D65)
val CharcoalInk = Color(0xFF101C16)
val SlateInk = Color(0xFF475B50)

// High-Visibility Laser Drawing Colors (ARGB Longs for serialization + Compose Color)
data class LaserSwatch(
    val name: String,
    val argb: Long,
) {
    val color: Color get() = Color(argb)
}

val DrawingColorPalette: List<LaserSwatch> = listOf(
    LaserSwatch("Fairway Lime", 0xFF3BE882),
    LaserSwatch("Tour Gold", 0xFFF5B841),
    LaserSwatch("Laser Cyan", 0xFF2EE6D6),
    LaserSwatch("Signal Red", 0xFFFF5A5F),
    LaserSwatch("Chalk White", 0xFFFFFFFF),
    LaserSwatch("Pulse Magenta", 0xFFF472B6),
)
