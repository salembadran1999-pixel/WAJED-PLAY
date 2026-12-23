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
    "yango" -> R.drawable.wajed_platform_yango
    else -> null
}

@Composable
internal fun PlatformsScreen(library: List<MediaItem>, tmdb: TmdbCatalogueState, onOpen: (MediaItem) -> Unit, onBack: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf("all") }
    var credits by remember { mutableStateOf(false) }
    val grouped = tmdb.groups
    val available = remember(grouped){PlatformCatalogue.featuredPlatforms(grouped.orEmpty())}
    val logos by produceState<Map<String,String>>(emptyMap(),tmdb.logoPaths) {
        value=withContext(Dispatchers.Default){ PlatformCatalogue.logoPathsByPlatform(tmdb.logoPaths) }
    }
    // Only catalogue changes rebuild grouping; opening a section uses the existing result.
    val shelfState=remember(selected,grouped,tmdb.activityDates,tmdb.listings,tmdb.displayTitles,tmdb.ratings){mutableStateOf<PlatformShelfCatalogue.Shelves?>(null)}
    LaunchedEffect(shelfState){
        if(selected.isBlank()||grouped==null)return@LaunchedEffect
        shelfState.value=withContext(Dispatchers.Default){
            val base=if(selected=="all") library else grouped[selected].orEmpty()
            PlatformShelfCatalogue.build(tmdb.listings[selected]?:PlatformCatalogue.recentListing(base,tmdb.activityDates),tmdb.displayTitles,tmdb.ratings)
        }
    }
    val shelves=shelfState.value
    // Keep genuine recent releases first, then highlight reviewed items within older content.
    // The manual review status is not shown as a separate customer-facing section.
    val works=remember(shelves,tmdb.manualKeys){
        shelves?.let{ shelf->shelf.recent+shelf.remaining.sortedByDescending { work->
            work.versions.any { PlatformCatalogue.itemKey(it) in tmdb.manualKeys }
        }}.orEmpty()
    }
    val series=remember(works){works.filter{it.kind==MediaKind.SERIES}}
    val movies=remember(works){works.filter{it.kind==MediaKind.MOVIE}}
    var versionPicker by remember(selected) { mutableStateOf<PlatformShelfCatalogue.Work?>(null) }
    fun openWork(work:PlatformShelfCatalogue.Work) {
        if(work.versions.size>1)versionPicker=work else onOpen(work.primary)
    }
    versionPicker?.let { work ->
        PlatformVersionsDialog(work,onDismiss={versionPicker=null},onSelect={item->versionPicker=null;onOpen(item)})
    }
    val first=remember{FocusRequester()}
    val firstTile=remember{FocusRequester()}
    val firstContent=remember{FocusRequester()}
    val remote=WajedRemoteMode()
    WajedInitialFocus(first,remote)
    LaunchedEffect(remote,selected,available.isNotEmpty()){
        if(remote&&selected.isBlank()&&available.isNotEmpty()){
            withFrameNanos{}
            runCatching{firstTile.requestFocus()}
        }
    }
    LaunchedEffect(remote,selected,type,shelves!=null){
        if(remote&&selected.isNotBlank()&&shelves!=null){
            withFrameNanos{}
            runCatching{if(shelves.empty)first.requestFocus() else firstContent.requestFocus()}
        }
    }
    fun back(){
        if(selected.isNotBlank()&&type!="all"){type="all"}
        else if(selected.isNotBlank()){selected="";type="all"}
        else onBack()
    }
    BackHandler(enabled=versionPicker==null&&selected.isNotBlank()){back()}
    if(credits)AlertDialog(onDismissRequest={credits=false},
        title={Text("مصادر بيانات المنصات")},
        text={Text("تُعرض الأعمال من فهرس المنصات المركزي والتصنيفات المتاحة في اشتراكك.\nThis product uses the TMDB API but is not endorsed or certified by TMDB.")},
        confirmButton={TextButton(onClick={credits=false}){Text("إغلاق")}})
    val label=available.firstOrNull{it.key==selected}?.label ?: "المنصة"
    val heading=when(type){"series"->"$label · المسلسلات";"movie"->"$label · الأفلام";else->label}
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl){
        BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF16091D))){
            val portrait=maxWidth<600.dp||maxHeight>maxWidth
            val screenWidth=maxWidth
            val screenHeight=maxHeight
            val padding=if(portrait)12.dp else (screenWidth*.025f).coerceIn(12.dp,32.dp)
            val headerHeight=if(selected.isBlank()) (screenHeight*.17f).coerceIn(44.dp,78.dp) else (screenHeight*.12f).coerceIn(38.dp,56.dp)
            if(selected.isBlank())Image(painterResource(R.drawable.wajed_premium_home_backdrop),null,Modifier.matchParentSize(),contentScale=ContentScale.Crop)
            Column(Modifier.fillMaxSize().padding(horizontal=padding,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                if(selected.isBlank()){
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr){
                        Box(Modifier.fillMaxWidth().height(headerHeight),contentAlignment=Alignment.Center){
                            HubAction("رجوع",Icons.Rounded.ArrowBack,Modifier.align(Alignment.CenterStart).focusRequester(first),true){back()}
                            Text("المنصات",color=Color.White,fontWeight=FontWeight.ExtraBold,fontSize=if(portrait)21.sp else 26.sp)
                            WajedBrandLockup(compact=true,wordmarkWidth=if(portrait)64.dp else 98.dp,modifier=Modifier.align(Alignment.CenterEnd))
                        }
                    }
                    if(available.isEmpty()){
                        Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){
                            Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)){
                                if(grouped==null)CircularProgressIndicator(color=WajedInk.amber)
                                else WajedPlatformsGlyph(Modifier.size(54.dp))
                                Text(if(tmdb.unavailable)"تعذر الاتصال بقاعدة المنصات" else if(grouped==null)"جاري تجهيز المكتبة" else "لا توجد منصات متاحة في مكتبتك",color=Color.White)
                            }
                        }
                    }else{
                        // Exactly the available six featured platforms; no scroll container.
                        val columns=if(portrait)2 else 3
                        val rows=available.chunked(columns)
                        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()){
                            val gap=if(portrait)8.dp else 10.dp
                            val cellHeight=(maxHeight-gap*(rows.size-1))/rows.size
                            val cellWidth=(maxWidth-gap*(columns-1))/columns
                            Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(gap)){
                                rows.forEach{row->
                                    Row(Modifier.fillMaxWidth().height(cellHeight),horizontalArrangement=Arrangement.spacedBy(gap)){
                                        row.forEach{platform->
                                            key(platform.key){
                                                Box(Modifier.width(cellWidth).fillMaxHeight()){
                                                    PlatformTile(platform.key,platform.label,logos[platform.key],cellHeight,
                                                        if(platform.key==available.first().key)Modifier.focusRequester(firstTile) else Modifier){
                                                        selected=platform.key;type="all"
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().height(28.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        if(!portrait)Text("OK · اختيار    •    رجوع",color=Color.White,fontSize=11.sp)
                        if(tmdb.syncing)Text("تحديث الخلفية",fontSize=10.sp,color=WajedInk.muted)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick={credits=true},contentPadding=PaddingValues(horizontal=6.dp,vertical=0.dp)){Text("TMDB · JustWatch",fontSize=10.sp,color=WajedInk.muted)}
                    }
                }else{
                    // Compact header: platform identity, back, WAJED branding. No search or filters.
                    Row(Modifier.fillMaxWidth().height(headerHeight),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        HubAction("رجوع",Icons.Rounded.ArrowBack,Modifier.focusRequester(first),!portrait){back()}
                        Text(heading,color=Color.White,fontWeight=FontWeight.ExtraBold,fontSize=if(portrait)18.sp else 22.sp,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f))
                        if(!portrait)WajedBrandLockup(compact=true,wordmarkWidth=64.dp)
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent,Color(0xFF8E418C),Color.Transparent))))
                    if(shelves==null)Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){CircularProgressIndicator(color=WajedInk.amber)}
                    else if(shelves.empty)Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){Text("لا يوجد محتوى متاح",color=WajedInk.muted)}
                    else if(type=="all"){
                        val contentWidth=screenWidth-padding*2
                        val cardWidth=if(portrait)112.dp else ((contentWidth-9.dp*6)/7).coerceIn(92.dp,150.dp)
                        LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(14.dp),contentPadding=PaddingValues(bottom=12.dp)){
                            if(series.isNotEmpty())item(key="series"){PlatformPreviewShelf(
                                title=if(series.any{it.badge!=null})"أحدث المسلسلات" else "المسلسلات",works=series,
                                width=cardWidth,portrait=portrait,platformKey=selected,onAll={type="series"},onOpen=::openWork,firstFocus=firstContent)}
                            if(movies.isNotEmpty())item(key="movies"){PlatformPreviewShelf(
                                title=if(movies.any{it.badge!=null})"أحدث الأفلام" else "الأفلام",works=movies,
                                width=cardWidth,portrait=portrait,platformKey=selected,onAll={type="movie"},onOpen=::openWork,firstFocus=if(series.isEmpty())firstContent else null)}
                        }
                    }else{
                        val all=if(type=="series")series else movies
                        LazyVerticalGrid(columns=GridCells.Adaptive(if(portrait)105.dp else 114.dp),
                            modifier=Modifier.weight(1f).fillMaxWidth(),
                            horizontalArrangement=Arrangement.spacedBy(9.dp),verticalArrangement=Arrangement.spacedBy(9.dp),
                            contentPadding=PaddingValues(bottom=12.dp)){
                            items(all,key={it.key}){work->
                                PlatformPoster(work,selected,::openWork,if(work.key==all.first().key)Modifier.focusRequester(firstContent)else Modifier, fixedHeight=false)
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
            if(artwork!=null)Image(painterResource(artwork),null,Modifier.fillMaxSize(if(key=="yango")1f else .96f),contentScale=if(key=="yango")ContentScale.Crop else ContentScale.Fit)
            else Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp),modifier=Modifier.padding(8.dp)){
                PlatformLogo(label,path,Modifier.size(logoSize))
                Text(label,color=Color.White,fontWeight=FontWeight.Bold,fontSize=13.sp,maxLines=2,textAlign=TextAlign.Center,overflow=TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun PlatformPageAction(label:String,icon:androidx.compose.ui.graphics.vector.ImageVector,enabled:Boolean=true,onClick:()->Unit){
    var focused by remember{mutableStateOf(false)}
    Surface(onClick=onClick,enabled=enabled,modifier=Modifier.onFocusChanged{focused=it.isFocused},shape=RoundedCornerShape(9.dp),
        color=if(focused)Color(0xFF513040)else Color(0xFF21162B),
        border=BorderStroke(if(focused)2.dp else 1.dp,if(enabled)WajedInk.amber else Color(0xFF493652))){
        Row(Modifier.padding(horizontal=10.dp,vertical=5.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
            Text(label,color=if(enabled)Color.White else WajedInk.muted,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
            Icon(icon,null,tint=if(enabled)WajedInk.amber else WajedInk.muted,modifier=Modifier.size(16.dp))
        }
    }
}

@Composable
private fun PlatformPreviewShelf(title:String,works:List<PlatformShelfCatalogue.Work>,width:Dp,portrait:Boolean,platformKey:String,onAll:()->Unit,onOpen:(PlatformShelfCatalogue.Work)->Unit,firstFocus:FocusRequester?){
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)){
        Row(Modifier.fillMaxWidth().height(33.dp),verticalAlignment=Alignment.CenterVertically){
            Text(title,color=WajedInk.amber,fontSize=if(portrait)16.sp else 18.sp,fontWeight=FontWeight.ExtraBold,modifier=Modifier.weight(1f))
            PlatformPageAction("عرض الكل",Icons.Rounded.ArrowBack,onClick=onAll)
        }
        LazyRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp),contentPadding=PaddingValues(vertical=2.dp)){
            items(works,key={it.key}){work->
                Box(Modifier.width(width).height(width*1.43f+39.dp)){
                    PlatformPoster(work,platformKey,onOpen,if(work.key==works.first().key&&firstFocus!=null)Modifier.focusRequester(firstFocus)else Modifier)
                }
            }
        }
    }
}

@Composable
private fun PlatformPoster(work:PlatformShelfCatalogue.Work,platformKey:String,onOpen:(PlatformShelfCatalogue.Work)->Unit,modifier:Modifier=Modifier,fixedHeight:Boolean=true){
    var focused by remember{mutableStateOf(false)}
    val item=work.primary
    val (brand, brandColor) = when(platformKey) {
        "shahid" -> "شاهد" to Color(0xFF25D8C2)
        "netflix" -> "NETFLIX" to Color(0xFFE50914)
        "watchit" -> "WATCH IT" to Color(0xFFFFCA45)
        "starz" -> "STARZPLAY" to Color(0xFF16D9DC)
        "disney" -> "Disney+" to Color(0xFF66A9FF)
        "yango" -> "Yango Play" to Color(0xFFFF588A)
        else -> "" to Color(0xFF493652)
    }
    Card(onClick={onOpen(work)},modifier=(if(fixedHeight)modifier.fillMaxSize() else modifier.fillMaxWidth().aspectRatio(.60f)).onFocusChanged{focused=it.isFocused}.semantics{contentDescription=work.title+(work.rating?.let{"، تقييم TMDB "+String.format(java.util.Locale.US,"%.1f",it)+" من 10"}?:"")},
        shape=RoundedCornerShape(10.dp),border=BorderStroke(if(focused)3.dp else 1.5.dp,if(focused)WajedInk.amber else brandColor),
        colors=CardDefaults.cardColors(containerColor=if(focused)Color(0xFF3A2647)else Color(0xFF21162B))){
        Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF302038)),contentAlignment=Alignment.Center){
            Icon(if(item.kind==MediaKind.SERIES)Icons.Rounded.Tv else Icons.Rounded.Movie,null,tint=WajedInk.muted)
            if(item.posterUrl.isNotBlank())AsyncImage(item.posterUrl,null,Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
            if(brand.isNotEmpty()) {
                Box(Modifier.matchParentSize().border(1.dp,brandColor.copy(alpha=.85f),RoundedCornerShape(topStart=9.dp,topEnd=9.dp)))
                Row(Modifier.align(Alignment.BottomStart).padding(4.dp)
                    .background(Color(0xEF110B18),RoundedCornerShape(6.dp))
                    .border(1.dp,brandColor,RoundedCornerShape(6.dp))
                    .padding(horizontal=5.dp,vertical=2.dp),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(3.dp)) {
                    Text(brand,color=if(platformKey=="netflix") brandColor else Color.White,
                        fontSize=9.sp,fontWeight=FontWeight.ExtraBold,maxLines=1)
                    if(platformKey=="shahid") listOf(Color(0xFF14D959),Color(0xFF15DCC5),Color(0xFF1FA9EC)).forEach { dot ->
                        Box(Modifier.size(3.dp).background(dot,RoundedCornerShape(50)))
                    }
                }
            }
            if(work.badge!=null)Text("جديد",color=if(platformKey=="netflix")Color.White else Color(0xFF171021),fontWeight=FontWeight.Bold,fontSize=9.sp,
                modifier=Modifier.align(Alignment.TopStart).padding(4.dp).background(brandColor,RoundedCornerShape(5.dp)).padding(horizontal=6.dp,vertical=3.dp))
            work.rating?.let { rating->
                Row(Modifier.align(Alignment.TopEnd).padding(4.dp)
                    .background(Color(0xF2110B18),RoundedCornerShape(5.dp))
                    .border(1.dp,brandColor,RoundedCornerShape(5.dp))
                    .padding(horizontal=4.dp,vertical=3.dp),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(3.dp)){
                    Text("★",color=brandColor,fontSize=10.sp,fontWeight=FontWeight.Bold)
                    Text(String.format(java.util.Locale.US,"%.1f",rating),color=Color.White,fontSize=10.sp,fontWeight=FontWeight.Bold,maxLines=1)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(39.dp).padding(horizontal=5.dp),contentAlignment=Alignment.Center){
            Text(work.title,color=Color.White,fontSize=12.sp,lineHeight=15.sp,maxLines=2,overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center,fontWeight=FontWeight.SemiBold)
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

