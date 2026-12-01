package com.goldeniptv.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val GoldenColors = darkColorScheme(
    primary = Color(0xFFD7B15A),
    onPrimary = Color(0xFF17130A),
    secondary = Color(0xFF9D7938),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFF08090D),
    onBackground = Color(0xFFF4F0E8),
    surface = Color(0xFF12151B),
    onSurface = Color(0xFFF4F0E8),
    surfaceVariant = Color(0xFF20232B),
    onSurfaceVariant = Color(0xFFB9B4A8),
    error = Color(0xFFFF6B6B)
)

@Composable
fun GoldenTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = GoldenColors, content = content)
}
