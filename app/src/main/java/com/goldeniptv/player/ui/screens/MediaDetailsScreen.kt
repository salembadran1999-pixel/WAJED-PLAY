package com.goldeniptv.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.goldeniptv.player.data.model.MediaDetails
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.ui.theme.WajedInk

internal fun detailPalette(platformKey: String): PlatformVisualStyle =
    if (platformKey.isNotBlank()) platformStyle(platformKey)
    else PlatformVisualStyle("", Color(0xFFFFCD63), Color(0xFF36152F), Color(0xFF100B15), Color(0xFF281609))

@Composable
internal fun DetailBackdrop(
    style: PlatformVisualStyle, artwork: String, showArt: Boolean, content: @Composable BoxScope.() -> Unit
) {
    Box(Modifier.fillMaxSize().background(style.base)) {
        if (showArt && artwork.isNotBlank()) {
            AsyncImage(artwork, null, Modifier.matchParentSize().blur(14.dp).alpha(.35f),
                contentScale = ContentScale.Crop)
        }
        Box(Modifier.matchParentSize().background(
            Brush.horizontalGradient(listOf(style.glow.copy(alpha=.25f), style.base.copy(alpha=.98f)))))
        Box(Modifier.matchParentSize().background(
            Brush.verticalGradient(listOf(Color.Transparent, style.base.copy(alpha=.82f), style.base))))
        content()
    }
}

@Composable
internal fun DetailHeader(style: PlatformVisualStyle, compact: Boolean, onBack: () -> Unit,
    backModifier: Modifier = Modifier) {
    Row(Modifier.fillMaxWidth().height(if (compact) 40.dp else 48.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        var focused by remember { mutableStateOf(false) }
        Surface(onClick = onBack, modifier = backModifier.onFocusChanged { focused = it.isFocused },
            shape = RoundedCornerShape(50), color = if (focused) style.glow else Color.Transparent,
            border = BorderStroke(1.dp, if (focused) style.accent else Color.White.copy(alpha=.16f))) {
            Row(Modifier.padding(horizontal=10.dp, vertical=5.dp), verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.ArrowBack, null, tint=Color.White, modifier=Modifier.size(19.dp))
                Text("رجوع", color=Color.White, fontSize=12.sp)
            }
        }
        if (style.label.isNotBlank()) Text(style.label, color=style.accent, fontSize=if(compact) 12.sp else 14.sp,
            fontWeight=FontWeight.Bold, maxLines=1)
        Spacer(Modifier.weight(1f))
        WajedBrandLockup(compact=true, wordmarkWidth=if(compact) 72.dp else 96.dp)
    }
}

