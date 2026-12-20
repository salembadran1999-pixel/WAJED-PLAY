package com.goldeniptv.player.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Church
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Explore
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
import androidx.compose.ui.text.style.TextOverflow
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
    val brand = remember(item.title, item.category) {
        CatalogArtworkPolicy.channelBrand(item.title, item.category)
    }
    val categoryHasArt = remember(item.category) {
        val label = item.category.trim()
        label.isNotEmpty() && !label.equals("Uncategorized", ignoreCase = true) &&
            label != "غير مصنف" && CatalogArtworkPolicy.categoryKind(label) !in setOf(
                CategoryKind.ALL, CategoryKind.FAVORITE, CategoryKind.RECENT
            )
    }
    val badgeLabel = remember(item.title, brand) { CatalogArtworkPolicy.channelBadgeLabel(item.title, brand) }
    val letters = remember(item.title) { CatalogArtworkPolicy.logoLetters(item.title) }
    val color = remember(item.title) { logoColors[CatalogArtworkPolicy.logoColorIndex(item.title, logoColors.size)] }
    var attempt by remember(candidates) { mutableIntStateOf(0) }
    var loaded by remember(candidates, attempt) { mutableStateOf(false) }
    val url = candidates.getOrNull(attempt)
    Box(modifier.clip(RoundedCornerShape(7.dp)).background(if (loaded) WajedInk.raised else color),
        contentAlignment = Alignment.Center) {
        if (!loaded) {
            when {
                badgeLabel != null && (brand != null || categoryHasArt) ->
                    IndividualChannelBadge(brand, item.category, badgeLabel, Modifier.fillMaxSize())
                brand != null -> PackageLogo(brand, Modifier.fillMaxSize())
                categoryHasArt -> CategoryArtwork(item.category, Modifier.fillMaxSize(), Color.White)
                else -> Text(badgeLabel ?: letters, modifier = Modifier.padding(horizontal = 2.dp),
                    color = Color.White, fontWeight = FontWeight.Bold,
                    fontSize = if ((badgeLabel ?: letters).length <= 4) 12.sp else 9.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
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

/** Reuse bundled package artwork and add the individual channel label offline. */
@Composable
private fun IndividualChannelBadge(
    brand: PackageBrand?, category: String, label: String, modifier: Modifier = Modifier
) {
    Column(modifier.clip(RoundedCornerShape(5.dp)).background(Color(0xFF202A40)),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (brand != null) PackageLogo(brand, Modifier.fillMaxSize())
            else CategoryArtwork(category, Modifier.fillMaxSize(), Color.White)
        }
        Text(label, modifier = Modifier.fillMaxWidth().background(Color(0xFF111827))
            .padding(horizontal = 1.dp),
            color = Color.White, fontWeight = FontWeight.Bold,
            fontSize = if (label.length <= 5) 9.sp else 7.sp,
            lineHeight = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

private fun brandResource(brand: PackageBrand): Int? = when (brand) {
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
    PackageBrand.WWE -> R.drawable.wajed_package_wwe
    PackageBrand.THMANYAH -> R.drawable.wajed_package_thmanyah
    PackageBrand.STARZPLAY -> R.drawable.wajed_package_starzplay
    PackageBrand.ROYA -> R.drawable.wajed_package_roya
    PackageBrand.SPOTIFY -> R.drawable.wajed_package_spotify
    PackageBrand.ANGHAMI -> R.drawable.wajed_package_anghami
    PackageBrand.ALMAJD -> R.drawable.wajed_package_majd
    PackageBrand.ALJAZEERA -> R.drawable.wajed_package_aljazeera
    PackageBrand.ALARABIYA -> R.drawable.wajed_package_alarabiya
    PackageBrand.ALHADATH -> R.drawable.wajed_package_alhadath
    PackageBrand.SHAARAWY -> R.drawable.wajed_package_shaarawy
    PackageBrand.BABYTV -> R.drawable.wajed_package_babytv
    PackageBrand.ALRABIAA -> R.drawable.wajed_package_alrabiaa
    PackageBrand.SHASH -> R.drawable.wajed_package_shasha
    PackageBrand.ALFAJER -> R.drawable.wajed_package_alfajer
    PackageBrand.ALWAN -> R.drawable.wajed_package_alwan
    PackageBrand.ALKASS -> R.drawable.wajed_package_alkass
    PackageBrand.AMOS -> R.drawable.wajed_package_amos
    else -> null
}

private fun brandText(brand: PackageBrand): String = when (brand) {
    PackageBrand.SOLO_SPORT -> "SOLO"
    PackageBrand.SKY_NEWS -> "SKY"
    PackageBrand.ALQAHERA -> "القاهرة"
    PackageBrand.ALMASHHAD -> "المشهد"
    PackageBrand.RT_ARABIC -> "RT"
    PackageBrand.FRANCE24 -> "FR 24"
    PackageBrand.ASHARQ -> "الشرق"
    PackageBrand.ALGHAD -> "الغد"
    PackageBrand.ALEKHBARIYA -> "الإخبارية"
    PackageBrand.EXTRA_NEWS -> "EXTRA"
    PackageBrand.ALFAJER -> "الفجر"
    PackageBrand.ALRABIAA -> "الرابعة"
    PackageBrand.POWER_CINEMA -> "POWER"
    PackageBrand.BABYTV -> "BABY TV"
    PackageBrand.ALWAN -> "ألوان"
    PackageBrand.ALKASS -> "الكأس"
    PackageBrand.FORJA -> "FORJA"
    else -> brand.name.replace('_', ' ')
}

/** A true offline image where available; otherwise a custom text badge, not a fake official logo. */
@Composable
private fun PackageLogo(brand: PackageBrand, modifier: Modifier = Modifier) {
    val resource = remember(brand) { brandResource(brand) }
    val label = remember(brand) { brandText(brand) }
    val badgeColor = remember(brand) {
        when (brand) {
            PackageBrand.TOD -> Color(0xFF161820)
            PackageBrand.SOLO_SPORT -> Color(0xFF164F3B)
            PackageBrand.ALKASS -> Color(0xFF76253E)
            PackageBrand.STC -> Color(0xFF5235A5)
            PackageBrand.BBC, PackageBrand.CNN, PackageBrand.EXTRA_NEWS -> Color(0xFFA9273C)
            else -> logoColors[CatalogArtworkPolicy.logoColorIndex(brand.name, logoColors.size)]
        }
    }
    Box(modifier.clip(RoundedCornerShape(5.dp))
        .background(if (resource != null) Color(0xFFE9EBF2) else badgeColor),
        contentAlignment = Alignment.Center) {
        if (resource != null) {
            Image(painterResource(resource), contentDescription = null,
                modifier = Modifier.fillMaxSize().padding(1.dp), contentScale = ContentScale.Fit)
        } else {
            Text(label, modifier = Modifier.padding(horizontal = 1.dp),
                color = if (brand == PackageBrand.TOD) Color(0xFFFFD94C) else Color.White,
                fontSize = if (label.length <= 4) 10.sp else 7.sp,
                fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/** Offline brand artwork, then country flags, then existing category icon. */
@Composable
internal fun CategoryArtwork(label: String, modifier: Modifier = Modifier, tint: Color = WajedInk.muted,
    providerLogo: String? = null) {
    val brand = remember(label) { CatalogArtworkPolicy.packageBrand(label) }
    val flag = remember(label) { flagResource(CatalogArtworkPolicy.countryCode(label)) }
    val kind = remember(label) { CatalogArtworkPolicy.categoryKind(label) }
    var loaded by remember(providerLogo) { mutableStateOf(false) }
    Box(modifier, contentAlignment = Alignment.Center) {
        if (!loaded && brand != null) {
            PackageLogo(brand, Modifier.fillMaxSize())
        } else if (!loaded && flag != null) {
            Image(painterResource(flag), contentDescription = null,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(3.dp)), contentScale = ContentScale.Fit)
        } else if (!loaded) {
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
                CategoryKind.MUSIC -> Icons.Rounded.MusicNote
                CategoryKind.DOCUMENTARY -> Icons.Rounded.Explore
                CategoryKind.EDUCATION -> Icons.Rounded.School
                CategoryKind.ISLAMIC -> Icons.Rounded.Mosque
                CategoryKind.CHRISTIAN -> Icons.Rounded.Church
                CategoryKind.GENERAL -> Icons.Rounded.LiveTv
            }
            val tileColor = when (kind) {
                CategoryKind.NEWS -> Color(0xFF992B3B)
                CategoryKind.QURAN, CategoryKind.ISLAMIC -> Color(0xFF175B43)
                CategoryKind.CHRISTIAN -> Color(0xFF45567E)
                CategoryKind.SPORT -> Color(0xFF175B53)
                CategoryKind.KIDS -> Color(0xFF9D5A1E)
                CategoryKind.MOVIE, CategoryKind.SERIES -> Color(0xFF613D86)
                CategoryKind.MUSIC -> Color(0xFF894479)
                CategoryKind.DOCUMENTARY -> Color(0xFF246C83)
                CategoryKind.EDUCATION -> Color(0xFF30599D)
                else -> null
            }
            if (tileColor != null) {
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(5.dp)).background(tileColor),
                    contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp), tint = Color.White)
                }
            } else if (kind == CategoryKind.GENERAL) {
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(5.dp))
                    .background(logoColors[CatalogArtworkPolicy.logoColorIndex(label, logoColors.size)]),
                    contentAlignment = Alignment.Center) {
                    Text(CatalogArtworkPolicy.logoLetters(label), color = Color.White,
                        fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1)
                }
            } else {
                Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp), tint = tint)
            }
        }
        if (providerLogo != null) {
            key(providerLogo) {
                AsyncImage(model = providerLogo, contentDescription = null,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(5.dp)).padding(1.dp),
                    contentScale = ContentScale.Fit,
                    onSuccess = { loaded = true }, onError = { loaded = false })
            }
        }
    }
}
