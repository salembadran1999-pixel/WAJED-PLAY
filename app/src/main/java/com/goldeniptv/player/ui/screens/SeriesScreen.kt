package com.goldeniptv.player.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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

private val SeriesGold = Color(0xFFD7B15A)

@Composable
fun SeriesScreen(
    series: MediaItem,
    episodes: List<MediaItem>,
    loading: Boolean,
    onBack: () -> Unit,
    onPlay: (MediaItem) -> Unit
) {
    val seasons = remember(episodes) { episodes.map { it.category.ifBlank { "Season 1" } }.distinct().sortedWith(compareBy { it.filter(Char::isDigit).toIntOrNull() ?: Int.MAX_VALUE }) }
    var selectedSeason by remember(series.id) { mutableStateOf("All") }
    val visibleEpisodes = if (selectedSeason == "All") episodes else episodes.filter { it.category.ifBlank { "Season 1" } == selectedSeason }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF08090D))
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = stringResource(R.string.back), tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.series).uppercase(),
                    color = SeriesGold,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )
                Text(
                    series.title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                stringResource(R.string.episodes) + "  ·  " + episodes.size,
                color = Color(0xFF9DA3AE),
                style = MaterialTheme.typography.labelMedium
            )
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF151820))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 82.dp, height = 112.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF242832)),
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
                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = SeriesGold, modifier = Modifier.size(34.dp))
                }
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(series.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(5.dp))
                Text(series.category, color = Color(0xFF9DA3AE), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                Text(
                    if (loading) stringResource(R.string.series_loading) else stringResource(R.string.episodes) + "  ·  " + episodes.size,
                    color = SeriesGold,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(Modifier.height(15.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = selectedSeason == "All",
                onClick = { selectedSeason = "All" },
                label = { Text("All episodes") }
            )
            seasons.forEach { season ->
                FilterChip(
                    selected = selectedSeason == season,
                    onClick = { selectedSeason = season },
                    label = { Text(season) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        when {
            loading -> Text(stringResource(R.string.series_loading), color = MaterialTheme.colorScheme.onSurfaceVariant)
            episodes.isEmpty() -> Text(stringResource(R.string.no_episodes), color = MaterialTheme.colorScheme.onSurfaceVariant)
            visibleEpisodes.isEmpty() -> Text(stringResource(R.string.no_episodes), color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(visibleEpisodes, key = { "${it.sourceKey}:${it.id}" }) { episode ->
                    var episodeFocused by remember(episode.id, episode.sourceKey) { mutableStateOf(false) }
                    val episodeShape = RoundedCornerShape(13.dp)
                    Card(
                        onClick = { onPlay(episode) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { episodeFocused = it.isFocused }
                            .border(
                                width = if (episodeFocused) 2.dp else 0.dp,
                                color = if (episodeFocused) Color(0xFFFFE7A8) else Color.Transparent,
                                shape = episodeShape
                            ),
                        colors = CardDefaults.cardColors(containerColor = if (episodeFocused) Color(0xFF242638) else Color(0xFF171A21)),
                        shape = episodeShape
                    ) {
                        Row(
                            Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(Color(0xFF2B1115)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = SeriesGold)
                            }
                            Column(Modifier.weight(1f).padding(start = 11.dp)) {
                                Text(
                                    episode.title,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    episode.category,
                                    color = Color(0xFF9299A6),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color(0xFF9DA3AE))
                        }
                    }
                }
            }
        }
    }
}
