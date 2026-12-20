package com.goldeniptv.player.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.ui.presentation.CatalogArtworkPolicy
import com.goldeniptv.player.ui.presentation.CatalogArtworkPolicy.CategoryKind
import com.goldeniptv.player.ui.presentation.CatalogArtworkPolicy.PackageBrand
import com.goldeniptv.player.R
import com.goldeniptv.player.ui.theme.WajedInk

private val logoColors = listOf(
    Color(0xFF293C65), Color(0xFF46316D), Color(0xFF20574E),
    Color(0xFF65412E), Color(0xFF784052), Color(0xFF344A63)
)

/** The fallback is immediately drawn. Coil uses the existing shared image loader/cache.
 * No external logo lookup and no extra network calls when both provider URLs are absent.
 * A failed primary image tries the existing secondary provider artwork once.
 */
@Composable
internal fun ChannelLogo(item: MediaItem, modifier: Modifier = Modifier) {
    val candidates = remember(item.logoUrl, item.posterUrl) {
        CatalogArtworkPolicy.logoCandidates(item.logoUrl, item.posterUrl)
    }
    val letters = remember(item.title) { CatalogArtworkPolicy.logoLetters(item.title) }
    val color = remember(item.title) { logoColors[CatalogArtworkPolicy.logoColorIndex(item.title, logoColors.size)] }
    var attempt by remember(candidates) { mutableIntStateOf(0) }
    var loaded by remember(candidates, attempt) { mutableStateOf(false) }
    val url = candidates.getOrNull(attempt)
    Box(modifier.clip(RoundedCornerShape(7.dp)).background(if (loaded) WajedInk.raised else color),
        contentAlignment = Alignment.Center) {
        if (!loaded) Text(letters, color = Color.White, fontWeight = FontWeight.Bold,
            fontSize = 12.sp, maxLines = 1)
        if (url != null) {
            key(url) {
                val current = attempt
                AsyncImage(
                    model = url, contentDescription = null,
                    modifier = Modifier.fillMaxSize().padding(3.dp),
                    contentScale = ContentScale.Fit,
                    onSuccess = { if (attempt == current) loaded = true },
                    onError = {
                        if (attempt == current) {
                            loaded = false
                            attempt = current + 1
                        }
                    }
                )
            }
        }
    }
}

private fun brandResource(brand: PackageBrand): Int = when (brand) {
    PackageBrand.MBC -> R.drawable.wajed_package_mbc
    PackageBrand.OSN -> R.drawable.wajed_package_osn
    PackageBrand.NETFLIX -> R.drawable.wajed_package_netflix
    PackageBrand.SHAHID -> R.drawable.wajed_package_shahid
    PackageBrand.BEIN_SPORTS -> R.drawable.wajed_package_bein_sports
    PackageBrand.BEIN_ENTERTAINMENT -> R.drawable.wajed_package_bein_entertainment
    PackageBrand.ROTANA -> R.drawable.wajed_package_rotana
    PackageBrand.ART -> R.drawable.wajed_package_art
    PackageBrand.SSC -> R.drawable.wajed_package_ssc
    PackageBrand.ABU_DHABI_SPORTS -> R.drawable.wajed_package_abu_dhabi
    PackageBrand.DUBAI_SPORTS -> R.drawable.wajed_package_dubai_sports
    PackageBrand.PRIME_VIDEO -> R.drawable.wajed_package_prime
}

/** Offline brand artwork, then country flags, then existing category icon. */
@Composable
internal fun CategoryArtwork(label: String, modifier: Modifier = Modifier, tint: Color = WajedInk.muted) {
    val brand = remember(label) { CatalogArtworkPolicy.packageBrand(label)?.let(::brandResource) }
    val flag = remember(label) { flagResource(CatalogArtworkPolicy.countryCode(label)) }
    val kind = remember(label) { CatalogArtworkPolicy.categoryKind(label) }
    Box(modifier, contentAlignment = Alignment.Center) {
        if (brand != null) {
            Image(painterResource(brand), contentDescription = null,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFFE9EBF2)).padding(1.dp),
                contentScale = ContentScale.Fit)
        } else if (flag != null) {
            Image(painterResource(flag), contentDescription = null,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(3.dp)), contentScale = ContentScale.Fit)
        } else {
            val icon = when (kind) {
                CategoryKind.ALL -> Icons.Rounded.Public
                CategoryKind.FAVORITE -> Icons.Rounded.Favorite
                CategoryKind.RECENT -> Icons.Rounded.History
                CategoryKind.SPORT -> Icons.Rounded.SportsSoccer
                CategoryKind.NEWS -> Icons.Rounded.Newspaper
                CategoryKind.QURAN -> Icons.Rounded.MenuBook
                CategoryKind.KIDS -> Icons.Rounded.ChildCare
                CategoryKind.MOVIE -> Icons.Rounded.Movie
                CategoryKind.SERIES -> Icons.Rounded.Tv
                CategoryKind.GENERAL -> Icons.Rounded.LiveTv
            }
            Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp), tint = tint)
        }
    }
}
