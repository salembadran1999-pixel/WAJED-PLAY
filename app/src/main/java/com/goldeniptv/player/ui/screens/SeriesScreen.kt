package com.goldeniptv.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import com.goldeniptv.player.notifications.PanelMessages
import com.goldeniptv.player.notifications.FollowStatus
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldeniptv.player.R
import com.goldeniptv.player.data.model.MediaDetails
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.ui.theme.WajedInk

private const val ALL_SEASONS = "All"
private val seasonPattern = Regex("""(?i)(?:season|الموسم|موسم|S)\s*0*(\d+)""")
private val episodePattern = Regex("""(?i)S(\d+)\s*E(\d+)""")
private val episodeLabelPattern = Regex("""(?i)(?:episode|الحلقة|حلقة|EP)\s*0*(\d+)""")

private fun seasonKey(item: MediaItem) = item.category.ifBlank { "Season 1" }
private fun seasonNumber(category: String): Int? =
    seasonPattern.find(category)?.groupValues?.getOrNull(1)?.toIntOrNull()
        ?: category.trim().toIntOrNull()
private fun arabicSeason(category: String, number: Int? = null): String {
    return when (val n = number ?: seasonNumber(category)) {
        null -> category.ifBlank { "الموسم الأول" }
        0 -> "حلقات خاصة"
        1 -> "الموسم الأول"
        2 -> "الموسم الثاني"
        3 -> "الموسم الثالث"
        4 -> "الموسم الرابع"
        5 -> "الموسم الخامس"
        else -> "الموسم $n"
    }
}

private fun episodeNumber(episode: MediaItem): Int? = episode.episodeNumber?.takeIf { it > 0 }
    ?: episodePattern.find(episode.title)?.groupValues?.getOrNull(2)?.toIntOrNull()?.takeIf { it > 0 }
    ?: episodeLabelPattern.find(episode.title)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 }

