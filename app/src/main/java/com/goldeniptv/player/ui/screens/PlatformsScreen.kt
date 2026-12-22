package com.goldeniptv.player.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.data.model.PlatformCatalogue
import com.goldeniptv.player.data.model.PlatformShelfCatalogue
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
    // Precomputed above the tab state holder: opening the screen never scans the library.
    val grouped = tmdb.groups
    val available = remember(grouped){PlatformCatalogue.featuredPlatforms(grouped.orEmpty())}
    val shownPlatforms=remember(available,platformQuery){available.filter { p ->
        platformQuery.isBlank() || p.label.contains(platformQuery.trim(),ignoreCase=true) ||
            p.aliases.any { it.contains(platformQuery.trim(),ignoreCase=true) }
    }}
    val logos by produceState<Map<String,String>>(emptyMap(),tmdb.logoPaths) {
        value=withContext(Dispatchers.Default){ PlatformCatalogue.logoPathsByPlatform(tmdb.logoPaths) }
    }
    // Rebuild only the selected platform off the UI thread. Key the state to
    // filter changes so a previous mixed result can never flash in a new tab.
    val shelfState=remember(selected,type,query,grouped,tmdb.activityDates,tmdb.listings){mutableStateOf<PlatformShelfCatalogue.Shelves?>(null)}
    LaunchedEffect(shelfState){
        if(selected.isBlank()||grouped==null)return@LaunchedEffect
        shelfState.value=withContext(Dispatchers.Default){
            val base=if(selected=="all") library else grouped[selected].orEmpty()
            val listing=if(type=="all"&&query.isBlank())
                tmdb.listings[selected]?:PlatformCatalogue.recentListing(base,tmdb.activityDates)
            else PlatformCatalogue.recentListing(base.filter{
                (it.kind==MediaKind.MOVIE||it.kind==MediaKind.SERIES)&&
                (type=="all"||type=="movie"&&it.kind==MediaKind.MOVIE||type=="series"&&it.kind==MediaKind.SERIES)&&
                (query.isBlank()||it.title.contains(query.trim(),ignoreCase=true))
            },tmdb.activityDates)
            PlatformShelfCatalogue.build(listing)
        }
    }
    val shelves=shelfState.value
    var versionPicker by remember(selected) { mutableStateOf<PlatformShelfCatalogue.Work?>(null) }
    fun openWork(work:PlatformShelfCatalogue.Work) {
        if(work.versions.size>1)versionPicker=work else onOpen(work.primary)
    }
    versionPicker?.let { work ->
        PlatformVersionsDialog(work,onDismiss={versionPicker=null},onSelect={item->versionPicker=null;onOpen(item)})
    }
    val first = remember { FocusRequester() }
    val firstTile=remember { FocusRequester() }
    val firstContent=remember { FocusRequester() }
    val remote=WajedRemoteMode()
    WajedInitialFocus(first, remote)
    var focusedHub by remember(selected){mutableStateOf(false)}
    var focusedContent by remember(selected,type){mutableStateOf(false)}
    LaunchedEffect(remote,selected,type,shelves!=null) {
        if(remote&&selected.isNotBlank()&&query.isBlank()&&shelves!=null&&!focusedContent){
            withFrameNanos { }
            runCatching { if(shelves?.empty!=false)first.requestFocus() else firstContent.requestFocus() }
            focusedContent=true
        }
    }

    LaunchedEffect(remote,selected,shownPlatforms.isNotEmpty(),platformSearch){
        if(remote&&selected.isBlank()&&shownPlatforms.isNotEmpty()&&!platformSearch&&!focusedHub){
            withFrameNanos { }
            runCatching { firstTile.requestFocus() }
            focusedHub=true
        }
    }
    fun back() {
        if(selected.isNotBlank()&&(type!="all"||query.isNotBlank())){query="";type="all"}
        else if(selected.isNotBlank()){selected="";query="";type="all"}
        else if(platformSearch){platformSearch=false;platformQuery=""}
        else onBack()
    }
    BackHandler(enabled=versionPicker==null&&(selected.isNotBlank()||platformSearch)){back()}
    if (credits) AlertDialog(onDismissRequest = { credits = false },
        title = { Text("مصادر بيانات المنصات") },
        text = { Text("تُعرض الأعمال من فهرس المنصات المركزي والتصنيفات المتاحة في اشتراكك.\nThis product uses the TMDB API but is not endorsed or certified by TMDB.") },
        confirmButton = { TextButton(onClick = { credits = false }) { Text("إغلاق") } })
    val label = when(selected){
        "all" -> "كل المحتوى"
        "unknown" -> "غير مؤكد"
        "" -> "المنصات"
        else -> available.firstOrNull { it.key==selected }?.label ?: PlatformCatalogue.platforms.firstOrNull { it.key==selected }?.label ?: "المنصة"
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF16091D))){
            val screenWidth=maxWidth
            val screenHeight=maxHeight
            val portrait=screenWidth<600.dp || screenHeight>screenWidth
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
                                if(grouped==null)CircularProgressIndicator(color=WajedInk.amber)
                                else WajedPlatformsGlyph(Modifier.size(54.dp))
                                Text(if(platformQuery.isNotBlank())"لا توجد منصة مطابقة" else if(tmdb.unavailable) "تعذر الاتصال بقاعدة المنصات" else if(grouped==null) "جاري تجهيز المكتبة" else if(tmdb.syncing) "لم تصل مطابقات بعد — يتم تحديثها في الخلفية" else "لا توجد منصات متاحة في مكتبتك",color=Color.White,fontWeight=FontWeight.SemiBold)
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
                        if(tmdb.syncing)Text("تحديث الخلفية",fontSize=10.sp,color=WajedInk.muted)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick={credits=true}){Text("TMDB · JustWatch",fontSize=10.sp,color=WajedInk.muted)}
                    }
                }else {
                    val landscapeHeader= !portrait && screenWidth>=600.dp
                    if(landscapeHeader){
                        Row(Modifier.fillMaxWidth().heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
                            IconButton(onClick={back()},modifier=Modifier.focusRequester(first).size(40.dp)){Icon(Icons.Rounded.ArrowBack,"رجوع",tint=Color.White)}
                            Text(label,color=Color.White,fontWeight=FontWeight.ExtraBold,fontSize=24.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                            Box(Modifier.padding(horizontal=2.dp).height(30.dp).width(1.dp).background(Color(0xFF59465E)))
                            listOf("all" to "الكل","movie" to "أفلام","series" to "مسلسلات").forEach { (id,text) -> PlatformChip(text,type==id){type=id} }
                            PlatformSearch(query,{query=it.take(180)},Modifier.weight(1f))
                            WajedBrandLockup(compact=true,wordmarkWidth=if(screenWidth<760.dp)70.dp else 92.dp)
                        }
                    }else{
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            IconButton(onClick={back()},modifier=Modifier.focusRequester(first).size(38.dp)){Icon(Icons.Rounded.ArrowBack,"رجوع",tint=Color.White)}
                            Text(label,color=Color.White,fontWeight=FontWeight.ExtraBold,fontSize=23.sp,modifier=Modifier.weight(1f),maxLines=1)
                            WajedBrandLockup(compact=true,wordmarkWidth=76.dp)
                        }
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            listOf("all" to "الكل","movie" to "أفلام","series" to "مسلسلات").forEach { (id,text) -> PlatformChip(text,type==id){type=id} }
                            if(!portrait)PlatformSearch(query,{query=it.take(180)},Modifier.weight(1f))
                        }
                        if(portrait)PlatformSearch(query,{query=it.take(180)},Modifier.fillMaxWidth())
                    }
                    val results=shelves
                    if(results==null)Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){CircularProgressIndicator(color=WajedInk.amber)}
                    else if(results.empty) Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){Text("لا يوجد محتوى مطابق",color=WajedInk.muted)}
                    else if(type=="all"){
                        // Separate horizontally scrollable shelves, not a mixed grid.
                        val availableWidth=screenWidth-padding*2
                        val cardGap=if(portrait)8.dp else 10.dp
                        val headerBudget=if(landscapeHeader)84.dp else 128.dp
                        val imageHeight=if(portrait)142.dp else ((screenHeight-headerBudget-16.dp)/2-52.dp).coerceIn(60.dp,224.dp)
                        val cardWidth=if(portrait)106.dp else minOf((availableWidth-cardGap*5)/6,imageHeight*.96f).coerceIn(76.dp,208.dp)
                        val recentSeries=results.recent.filter{it.kind==MediaKind.SERIES}
                        val recentMovies=results.recent.filter{it.kind==MediaKind.MOVIE}
                        val olderSeries=results.remaining.filter{it.kind==MediaKind.SERIES}
                        val olderMovies=results.remaining.filter{it.kind==MediaKind.MOVIE}
                        LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(if(portrait)14.dp else 8.dp),contentPadding=PaddingValues(bottom=10.dp)){
                            if(recentSeries.isNotEmpty())item(key="latest_series"){PlatformShelf("أحدث المسلسلات",recentSeries,cardWidth,imageHeight,cardGap,{type="series"},::openWork,firstContent)}
                            else if(olderSeries.isNotEmpty())item(key="series"){PlatformShelf("المسلسلات",olderSeries,cardWidth,imageHeight,cardGap,{type="series"},::openWork,firstContent)}
                            if(recentMovies.isNotEmpty())item(key="latest_movies"){PlatformShelf("أحدث الأفلام",recentMovies,cardWidth,imageHeight,cardGap,{type="movie"},::openWork,if(recentSeries.isEmpty()&&olderSeries.isEmpty())firstContent else null)}
                            else if(olderMovies.isNotEmpty())item(key="movies"){PlatformShelf("الأفلام",olderMovies,cardWidth,imageHeight,cardGap,{type="movie"},::openWork,if(recentSeries.isEmpty()&&olderSeries.isEmpty())firstContent else null)}
                            if(recentSeries.isNotEmpty()&&olderSeries.isNotEmpty())item(key="older_series"){PlatformShelf("باقي المسلسلات",olderSeries,cardWidth,imageHeight,cardGap,{type="series"},::openWork)}
                            if(recentMovies.isNotEmpty()&&olderMovies.isNotEmpty())item(key="older_movies"){PlatformShelf("باقي الأفلام",olderMovies,cardWidth,imageHeight,cardGap,{type="movie"},::openWork)}
                        }
                    }else{
                        val series=type=="series"
                        LazyVerticalGrid(columns=GridCells.Adaptive(if(portrait)105.dp else 128.dp),modifier=Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement=Arrangement.spacedBy(9.dp),verticalArrangement=Arrangement.spacedBy(9.dp),contentPadding=PaddingValues(bottom=10.dp)){
                            if(results.recent.isNotEmpty()){
                                item(span={GridItemSpan(maxLineSpan)},key="recent_header"){PlatformSectionTitle(if(series)"أحدث المسلسلات" else "أحدث الأفلام")}
                                items(results.recent,key={it.key}){work->PlatformPoster(work,null,::openWork,if(work.key==results.recent.first().key)Modifier.focusRequester(firstContent)else Modifier)}
                            }
                            if(results.remaining.isNotEmpty()){
                                item(span={GridItemSpan(maxLineSpan)},key="remaining_header"){PlatformSectionTitle(if(series) (if(results.recent.isEmpty())"المسلسلات" else "باقي المسلسلات") else (if(results.recent.isEmpty())"الأفلام" else "باقي الأفلام"))}
                                items(results.remaining,key={it.key}){work->PlatformPoster(work,null,::openWork,if(results.recent.isEmpty()&&work.key==results.remaining.first().key)Modifier.focusRequester(firstContent)else Modifier)}
                            }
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
private fun PlatformSearch(query:String,onChange:(String)->Unit,modifier:Modifier=Modifier){
    OutlinedTextField(query,onChange,modifier.heightIn(min=46.dp),singleLine=true,textStyle=LocalTextStyle.current.copy(fontSize=13.sp),
        placeholder={Text("ابحث بالاسم",fontSize=13.sp,maxLines=1)},leadingIcon={Icon(Icons.Rounded.Search,null,modifier=Modifier.size(20.dp))},
        trailingIcon={if(query.isNotBlank())IconButton(onClick={onChange("")}){Icon(Icons.Rounded.Close,"مسح البحث",modifier=Modifier.size(18.dp))}},
        shape=RoundedCornerShape(12.dp),
        colors=OutlinedTextFieldDefaults.colors(focusedBorderColor=WajedInk.amber,unfocusedBorderColor=Color(0xFF6C566E),focusedContainerColor=Color(0xFF20152A),unfocusedContainerColor=Color(0xFF1B1023)))
}

@Composable
private fun PlatformShelf(title:String,works:List<PlatformShelfCatalogue.Work>,width:Dp,imageHeight:Dp,gap:Dp,onAll:()->Unit,onOpen:(PlatformShelfCatalogue.Work)->Unit,firstFocus:FocusRequester?=null){
    Column(verticalArrangement=Arrangement.spacedBy(5.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text(title,color=WajedInk.amber,fontSize=19.sp,fontWeight=FontWeight.ExtraBold,modifier=Modifier.weight(1f))
            var focused by remember{mutableStateOf(false)}
            Surface(onClick=onAll,modifier=Modifier.onFocusChanged{focused=it.isFocused},shape=RoundedCornerShape(9.dp),
                color=if(focused)Color(0xFF4A2C50)else Color.Transparent,border=BorderStroke(if(focused)2.dp else 1.dp,WajedInk.amber)){
                Row(Modifier.padding(horizontal=10.dp,vertical=5.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    Text("عرض الكل",color=Color.White,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                    Icon(Icons.Rounded.ArrowBack,null,tint=WajedInk.amber,modifier=Modifier.size(16.dp))
                }
            }
        }
        LazyRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(gap),contentPadding=PaddingValues(vertical=2.dp)){
            items(works,key={it.key}){work->
                Box(Modifier.width(width)){PlatformPoster(work,imageHeight,onOpen,if(firstFocus!=null&&work.key==works.first().key)Modifier.focusRequester(firstFocus)else Modifier)}
            }
        }
    }
}

@Composable
private fun PlatformPoster(work:PlatformShelfCatalogue.Work,imageHeight:Dp?,onOpen:(PlatformShelfCatalogue.Work)->Unit,modifier:Modifier=Modifier) {
    var focused by remember { mutableStateOf(false) }
    val item=work.primary
    Card(onClick={onOpen(work)},modifier=modifier.fillMaxWidth().onFocusChanged{focused=it.isFocused}.semantics{contentDescription=work.title},
        shape=RoundedCornerShape(12.dp),border=BorderStroke(if(focused) 3.dp else 1.dp,if(focused)WajedInk.amber else Color(0xFF493652)),
        colors=CardDefaults.cardColors(containerColor=if(focused)Color(0xFF3A2647)else Color(0xFF21162B))){
        val artworkModifier=if(imageHeight==null)Modifier.fillMaxWidth().aspectRatio(.72f) else Modifier.fillMaxWidth().height(imageHeight)
        Box(artworkModifier.background(Color(0xFF302038)),contentAlignment=Alignment.Center){
            Icon(if(item.kind==MediaKind.SERIES)Icons.Rounded.Tv else Icons.Rounded.Movie,null,tint=WajedInk.muted)
            if(item.posterUrl.isNotBlank())AsyncImage(item.posterUrl,null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
            if(work.badge!=null)Text("جديد",color=Color(0xFF21162B),fontWeight=FontWeight.Bold,fontSize=10.sp,
                modifier=Modifier.align(Alignment.TopStart).padding(6.dp).background(WajedInk.amber,RoundedCornerShape(6.dp)).padding(horizontal=7.dp,vertical=3.dp))
        }
        Box(Modifier.fillMaxWidth().height(30.dp).padding(horizontal=5.dp),contentAlignment=Alignment.Center){
            Text(work.title,color=Color.White,fontSize=11.sp,maxLines=2,overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center,fontWeight=FontWeight.SemiBold)
        }
    }
}

@Composable
private fun PlatformVersionsDialog(work:PlatformShelfCatalogue.Work,onDismiss:()->Unit,onSelect:(MediaItem)->Unit){
    val first=remember{FocusRequester()}
    WajedInitialFocus(first,WajedRemoteMode())
    AlertDialog(onDismissRequest=onDismiss,title={Text("اختر نسخة التشغيل",fontWeight=FontWeight.Bold)},
        text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text(work.title,fontWeight=FontWeight.SemiBold)
                LazyColumn(Modifier.heightIn(max=280.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                    items(work.versions.size){i->
                        val item=work.versions[i]
                        var focused by remember(item){mutableStateOf(false)}
                        val modifier=if(i==0)Modifier.focusRequester(first)else Modifier
                        Surface(onClick={onSelect(item)},modifier=modifier.fillMaxWidth().onFocusChanged{focused=it.isFocused},shape=RoundedCornerShape(10.dp),
                            color=if(focused)Color(0xFF4A2C50)else Color(0xFF21162B),border=BorderStroke(if(focused)2.dp else 1.dp,if(focused)WajedInk.amber else Color(0xFF493652))){
                            Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                Icon(Icons.Rounded.PlayArrow,null,tint=WajedInk.amber)
                                Text(PlatformShelfCatalogue.qualityLabel(item)?:("نسخة "+(i+1)),fontWeight=FontWeight.Bold,color=Color.White)
                                Text(item.title,modifier=Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis,color=WajedInk.muted,fontSize=12.sp)
                            }
                        }
                    }
                }
            }
        },confirmButton={},dismissButton={TextButton(onClick=onDismiss){Text("إلغاء")}})
}