@Composable
internal fun DetailPoster(artwork: String, title: String, style: PlatformVisualStyle, modifier: Modifier,
    isSeries: Boolean = false) {
    val shape = RoundedCornerShape(12.dp)
    Box(modifier.clip(shape).background(style.glow.copy(alpha=.45f))
        .border(1.dp, style.accent.copy(alpha=.38f), shape), contentAlignment=Alignment.Center) {
        Icon(if(isSeries) Icons.Rounded.Tv else Icons.Rounded.Movie,null,tint=WajedInk.muted,modifier=Modifier.size(36.dp))
        if(artwork.isNotBlank()) AsyncImage(artwork,title,Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
    }
}

@Composable
internal fun DetailPlayButton(style: PlatformVisualStyle, label: String, onPlay: () -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true) {
    var focused by remember { mutableStateOf(false) }
    Button(onClick=onPlay, enabled=enabled, modifier=modifier.onFocusChanged { focused=it.isFocused },
        shape=RoundedCornerShape(12.dp),
        border=BorderStroke(if(focused) 2.dp else 1.dp, if(focused) Color.White else Color.Transparent),
        colors=ButtonDefaults.buttonColors(containerColor=style.accent,contentColor=
            if(style.label=="Netflix") Color.Black else style.badgeInk,
            disabledContainerColor=Color.White.copy(alpha=.08f), disabledContentColor=WajedInk.muted),
        contentPadding=PaddingValues(horizontal=12.dp,vertical=4.dp)) {
        Icon(Icons.Rounded.PlayArrow,null,modifier=Modifier.size(19.dp))
        Spacer(Modifier.width(5.dp))
        Text(label,fontWeight=FontWeight.Bold,fontSize=13.sp,maxLines=1)
    }
}

@Composable
internal fun MediaDetailsScreen(item: MediaItem, load: suspend (MediaItem) -> MediaDetails,
    favorite: Boolean, onFavorite: () -> Unit, onPlay: () -> Unit, onBack: () -> Unit,
    platformKey: String = "", platformRating: Double? = null) {
    val details by produceState(item.details, item) { value = load(item).withFallback(item.details) }
    val style = remember(platformKey) { detailPalette(platformKey) }
    val artwork = details.poster.ifBlank { item.posterUrl }
    val playFocus = remember { FocusRequester() }
    WajedInitialFocus(playFocus, WajedRemoteMode())
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth > maxHeight
            val compact = maxHeight < 440.dp
            val inset = if(compact) 12.dp else 20.dp
            val posterHeight = if(wide) (maxHeight - 76.dp).coerceIn(120.dp, 350.dp)
                else (maxHeight * .34f).coerceIn(110.dp, 245.dp)
            DetailBackdrop(style, artwork, wide) {
                Column(Modifier.fillMaxSize().padding(horizontal=inset,vertical=6.dp),
                    verticalArrangement=Arrangement.spacedBy(if(compact) 5.dp else 12.dp)) {
                    DetailHeader(style,compact,onBack)
                    if(wide) Row(Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement=Arrangement.spacedBy(if(compact) 14.dp else 24.dp),
                        verticalAlignment=Alignment.CenterVertically) {
                        DetailPoster(artwork,item.title,style,Modifier.height(posterHeight).width(posterHeight*.68f))
                        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                            verticalArrangement=Arrangement.spacedBy(7.dp)) {
                            Spacer(Modifier.height(4.dp))
                            MovieDetailInfo(item,details.withPlatformRating(platformRating),style,compact,favorite,onFavorite,onPlay,playFocus)
                        }
                    } else Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                        horizontalAlignment=Alignment.CenterHorizontally,
                        verticalArrangement=Arrangement.spacedBy(10.dp)) {
                        DetailPoster(artwork,item.title,style,Modifier.height(posterHeight).width(posterHeight*.68f))
                        Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                            MovieDetailInfo(item,details,style,compact,favorite,onFavorite,onPlay,playFocus)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MovieDetailInfo(item: MediaItem, details: MediaDetails, style: PlatformVisualStyle,
    compact: Boolean, favorite: Boolean, onFavorite: () -> Unit, onPlay: () -> Unit, playFocus: FocusRequester) {
    Text(item.title,color=Color.White,fontWeight=FontWeight.ExtraBold,fontSize=if(compact)24.sp else 31.sp,
        lineHeight=if(compact)29.sp else 36.sp)
    MediaFacts(details, style.accent)
    if(details.plot.isNotBlank()) Text(details.plot,color=Color(0xFFE4DFE6),fontSize=14.sp,lineHeight=21.sp)
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        DetailPlayButton(style,"تشغيل الآن",onPlay,Modifier.focusRequester(playFocus))
        var focused by remember { mutableStateOf(false) }
        OutlinedButton(onClick=onFavorite,modifier=Modifier.onFocusChanged { focused=it.isFocused },
            border=BorderStroke(if(focused) 2.dp else 1.dp,if(focused)style.accent else Color.White.copy(alpha=.35f)),
            colors=ButtonDefaults.outlinedButtonColors(contentColor=if(favorite)style.accent else Color.White)) {
            Icon(if(favorite)Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                if(favorite)"إزالة من المفضلة" else "إضافة إلى المفضلة")
        }
    }
    if(details.cast.isNotBlank()) Text("بطولة: ${details.cast}",color=WajedInk.muted,fontSize=12.sp,lineHeight=17.sp)
    if(details.plot.isBlank() && details.cast.isBlank() && item.category.isNotBlank())
        Text(item.category,color=WajedInk.muted,fontSize=12.sp)
}

private fun localizedGenre(value: String): String = value.split(',', '/', '|').map { part ->
    when(part.trim().lowercase(java.util.Locale.ROOT)) {
        "drama" -> "دراما"; "comedy" -> "كوميديا"; "action" -> "أكشن"; "romance" -> "رومانسي"
        "thriller" -> "إثارة"; "horror" -> "رعب"; "animation" -> "رسوم متحركة"
        "crime" -> "جريمة"; "documentary" -> "وثائقي"; "family" -> "عائلي"
        "adventure" -> "مغامرات"; "fantasy" -> "خيال"; "science fiction" -> "خيال علمي"
        "mystery" -> "غموض"; else -> part.trim()
    }
}.filter { it.isNotBlank() }.joinToString(" · ")

internal fun MediaDetails.withPlatformRating(rating: Double?): MediaDetails =
    if(rating != null && rating.isFinite() && rating > 0.0 && rating <= 10.0)
        copy(rating=String.format(java.util.Locale.US,"%.1f",rating)) else this

@Composable
internal fun MediaFacts(details: MediaDetails, accent: Color = WajedInk.amber) {
    fun real(value: String): String = value.trim().takeIf {
        it.isNotBlank() && it.lowercase(java.util.Locale.ROOT) !in setOf("n/a","null","unknown","-","—") &&
            (it.toDoubleOrNull()?.let { n -> n > 0 } ?: true)
    }.orEmpty()
    val facts = listOf(real(details.year), localizedGenre(real(details.genre)), real(details.duration),
        real(details.rating).takeIf { it.isNotBlank() }?.let { "★ $it" }.orEmpty()).filter { it.isNotBlank() }
    if(facts.isNotEmpty()) Text(facts.joinToString("  ·  "),color=accent,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
}
