package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import com.example.data.ThemePalette

@Composable
fun Sif4tDiabloTheme(
    palette: ThemePalette = ThemePalette.RAINBOW,
    content: @Composable () -> Unit
) {
    val accent = palette.primaryAccent()
    val colorScheme = darkColorScheme(
        primary = accent,
        onPrimary = PureBlack,
        secondary = NeonGreen,
        onSecondary = PureBlack,
        tertiary = NeonPink,
        onTertiary = TextPrimary,
        background = PureBlack,
        onBackground = TextPrimary,
        surface = SmokeSurface,
        onSurface = TextPrimary,
        surfaceVariant = SmokeElevated,
        onSurfaceVariant = TextSecondary,
        outline = SmokeBorderMuted,
        error = NeonRedActive
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content
    )
}
