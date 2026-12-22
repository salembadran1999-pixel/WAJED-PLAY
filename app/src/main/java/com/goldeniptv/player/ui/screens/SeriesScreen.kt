package com.goldeniptv.player.ui.screens

import com.goldeniptv.player.ui.theme.WajedInk

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.goldeniptv.player.R
import com.goldeniptv.player.data.model.MediaItem

private val SeriesGold = WajedInk.violet

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SeriesScreen(
    series: MediaItem,
    episodes: List<MediaItem>,
    loading: Boolean,
    failure: String?,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onPlay: (MediaItem) -> Unit,
    loadDetails: suspend (MediaItem) -> com.goldeniptv.player.data.model.MediaDetails = { it.details }
) {
    val detail by produceState(series.details, series) { if (series.details.plot.isBlank()) value = loadDetails(series) }
    val seasons = remember(episodes) { episodes.map { it.category.ifBlank { "Season 1" } }.distinct().sortedWith(compareBy { it.filter(Char::isDigit).toIntOrNull() ?: Int.MAX_VALUE }) }
    var selectedSeason by rememberSaveable(series.sourceKey, series.id) { mutableStateOf("All") }
    LaunchedEffect(seasons, loading) {
        if (!loading && selectedSeason != "All" && selectedSeason !in seasons) selectedSeason = "All"
    }
    val visibleEpisodes = remember(episodes, selectedSeason) {
        if (selectedSeason == "All") episodes else episodes.filter { it.category.ifBlank { "Season 1" } == selectedSeason }
    }

    val episodeFocus = remember(series.sourceKey, series.id) { FocusRequester() }
    val backFocus = remember { FocusRequester() }
    val retryFocus = remember { FocusRequester() }
    val remote = WajedRemoteMode()
    val episodeReady = !loading && failure == null && visibleEpisodes.isNotEmpty()
    WajedInitialFocus(episodeFocus, remote && episodeReady)
    WajedInitialFocus(retryFocus, remote && !loading && failure != null)
    WajedInitialFocus(backFocus, remote && (loading || (failure == null && !episodeReady)))
    BoxWithConstraints(Modifier.fillMaxSize().background(wajedStageBrush())) {
    val compact = maxHeight < 440.dp
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = if (compact) 8.dp else 18.dp, vertical = if (compact) 3.dp else 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.focusRequester(backFocus)) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = stringResource(R.string.back), tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.series).uppercase(),
                    color = SeriesGold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )
                Text(
                    series.title,
                    color = WajedInk.text,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (LocalContentCounts.current) Text(
                stringResource(R.string.episodes) + "  ·  " + episodes.size,
                color = WajedInk.muted,
                style = MaterialTheme.typography.labelMedium
            )
        }

        Spacer(Modifier.height(if (compact) 3.dp else 12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(wajedDepthFace(selected = true)).border(1.dp, wajedDepthRim(selected = true), RoundedCornerShape(14.dp))
                .wajedBevel(14.dp)
                .padding(if (compact) 6.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = if (compact) 49.dp else 82.dp, height = if (compact) 68.dp else 112.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(WajedInk.raised),
                contentAlignment = Alignment.Center
            ) {
                if (series.posterUrl.isNotBlank()) {
                    AsyncImage(
                        model = series.posterUrl,
                        contentDescription = series.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    WajedRaisedIcon(Icons.Rounded.Movie, 32.dp, false)
                }
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(series.category, color = WajedInk.text, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                MediaFacts(detail)
                if (detail.plot.isNotBlank()) Text(detail.plot, color = WajedInk.muted, fontSize = 12.sp,
                    maxLines = if (compact) 2 else 4, overflow = TextOverflow.Ellipsis)
                if (!compact && detail.cast.isNotBlank()) Text("بطولة: " + detail.cast, color = WajedInk.muted, fontSize = 11.sp, maxLines = 2)
                Spacer(Modifier.height(4.dp))
                if (LocalContentCounts.current) Text(
                    if (loading) stringResource(R.string.series_loading) else stringResource(R.string.episodes) + "  ·  " + episodes.size,
                    color = SeriesGold,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(Modifier.height(if (compact) 4.dp else 15.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).focusRestorer().focusGroup(),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = selectedSeason == "All",
                onClick = { selectedSeason = "All" },
                label = { Text("جميع الحلقات") }
            )
            seasons.forEach { season ->
                FilterChip(
                    selected = selectedSeason == season,
                    onClick = { selectedSeason = season },
                    label = { Text(season) }
                )
            }
        }
        Spacer(Modifier.height(if (compact) 4.dp else 8.dp))

        when {
            loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                androidx.compose.material3.CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                Text(stringResource(R.string.series_loading), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            failure != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(failure, color = WajedInk.muted, maxLines = 3, overflow = TextOverflow.Ellipsis)
                androidx.compose.material3.Button(onClick = onRetry, modifier = Modifier.focusRequester(retryFocus)) {
                    Text("إعادة المحاولة")
                }
            }
            episodes.isEmpty() -> Text(stringResource(R.string.no_episodes), color = MaterialTheme.colorScheme.onSurfaceVariant)
            visibleEpisodes.isEmpty() -> Text(stringResource(R.string.no_episodes), color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> LazyColumn(Modifier.fillMaxWidth().weight(1f).focusRequester(episodeFocus).focusRestorer().focusGroup(),
                verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 8.dp)) {
                items(visibleEpisodes, key = { "${it.sourceKey}:${it.id}" }) { episode ->
                    var episodeFocused by remember(episode.id, episode.sourceKey) { mutableStateOf(false) }
                    val episodeShape = RoundedCornerShape(13.dp)
                    Card(
                        onClick = { onPlay(episode) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { episodeFocused = it.isFocused },
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                        border = BorderStroke(if (episodeFocused) 2.dp else 1.dp, wajedDepthRim(episodeFocused)),
                        shape = episodeShape
                    ) {
                        Row(
                            Modifier.fillMaxWidth().background(wajedDepthFace(episodeFocused)).wajedBevel(13.dp, episodeFocused)
                                .padding(horizontal = 10.dp, vertical = if (compact) 5.dp else 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(WajedInk.raised),
                                contentAlignment = Alignment.Center
                            ) {
                                WajedRaisedIcon(Icons.Rounded.PlayArrow, 31.dp, episodeFocused)
                            }
                            Column(Modifier.weight(1f).padding(start = 11.dp)) {
                                Text(
                                    episode.title,
                                    color = WajedInk.text,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                    lineHeight = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    episode.category,
                                    color = WajedInk.muted,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                            }
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = WajedInk.muted)
                        }
                    }
                }
            }
        }
    }
}
}