@Composable
fun SeriesScreen(
    series: MediaItem,
    episodes: List<MediaItem>,
    loading: Boolean,
    failure: String?,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onPlay: (MediaItem) -> Unit,
    loadDetails: suspend (MediaItem) -> MediaDetails = { it.details },
    platformKey: String = "",
    platformRating: Double? = null,
    watchedEpisodeIds: Set<String> = emptySet()
) {
    val context=LocalContext.current
    val followScope=rememberCoroutineScope()
    var follow by remember(series.sourceKey,series.id) { mutableStateOf<FollowStatus?>(null) }
    var followBusy by remember(series.sourceKey,series.id) { mutableStateOf(false) }
    var followError by remember(series.sourceKey,series.id) { mutableStateOf(false) }
    LaunchedEffect(series.sourceKey,series.id) {
        try { follow=PanelMessages.seriesFollow(context,series,"status") }
        catch(e:CancellationException){throw e}
        catch(_:Exception){follow=null}
    }
    val details by produceState(series.details, series) {
        if(series.details.plot.isBlank()) value=loadDetails(series).withFallback(series.details)
    }
    val artwork = details.poster.ifBlank { series.posterUrl }
    val style = remember(platformKey) { detailPalette(platformKey) }
    val seasons = remember(episodes) {
        episodes.map(::seasonKey).distinct().sortedWith(compareBy { seasonNumber(it) ?: Int.MAX_VALUE })
    }
    var selectedSeason by rememberSaveable(series.sourceKey,series.id) { mutableStateOf(ALL_SEASONS) }
    LaunchedEffect(seasons, loading) {
        if(!loading && selectedSeason != ALL_SEASONS && selectedSeason !in seasons) selectedSeason=ALL_SEASONS
    }
    val visibleEpisodes=remember(episodes,selectedSeason) {
        if(selectedSeason==ALL_SEASONS) episodes else episodes.filter { seasonKey(it)==selectedSeason }
    }
    val firstEpisode=visibleEpisodes.firstOrNull()
    val nextUnwatched = visibleEpisodes.firstOrNull { it.id !in watchedEpisodeIds } ?: firstEpisode
    val episodeFocus=remember(series.sourceKey,series.id) { FocusRequester() }
    val backFocus=remember { FocusRequester() }
    val retryFocus=remember { FocusRequester() }
    val remote=WajedRemoteMode()
    val episodeReady=!loading && failure==null && firstEpisode!=null
    WajedInitialFocus(episodeFocus,remote && episodeReady)
    WajedInitialFocus(retryFocus,remote && !loading && failure!=null)
    WajedInitialFocus(backFocus,remote && (loading || (failure==null && !episodeReady)))

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide=maxWidth>maxHeight
            val compact=maxHeight<440.dp
            val inset=if(compact)12.dp else 20.dp
            val heroHeight=if(wide)(maxHeight*.46f).coerceIn(112.dp,270.dp)
                else (maxHeight*.37f).coerceIn(142.dp,255.dp)
            val gap=if(compact)7.dp else 10.dp
            val cardWidth=((maxWidth-inset*2-gap*5)/6).coerceIn(89.dp,180.dp)
            DetailBackdrop(style,artwork,wide) {
                Column(Modifier.fillMaxSize().padding(horizontal=inset,vertical=5.dp),
                    verticalArrangement=Arrangement.spacedBy(if(compact)4.dp else 9.dp)) {
                    DetailHeader(style,compact,onBack,Modifier.focusRequester(backFocus))
                    Row(Modifier.fillMaxWidth().height(heroHeight),
                        horizontalArrangement=Arrangement.spacedBy(if(compact)12.dp else 20.dp),
                        verticalAlignment=Alignment.CenterVertically) {
                        DetailPoster(artwork,series.title,style,Modifier.fillMaxHeight().width(heroHeight*.67f),true)
                        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                            verticalArrangement=Arrangement.spacedBy(if(compact)3.dp else 7.dp)) {
                            Text(series.title,color=Color.White,fontWeight=FontWeight.ExtraBold,
                                fontSize=if(compact)22.sp else 30.sp,lineHeight=if(compact)27.sp else 35.sp,
                                maxLines=2,overflow=TextOverflow.Ellipsis)
                            MediaFacts(details.withPlatformRating(platformRating),style.accent)
                            if(details.plot.isNotBlank()) Text(details.plot,color=Color(0xFFE4DFE6),
                                fontSize=if(compact)11.sp else 14.sp,lineHeight=if(compact)15.sp else 20.sp,
                                maxLines=if(compact)2 else 4,overflow=TextOverflow.Ellipsis)
                            Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
                                // Keep the play control and subscription actions independent.
                                Box(Modifier.weight(1f,fill=false)) {
                                    DetailPlayButton(style,if (watchedEpisodeIds.isNotEmpty()) "متابعة المشاهدة" else "تشغيل الآن",onPlay={ nextUnwatched?.let(onPlay) },enabled=episodeReady)
                                }
                                if(follow?.available==true) OutlinedButton(enabled=!followBusy,onClick={
                                    val action=if(follow?.following==true) "unfollow" else "follow"
                                    followBusy=true;followError=false
                                    followScope.launch {
                                        try { follow=PanelMessages.seriesFollow(context,series,action) }
                                        catch(e:CancellationException){throw e}
                                        catch(_:Exception){followError=true}
                                        finally { followBusy=false }
                                    }
                                }) { Text(if(followBusy) "..." else if(follow?.following==true) "إلغاء المتابعة" else "متابعة +",fontSize=if(compact)11.sp else 13.sp) }
                            }
                            if(followError) Text("تعذر تحديث المتابعة. حاول مجدداً.",color=Color.White,fontSize=11.sp)
                            if(!compact && details.cast.isNotBlank()) Text("بطولة: "+details.cast,color=WajedInk.muted,
                                fontSize=11.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(
                        Brush.horizontalGradient(listOf(Color.Transparent,style.accent.copy(alpha=.44f),Color.Transparent))))
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).focusGroup(),
                        horizontalArrangement=Arrangement.spacedBy(if(compact) 5.dp else 12.dp),
                        verticalAlignment=Alignment.CenterVertically) {
                        SeasonTab("جميع الحلقات",selectedSeason==ALL_SEASONS,style) { selectedSeason=ALL_SEASONS }
                        seasons.forEach { season ->
                            SeasonTab(arabicSeason(season),selectedSeason==season,style) { selectedSeason=season }
                        }
                        if(LocalContentCounts.current && !loading)
                            Text("${visibleEpisodes.size} حلقة",color=WajedInk.muted,fontSize=11.sp)
                    }

                    when {
                        loading -> Row(Modifier.fillMaxWidth().weight(1f),verticalAlignment=Alignment.CenterVertically,
                            horizontalArrangement=Arrangement.spacedBy(9.dp)){
                            CircularProgressIndicator(Modifier.size(24.dp),strokeWidth=2.dp,color=style.accent)
                            Text(stringResource(R.string.series_loading),color=WajedInk.muted)
                        }
                        failure!=null -> Column(Modifier.fillMaxWidth().weight(1f),
                            verticalArrangement=Arrangement.spacedBy(6.dp)) {
                            Text(failure,color=WajedInk.muted,maxLines=2,overflow=TextOverflow.Ellipsis)
                            Button(onClick=onRetry,modifier=Modifier.focusRequester(retryFocus),
                                colors=ButtonDefaults.buttonColors(containerColor=style.accent,contentColor=style.badgeInk)) {
                                Text("إعادة المحاولة")
                            }
                        }
                        visibleEpisodes.isEmpty() -> Box(Modifier.fillMaxWidth().weight(1f),contentAlignment=Alignment.Center) {
                            Text(stringResource(R.string.no_episodes),color=WajedInk.muted)
                        }
                        wide -> key(selectedSeason) {
                            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                                val cardHeight=maxHeight.coerceAtMost(145.dp)
                                LazyRow(Modifier.fillMaxSize().focusGroup(),horizontalArrangement=Arrangement.spacedBy(gap),
                                    contentPadding=PaddingValues(vertical=2.dp)) {
                                    items(visibleEpisodes,key={"${it.sourceKey}:${it.id}"}) { episode ->
                                        val focus=if(episode==firstEpisode)Modifier.focusRequester(episodeFocus)else Modifier
                                        EpisodeCard(episode,style,episode.id in watchedEpisodeIds,focus.width(cardWidth).height((cardHeight-4.dp).coerceAtLeast(52.dp))) { onPlay(episode) }
                                    }
                                }
                            }
                        }
                        else -> key(selectedSeason) {
                            LazyVerticalGrid(columns=GridCells.Fixed(2),modifier=Modifier.fillMaxWidth().weight(1f).focusGroup(),
                                horizontalArrangement=Arrangement.spacedBy(gap),verticalArrangement=Arrangement.spacedBy(gap),
                                contentPadding=PaddingValues(bottom=6.dp)) {
                                items(visibleEpisodes,key={"${it.sourceKey}:${it.id}"}) { episode ->
                                    val focus=if(episode==firstEpisode)Modifier.focusRequester(episodeFocus)else Modifier
                                    EpisodeCard(episode,style,episode.id in watchedEpisodeIds,focus.fillMaxWidth().height(88.dp)) { onPlay(episode) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeasonTab(label: String, selected:Boolean,style:PlatformVisualStyle,onClick:()->Unit) {
    var focused by remember { mutableStateOf(false) }
    Surface(onClick=onClick,modifier=Modifier.onFocusChanged { focused=it.isFocused },shape=RoundedCornerShape(8.dp),
        color=if(focused)style.glow else Color.Transparent,
        border=BorderStroke(1.dp,if(focused)style.accent else Color.Transparent)) {
        Column(Modifier.padding(horizontal=8.dp,vertical=4.dp),horizontalAlignment=Alignment.CenterHorizontally,
            verticalArrangement=Arrangement.spacedBy(3.dp)) {
            Text(label,color=if(selected||focused)Color.White else WajedInk.muted,fontSize=13.sp,
                fontWeight=if(selected)FontWeight.Bold else FontWeight.Medium,maxLines=1)
            Box(Modifier.width(42.dp).height(2.dp).background(if(selected)style.accent else Color.Transparent))
        }
    }
}

@Composable
private fun EpisodeCard(episode:MediaItem,style:PlatformVisualStyle,watched:Boolean,modifier:Modifier,onClick:()->Unit) {
    var focused by remember(episode.sourceKey,episode.id) { mutableStateOf(false) }
    val n=remember(episode) { episodeNumber(episode) }
    val title=n?.let { "الحلقة $it" } ?: episode.title
    Card(onClick=onClick,modifier=modifier.onFocusChanged { focused=it.isFocused },shape=RoundedCornerShape(10.dp),
        colors=CardDefaults.cardColors(containerColor=Color.Transparent),
        border=BorderStroke(if(focused)2.dp else 1.dp,if(focused)style.accent else Color.White.copy(alpha=.13f)),
        elevation=CardDefaults.cardElevation(defaultElevation=0.dp)) {
        Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
            style.glow.copy(alpha=if(focused).72f else .30f),style.base.copy(alpha=.92f))))
            .padding(5.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) {
                Icon(Icons.Rounded.PlayArrow,"تشغيل",tint=if(focused)style.accent else Color.White,
                    modifier=Modifier.size(27.dp))
            }
            Text(title,color=Color.White,fontSize=13.sp,fontWeight=FontWeight.Bold,
                maxLines=1,overflow=TextOverflow.Ellipsis)
            if(watched) Text("✓ تمت المشاهدة", color=style.accent,fontSize=10.sp,maxLines=1)
            else if(n!=null) Text(arabicSeason(seasonKey(episode),episode.seasonNumber),
                color=WajedInk.muted,fontSize=10.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
        }
    }
}

