package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.data.ThemePalette

val PureBlack = Color(0xFF000000)
val SmokeSurface = Color(0xFF0A0B10)
val SmokeElevated = Color(0xFF11131C)
val SmokeBorderMuted = Color(0xFF232738)

val NeonGreen = Color(0xFF00FF87)
val NeonCyan = Color(0xFF00F0FF)
val NeonBlue = Color(0xFF00D4FF)
val NeonPink = Color(0xFFFF2E93)
val NeonPurple = Color(0xFF9D4EDD)
val NeonRedActive = Color(0xFFFF4D6D)
val NeonRedDim = Color(0xFF7A2438)
val NeonGold = Color(0xFFFFD166)

val DotRed = Color(0xFFFF5F56)
val DotYellow = Color(0xFFFFBD2E)
val DotGreen = Color(0xFF27C93F)

val TextPrimary = Color(0xFFF8FAFF)
val TextSecondary = Color(0xFF9AA3B8)

fun ThemePalette.headerGradientColors(): List<Color> = when (this) {
    ThemePalette.RAINBOW -> listOf(NeonGreen, NeonBlue, NeonPink, NeonPurple, NeonGreen)
    ThemePalette.CYAN -> listOf(NeonCyan, NeonBlue, Color(0xFF4CC9F0), NeonGreen, NeonCyan)
    ThemePalette.GREEN -> listOf(NeonGreen, Color(0xFF38B000), NeonCyan, Color(0xFF70E000), NeonGreen)
    ThemePalette.CRIMSON -> listOf(NeonRedActive, NeonPink, Color(0xFFFF758F), NeonPurple, NeonRedActive)
    ThemePalette.PURPLE -> listOf(NeonPurple, NeonPink, NeonBlue, Color(0xFFC77DFF), NeonPurple)
}

fun ThemePalette.primaryAccent(): Color = when (this) {
    ThemePalette.RAINBOW -> NeonCyan
    ThemePalette.CYAN -> NeonCyan
    ThemePalette.GREEN -> NeonGreen
    ThemePalette.CRIMSON -> NeonRedActive
    ThemePalette.PURPLE -> NeonPurple
}
