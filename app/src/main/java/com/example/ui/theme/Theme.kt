package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val TacticalDarkColorScheme =
  darkColorScheme(
    primary = TacticalAmber,
    onPrimary = TacticalObsidian,
    secondary = TacticalGreen,
    onSecondary = TacticalObsidian,
    tertiary = ArmorCyan,
    background = TacticalObsidian,
    onBackground = TextPrimary,
    surface = TacticalSlate,
    onSurface = TextPrimary,
    surfaceVariant = TacticalPanel,
    onSurfaceVariant = TextSecondary,
    error = TacticalCrimson,
    onError = TextPrimary,
    outline = TacticalBorder,
  )

@Composable
fun AyeshaStressReliefTheme(content: @Composable () -> Unit) {
  MaterialTheme(colorScheme = TacticalDarkColorScheme, typography = Typography, content = content)
}
