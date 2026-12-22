package com.goldeniptv.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.goldeniptv.player.data.model.MediaDetails
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.ui.theme.WajedInk

@Composable
internal fun MediaDetailsScreen(item: MediaItem, load: suspend (MediaItem) -> MediaDetails,
    favorite: Boolean, onFavorite: () -> Unit, onPlay: () -> Unit, onBack: () -> Unit) {
    val details by produceState(item.details, item) { value = load(item) }
    val playFocus = remember { FocusRequester() }
    WajedInitialFocus(playFocus, WajedRemoteMode())
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        BoxWithConstraints(Modifier.fillMaxSize().background(wajedStageBrush()).padding(16.dp)) {
            val wide = maxWidth > maxHeight
            val posterWidth = if (wide) (maxWidth * .28f).coerceIn(120.dp, 235.dp) else 120.dp
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, "رجوع") }
                    Text("تفاصيل الفيلم", color = WajedInk.muted, modifier = Modifier.weight(1f), fontSize = 15.sp)
                    WajedBrandLockup(compact = true, wordmarkWidth = 70.dp)
                }
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(Modifier.width(posterWidth).aspectRatio(.68f).clip(RoundedCornerShape(16.dp)).background(Color(0xFF30203A)),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Movie, null, tint = WajedInk.muted, modifier = Modifier.size(44.dp))
                        val artwork = details.poster.ifBlank { item.posterUrl }
                        if (artwork.isNotBlank()) AsyncImage(artwork, item.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text(item.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = if (wide) 27.sp else 20.sp)
                        MediaFacts(details)
                        Text(item.category, color = WajedInk.muted, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            var focused by remember { mutableStateOf(false) }
                            Button(onClick = onPlay, modifier = Modifier.focusRequester(playFocus).onFocusChanged { focused = it.isFocused },
                                border = BorderStroke(if (focused) 3.dp else 1.dp, if (focused) Color.White else WajedInk.amber),
                                colors = ButtonDefaults.buttonColors(containerColor = WajedInk.amber, contentColor = Color(0xFF201126))) {
                                Icon(Icons.Rounded.PlayArrow, null); Text("تشغيل الآن")
                            }
                            OutlinedButton(onClick = onFavorite) {
                                Icon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "المفضلة")
                            }
                        }
                        if (details.plot.isNotBlank()) Text(details.plot, color = Color.White, fontSize = 14.sp, lineHeight = 20.sp)
                        if (details.cast.isNotBlank()) Text("بطولة: ${details.cast}", color = WajedInk.muted, fontSize = 13.sp)
                        if (details.plot.isBlank() && details.cast.isBlank()) Text("لا توجد تفاصيل إضافية من المصدر.", color = WajedInk.muted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun MediaFacts(details: MediaDetails) {
    val facts = listOf(details.year, details.genre, details.duration, details.rating.takeIf { it.isNotBlank() }?.let { "★ $it" }.orEmpty()).filter { it.isNotBlank() }
    if (facts.isNotEmpty()) Text(facts.joinToString("  ·  "), color = WajedInk.amber, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
}
