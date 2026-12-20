package com.goldeniptv.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal object WajedInk {
    val canvas = Color(0xFF10041C)
    val panel = Color(0xFF241035)
    val raised = Color(0xFF37164B)
    val line = Color(0xFF8954A2)
    val text = Color(0xFFF3F4FC)
    val muted = Color(0xFFE3C9F0)
    val violet = Color(0xFFF1A9FF)
    val actionViolet = Color(0xFF8D0FE5)
    val actionMagenta = Color(0xFFD400C0)
    val magenta = Color(0xFFFF22D9)
    val amber = Color(0xFFFFCF52)
    val focus = Color(0xFFFFD76B)
    val selected = Color(0xFF592268)
    val focusPanel = Color(0xFF71337E)
    val onAccent = Color(0xFF1B0925)
}

private val palette = darkColorScheme(
    primary = WajedInk.violet, onPrimary = WajedInk.onAccent,
    primaryContainer = WajedInk.selected, onPrimaryContainer = WajedInk.text,
    secondary = WajedInk.amber, onSecondary = WajedInk.onAccent,
    secondaryContainer = WajedInk.raised, onSecondaryContainer = WajedInk.text,
    tertiary = Color(0xFF95DBCD), onTertiary = WajedInk.canvas,
    background = WajedInk.canvas, onBackground = WajedInk.text,
    surface = WajedInk.panel, onSurface = WajedInk.text,
    surfaceVariant = WajedInk.raised, onSurfaceVariant = WajedInk.muted,
    surfaceContainer = WajedInk.panel, surfaceContainerHigh = WajedInk.raised,
    surfaceContainerHighest = WajedInk.selected, surfaceContainerLow = WajedInk.panel,
    surfaceContainerLowest = WajedInk.canvas,
    outline = Color(0xFF838CA7), outlineVariant = WajedInk.line,
    error = Color(0xFFFFA3AD), onError = Color(0xFF400B17)
)

private val type = Typography(
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 32.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 25.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp)
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp), large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun GoldenTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = palette, typography = type, shapes = shapes, content = content)
}
