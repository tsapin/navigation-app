package com.example.speedo.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SpeedoColors = darkColorScheme(
    background = Color.Black,
    surface = Color(0xFF111111),
    onBackground = Color.White,
    onSurface = Color.White,
    onSurfaceVariant = Color(0xFFB0B0B0),
    primary = Color(0xFF4FC3F7),
    onPrimary = Color.Black,
    secondaryContainer = Color(0xFF1E3A44),
    onSecondaryContainer = Color.White,
)

/** Dark-only theme: black background for low glare while driving. */
@Composable
internal fun SpeedoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = SpeedoColors, content = content)
}
