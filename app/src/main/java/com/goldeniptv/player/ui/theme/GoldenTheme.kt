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
    val canvas = Color(0xFF14071F)
    val panel = Color(0xFF21102F)
    val raised = Color(0xFF30183F)
    val line = Color(0xFF65427B)
    val text = Color(0xFFF3F4FC)
    val muted = Color(0xFFCFB8DA)
    val violet = Color(0xFFE4A9FF)
    val actionViolet = Color(0xFF7808C8)
    val actionMagenta = Color(0xFFB000AD)
    val magenta = Color(0xFFF000CF)
    val amber = Color(0xFFFFC54D)
    val focus = Color(0xFFFFD76B)
    val selected = Color(0xFF482453)
    val focusPanel = Color(0xFF583268)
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
