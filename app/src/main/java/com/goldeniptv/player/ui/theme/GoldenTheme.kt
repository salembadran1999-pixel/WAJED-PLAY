package com.goldeniptv.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val WajedColors = darkColorScheme(
    primary = Color(0xFFB52CFF),
    onPrimary = Color(0xFF08090D),
    secondary = Color(0xFFFF8A00),
    onSecondary = Color(0xFF08090D),
    tertiary = Color(0xFFE9B7FF),
    background = Color(0xFF050308),
    onBackground = Color(0xFFF8F3FC),
    surface = Color(0xFF100A18),
    onSurface = Color(0xFFF8F3FC),
    surfaceVariant = Color(0xFF21132F),
    onSurfaceVariant = Color(0xFFC5B6D1),
    error = Color(0xFFFF6B6B)
)

@Composable
fun GoldenTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = WajedColors, content = content)
}
