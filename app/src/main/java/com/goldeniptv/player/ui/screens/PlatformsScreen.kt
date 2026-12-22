package com.goldeniptv.player.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.goldeniptv.player.R
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.data.model.PlatformCatalogue
import com.goldeniptv.player.data.model.WajedPlatform
import com.goldeniptv.player.ui.theme.WajedInk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Graphic extracted from the user's supplied WAJED design, stored offline. */
@Composable
internal fun WajedPlatformsGlyph(modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.wajed_platforms_mosaic), "المنصات",
        modifier.clip(RoundedCornerShape(12.dp)),contentScale=ContentScale.Fit)
}

private fun platformArtwork(key:String): Int? = when(key){
    "shahid" -> R.drawable.wajed_platform_shahid
    "osn" -> R.drawable.wajed_platform_osn
    "netflix" -> R.drawable.wajed_platform_netflix
    "watchit" -> R.drawable.wajed_platform_watchit
    "starz" -> R.drawable.wajed_platform_starz
    "apple" -> R.drawable.wajed_platform_apple
    "disney" -> R.drawable.wajed_platform_disney
    "prime" -> R.drawable.wajed_platform_prime
    else -> null
}

@Composable
internal fun PlatformsScreen(library: List<MediaItem>, tmdb: TmdbCatalogueState, onOpen: (MediaItem) -> Unit, onBack: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf("all") }
    var query by rememberSaveable { mutableStateOf("") }
    var credits by remember { mutableStateOf(false) }
    var platformSearch by rememberSaveable { mutableStateOf(false) }
    var platformQuery by rememberSaveable { mutableStateOf("") }
    val verified = tmdb.verified
    val localIndex by produceState<PlatformCatalogue.CategoryIndex?>(null,library) {
        value=withContext(Dispatchers.Default){PlatformCatalogue.categoryIndex(library)}
    }
    val grouped by produceState<Map<String,List<MediaItem>>?>(null,localIndex,verified,tmdb.manualKeys) {
        value=localIndex?.let { index -> withContext(Dispatchers.Default){PlatformCatalogue.categoryFirst(index,verified,tmdb.manualKeys)} }
    }
    val available by produceState<List<WajedPlatform>>(emptyList(), grouped, verified) {
        value = withContext(Dispatchers.Default) { PlatformCatalogue.featuredPlatforms(grouped.orEmpty()) }
    }
    val shownPlatforms=remember(available,platformQuery){available.filter { p ->
        platformQuery.isBlank() || p.label.contains(platformQuery.trim(),ignoreCase=true) ||
            p.aliases.any { it.contains(platformQuery.trim(),ignoreCase=true) }
    }}
    val logos by produceState<Map<String,String>>(emptyMap(),tmdb.logoPaths) {
        value=withContext(Dispatchers.Default){ PlatformCatalogue.logoPathsByPlatform(tmdb.logoPaths) }
    }
    val filtered by produceState<List<MediaItem>?>(null, library, grouped, selected, type, query) {
        val index = grouped
        value = if (index == null || selected.isBlank()) null else withContext(Dispatchers.Default) {
            val base = if (selected == "all") library else index[selected].orEmpty()
            base.filter { (it.kind == MediaKind.MOVIE || it.kind == MediaKind.SERIES) &&
                (type == "all" || (type == "movie" && it.kind == MediaKind.MOVIE) || (type == "series" && it.kind == MediaKind.SERIES)) &&
                (query.isBlank() || it.title.contains(query.trim(), ignoreCase = true)) }
        }
    }
    val listing by produceState<PlatformCatalogue.RecentListing?>(null, filtered, tmdb.activityDates) {
        value = filtered?.let { items -> withContext(Dispatchers.Default) { PlatformCatalogue.recentListing(items,tmdb.activityDates) } }
    }
    val first = remember { FocusRequester() }
    val firstTile=remember { FocusRequester() }
    val remote=WajedRemoteMode()
    WajedInitialFocus(first, remote)
    var focusedHub by remember(selected){mutableStateOf(false)}
    LaunchedEffect(remote,selected,shownPlatforms.isNotEmpty(),platformSearch){
        if(remote&&selected.isBlank()&&shownPlatforms.isNotEmpty()&&!platformSearch&&!focusedHub){
            withFrameNanos { }
            runCatching { firstTile.requestFocus() }
            focusedHub=true
        }
    }
    fun back() {
        if(selected.isNotBlank()){selected="";query="";type="all"}
        else if(platformSearch){platformSearch=false;platformQuery=""}
        else onBack()
    }
    BackHandler(enabled=selected.isNotBlank()||platformSearch){back()}
    if (credits) AlertDialog(onDismissRequest = { credits = false },
        title = { Text("مصادر بيانات المنصات") },
        text = { Text("تبدأ المنصات من الكاتجري الرئيسي والفرعي الصريح، وتُستكمل بمطابقات TMDB وJustWatch المؤكدة في الدول المتاحة.\nThis product uses the TMDB API but is not endorsed or certified by TMDB.") },
        confirmButton = { TextButton(onClick = { credits = false }) { Text("إغلاق") } })
    val label = when(selected){
        "all" -> "كل المحتوى"
        "unknown" -> "غير مؤكد"
        "" -> "المنصات"
        else -> available.firstOrNull { it.key==selected }?.label ?: PlatformCatalogue.platforms.firstOrNull { it.key==selected }?.label ?: "المنصة"
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF16091D))){
            val portrait=maxWidth<600.dp || maxHeight>maxWidth
            val headerHeight=if(portrait) 66.dp else (maxHeight*.18f).coerceIn(55.dp,100.dp)
            val footerHeight=if(portrait) 30.dp else (maxHeight*.115f).coerceIn(30.dp,64.dp)
            val padding=if(portrait) 12.dp else (maxWidth*.027f).coerceIn(16.dp,36.dp)
            val tileHeight=if(portrait) 102.dp else ((maxHeight-headerHeight-footerHeight-36.dp)/2).coerceAtLeast(80.dp)
            if(selected.isBlank()) Image(painterResource(R.drawable.wajed_premium_home_backdrop),null,Modifier.matchParentSize(),contentScale=ContentScale.Crop)
            Column(Modifier.fillMaxSize().padding(horizontal=padding,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                if(selected.isBlank()){
                    // Mirrored header matching the supplied TV design: brand right, title centered,
                    // explicit search and back actions left.
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr){
                        Box(Modifier.fillMaxWidth().height(headerHeight),contentAlignment=Alignment.Center){
                            Row(Modifier.align(Alignment.CenterStart),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
                                HubAction("رجوع",Icons.Rounded.ArrowBack,Modifier.focusRequester(first),!portrait){back()}
                                HubAction("بحث",Icons.Rounded.Search,Modifier,false){platformSearch=!platformSearch;if(!platformSearch)platformQuery=""}
                            }
                            Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.widthIn(max=if(portrait) 100.dp else 200.dp)){
                                Text("المنصات",color=Color.White,fontWeight=FontWeight.ExtraBold,fontSize=if(portrait) 19.sp else 27.sp)
                                Box(Modifier.width(if(portrait) 65.dp else 125.dp).height(2.dp).background(Brush.horizontalGradient(listOf(Color.Transparent,Color(0xFFE348E6),Color.Transparent))))
                            }
                            WajedBrandLockup(compact=true,wordmarkWidth=if(portrait) 70.dp else 115.dp,modifier=Modifier.align(Alignment.CenterEnd))
                        }
                    }
                    if(platformSearch){
                        OutlinedTextField(platformQuery,{platformQuery=it.take(100)},Modifier.fillMaxWidth(),singleLine=true,placeholder={Text("ابحث عن منصة")},leadingIcon={Icon(Icons.Rounded.Search,null)})
                    }
                    if(shownPlatforms.isEmpty()){
                        Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){
                            Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)){
                                if(tmdb.syncing || grouped==null)CircularProgressIndicator(color=WajedInk.amber)
                                else WajedPlatformsGlyph(Modifier.size(54.dp))
                                Text(if(platformQuery.isNotBlank())"لا توجد منصة مطابقة" else if(tmdb.syncing||grouped==null) "جاري تجهيز المنصات" else "لا توجد منصات متاحة في مكتبتك",color=Color.White,fontWeight=FontWeight.SemiBold)
                            }
                        }
                    }else LazyVerticalGrid(columns=GridCells.Fixed(if(portrait)2 else 3),modifier=Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement=Arrangement.spacedBy(if(portrait) 8.dp else 12.dp),verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(vertical=3.dp)){
                        items(shownPlatforms,key={it.key}){ platform ->
                            PlatformTile(platform.key,platform.label,logos[platform.key],tileHeight,
                                if(platform.key==shownPlatforms.firstOrNull()?.key)Modifier.focusRequester(firstTile) else Modifier){selected=platform.key;type="all";query=""}
                        }
                    }
                    Row(Modifier.fillMaxWidth().height(footerHeight),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        if(!portrait){Text("اختيار",color=Color.White,fontSize=12.sp);Text("OK",color=WajedInk.amber,fontSize=12.sp,modifier=Modifier.border(1.dp,WajedInk.amber,RoundedCornerShape(7.dp)).padding(horizontal=6.dp,vertical=2.dp));Text("• رجوع",color=Color.White,fontSize=12.sp)}
                        if(tmdb.syncing)CircularProgressIndicator(Modifier.size(13.dp),strokeWidth=2.dp,color=WajedInk.amber)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick={credits=true}){Text("TMDB · JustWatch",fontSize=10.sp,color=WajedInk.muted)}
                    }
                }else {
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                        IconButton(onClick={back()},modifier=Modifier.focusRequester(first)){Icon(Icons.Rounded.ArrowBack,"رجوع",tint=Color.White)}
                        Text(label,color=Color.White,fontWeight=FontWeight.Bold,fontSize=24.sp,modifier=Modifier.weight(1f))
                        WajedBrandLockup(compact=true,wordmarkWidth=80.dp)
                    }
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        listOf("all" to "الكل","movie" to "أفلام","series" to "مسلسلات").forEach { (id,text) -> PlatformChip(text,type==id){type=id} }
                        if(!portrait) OutlinedTextField(query,{query=it.take(180)},Modifier.weight(1f),singleLine=true,
                            placeholder={Text("ابحث بالاسم",maxLines=1)},leadingIcon={Icon(Icons.Rounded.Search,null)})
                    }
                    if(portrait) OutlinedTextField(query,{query=it.take(180)},Modifier.fillMaxWidth(),singleLine=true,
                        placeholder={Text("ابحث بالاسم",maxLines=1)},leadingIcon={Icon(Icons.Rounded.Search,null)})
                    if(selected=="unknown")Text("أعمال قيد الفحص أو لا تتوفر لها منصة مؤكدة.",color=WajedInk.muted,fontSize=12.sp)
                    val results=listing
                    if(results==null)Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){CircularProgressIndicator(color=WajedInk.amber)}
                    else if(results.recent.isEmpty() && results.remaining.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){Text("لا يوجد محتوى مطابق",color=WajedInk.muted)}
                    else LazyVerticalGrid(columns=GridCells.Adaptive(if(portrait) 105.dp else 120.dp),modifier=Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                        if(results.recent.isNotEmpty()) {
                            item(span={GridItemSpan(maxLineSpan)},key="recent_header"){ PlatformSectionTitle("الأحدث") }
                            items(results.recent,key=PlatformCatalogue::itemKey){ item ->
                                PlatformPoster(item,results.badges[PlatformCatalogue.itemKey(item)],onOpen)
                            }
                        }
                        if(results.remaining.isNotEmpty()) {
                            item(span={GridItemSpan(maxLineSpan)},key="remaining_header"){ PlatformSectionTitle(if(results.recent.isEmpty())"المحتوى المتاح" else "باقي المحتوى") }
                            items(results.remaining,key=PlatformCatalogue::itemKey){ item -> PlatformPoster(item,null,onOpen) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlatformLogo(label:String,path:String?,modifier:Modifier=Modifier){
    val url=remember(path){path?.takeIf{Regex("""/[A-Za-z0-9_-]{1,128}\.(?:png|jpg|jpeg|webp)""",RegexOption.IGNORE_CASE).matches(it)}?.let{"https://image.tmdb.org/t/p/w185$it"}}
    var loaded by remember(url){mutableStateOf(false)}
    Box(modifier.clip(RoundedCornerShape(11.dp)).background(Color(0xFF31203E)),contentAlignment=Alignment.Center){
        if(!loaded)Text(label.take(2).uppercase(),fontWeight=FontWeight.Bold,fontSize=20.sp,color=WajedInk.amber,textAlign=TextAlign.Center)
        if(url!=null)AsyncImage(model=url,contentDescription=label,modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Fit,
            onSuccess={loaded=true},onError={loaded=false})
    }
}

@Composable
private fun HubAction(label:String,icon:androidx.compose.ui.graphics.vector.ImageVector,modifier:Modifier,showLabel:Boolean,click:()->Unit){
    var focused by remember{mutableStateOf(false)}
    Surface(onClick=click,modifier=modifier.onFocusChanged{focused=it.isFocused}.height(42.dp),
        shape=RoundedCornerShape(25.dp),color=Color(0x882E1639),border=BorderStroke(if(focused)2.dp else 1.dp,if(focused)WajedInk.amber else Color(0xFF895193))){
        Row(Modifier.padding(horizontal=13.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
            Icon(icon,label,tint=Color.White,modifier=Modifier.size(21.dp))
            if(showLabel)Text(label,color=Color.White,fontSize=13.sp)
        }
    }
}

@Composable
private fun PlatformTile(key:String,label:String,path:String?,height:androidx.compose.ui.unit.Dp,modifier:Modifier=Modifier,click:()->Unit){
    var focused by remember{mutableStateOf(false)}
    val artwork=platformArtwork(key)
    val shape=RoundedCornerShape(17.dp)
    Card(onClick=click,modifier=modifier.onFocusChanged{focused=it.isFocused}.fillMaxWidth().height(height).semantics{contentDescription=label},
        shape=shape,border=BorderStroke(if(focused)3.dp else 1.15.dp,if(focused)Color(0xFFFFCD63) else Color(0xFF8B468D)),
        colors=CardDefaults.cardColors(containerColor=Color(0xFF24102E))){
        BoxWithConstraints(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF341738),Color(0xFF1F1028)))),contentAlignment=Alignment.Center){
            val logoSize = (maxHeight * .55f).coerceIn(32.dp, 80.dp)
            if(artwork!=null)Image(painterResource(artwork),null,Modifier.fillMaxSize(.96f),contentScale=ContentScale.Fit)
            else Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp),modifier=Modifier.padding(8.dp)){
                PlatformLogo(label,path,Modifier.size(logoSize))
                Text(label,color=Color.White,fontWeight=FontWeight.Bold,fontSize=13.sp,maxLines=2,textAlign=TextAlign.Center,overflow=TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun PlatformChip(label: String, selected: Boolean, click: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Surface(onClick = click, modifier = Modifier.onFocusChanged { focused = it.isFocused },
        color = if (selected) Color(0xFF4A2C50) else Color(0xFF21162B), shape = RoundedCornerShape(10.dp),
        border = BorderStroke(if (focused) 2.dp else 1.dp, if (focused || selected) WajedInk.amber else Color(0xFF493652))) {
        Text(label, color = if (selected) WajedInk.amber else Color.White, fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp, modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp))
    }
}



@Composable
private fun PlatformSectionTitle(title:String) {
    Text(title,color=WajedInk.amber,fontSize=18.sp,fontWeight=FontWeight.Bold,
        modifier=Modifier.fillMaxWidth().padding(vertical=5.dp))
}

@Composable
private fun PlatformPoster(item:MediaItem,badge:String?,onOpen:(MediaItem)->Unit) {
    var focused by remember { mutableStateOf(false) }
    Card(onClick={onOpen(item)},modifier=Modifier.onFocusChanged{focused=it.isFocused},
        shape=RoundedCornerShape(12.dp),border=BorderStroke(if(focused) 3.dp else 1.dp,if(focused)WajedInk.amber else Color(0xFF493652)),
        colors=CardDefaults.cardColors(containerColor=Color(0xFF21162B))){
        Box(Modifier.fillMaxWidth().aspectRatio(.70f).background(Color(0xFF302038)),contentAlignment=Alignment.Center){
            Icon(if(item.kind==MediaKind.SERIES)Icons.Rounded.Tv else Icons.Rounded.Movie,null,tint=WajedInk.muted)
            if(item.posterUrl.isNotBlank())AsyncImage(item.posterUrl,item.title,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
            if(badge!=null)Text(badge,color=Color(0xFF21162B),fontWeight=FontWeight.Bold,fontSize=10.sp,
                modifier=Modifier.align(Alignment.TopEnd).padding(5.dp).background(WajedInk.amber,RoundedCornerShape(6.dp)).padding(horizontal=5.dp,vertical=3.dp))
        }
        Text(item.title,color=Color.White,fontSize=12.sp,maxLines=3,modifier=Modifier.fillMaxWidth().padding(8.dp),fontWeight=FontWeight.SemiBold)
    }
}
