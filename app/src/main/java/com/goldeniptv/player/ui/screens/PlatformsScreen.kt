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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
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

internal data class PlatformVisualStyle(
    val label: String,
    val accent: Color,
    val glow: Color,
    val base: Color,
    val badgeInk: Color = Color.White,
)

internal fun platformStyle(key: String): PlatformVisualStyle = when (key) {
    "shahid" -> PlatformVisualStyle("شاهد", Color(0xFF36E2C4), Color(0xFF075047), Color(0xFF04100F), Color(0xFF06231D))
    "netflix" -> PlatformVisualStyle("Netflix", Color(0xFFFF4050), Color(0xFF5C0714), Color(0xFF110508))
    "watchit" -> PlatformVisualStyle("WATCH IT", Color(0xFFFFC54B), Color(0xFF4B3008), Color(0xFF100D07), Color(0xFF271A00))
    "starz" -> PlatformVisualStyle("STARZPLAY", Color(0xFF25DDE7), Color(0xFF06404C), Color(0xFF031014), Color(0xFF04242A))
    "disney" -> PlatformVisualStyle("Disney+", Color(0xFF74B9FF), Color(0xFF102C70), Color(0xFF050B1B), Color(0xFF071D39))
    "yango" -> PlatformVisualStyle("Yango Play", Color(0xFFFF659B), Color(0xFF570D3B), Color(0xFF150610), Color(0xFF300B1D))
    else -> PlatformVisualStyle("", Color(0xFFDE94E7), Color(0xFF3B1945), Color(0xFF140B1C))
}

private fun Modifier.platformBackdrop(style: PlatformVisualStyle) = this
    .background(style.base)
    .drawBehind {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(style.glow.copy(alpha = .87f), style.base.copy(alpha = 0f)),
                center = Offset(size.width * .82f, 0f),
                radius = size.width.coerceAtLeast(1f) * .72f
            )
        )
    }

@Composable
internal fun PlatformsScreen(library: List<MediaItem>, tmdb: TmdbCatalogueState, onOpen: (MediaItem, String, Double?) -> Unit, onBack: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf("all") }
    var lastSelected by rememberSaveable { mutableStateOf("") }
    val grouped = tmdb.groups
    val available = remember(grouped){PlatformCatalogue.featuredPlatforms(grouped.orEmpty())}
    val logos by produceState<Map<String,String>>(emptyMap(),tmdb.logoPaths) {
        value=withContext(Dispatchers.Default){ PlatformCatalogue.logoPathsByPlatform(tmdb.logoPaths) }
    }
    // All shelves are prepared ahead of entry by the shared catalogue controller.
    val shelves=tmdb.shelves[selected]
    val works=shelves?.newestFirst.orEmpty()
    val series=remember(works){works.filter{it.kind==MediaKind.SERIES}}
    val movies=remember(works){works.filter{it.kind==MediaKind.MOVIE}}
    var versionPicker by remember(selected) { mutableStateOf<PlatformShelfCatalogue.Work?>(null) }
    fun openWork(work:PlatformShelfCatalogue.Work) {
        if(work.versions.size>1)versionPicker=work else onOpen(work.primary, selected, work.rating)
    }
    versionPicker?.let { work ->
        PlatformVersionsDialog(work,onDismiss={versionPicker=null},onSelect={item->versionPicker=null;onOpen(item, selected, work.rating)})
    }
    val first=remember{FocusRequester()}
    val platformKeys=available.map{it.key}
    val tileFocus=remember(platformKeys){platformKeys.associateWith{FocusRequester()}}
    val firstContent=remember{FocusRequester()}
    val remote=WajedRemoteMode()
    LaunchedEffect(remote,selected,platformKeys){
        if(remote&&selected.isBlank()){
            withFrameNanos{}
            val target=tileFocus[lastSelected] ?: platformKeys.firstOrNull()?.let{tileFocus[it]} ?: first
            runCatching{target.requestFocus()}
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
    val label=available.firstOrNull{it.key==selected}?.label ?: "المنصة"
    val heading=when(type){"series"->"$label · المسلسلات";"movie"->"$label · الأفلام";else->label}
    val visual = remember(selected) { platformStyle(selected) }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl){
        BoxWithConstraints(Modifier.fillMaxSize().then(if (selected.isBlank()) Modifier.background(Color(0xFF16091D)) else Modifier.platformBackdrop(visual))){
            val portrait=maxWidth<600.dp||maxHeight>maxWidth
            val screenWidth=maxWidth
            val screenHeight=maxHeight
            val padding=if(portrait)12.dp else (screenWidth*(if(selected.isBlank()) .033f else .025f)).coerceIn(12.dp,42.dp)
            val headerHeight=if(selected.isBlank()) (screenHeight*.17f).coerceIn(44.dp,78.dp) else (screenHeight*.12f).coerceIn(38.dp,56.dp)
            if(selected.isBlank()){
                Image(painterResource(R.drawable.wajed_premium_home_backdrop),null,Modifier.matchParentSize(),contentScale=ContentScale.Crop)
                // Subdue the area behind tiles without darkening the skyline.
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                    0f to Color.Black.copy(alpha=.18f),
                    .75f to Color.Black.copy(alpha=.28f),
                    1f to Color.Transparent)))
            }
            Column(Modifier.fillMaxSize().padding(horizontal=padding,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                if(selected.isBlank()){
                    val columns=if(portrait)2 else 3
                    val topLeft=platformKeys.take(columns).lastOrNull()?.let{tileFocus[it]} ?: FocusRequester.Cancel
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr){
                        Box(Modifier.fillMaxWidth().height(headerHeight),contentAlignment=Alignment.Center){
                            HubAction("رجوع",Icons.Rounded.ArrowBack,Modifier.align(Alignment.CenterStart).width(if(portrait)48.dp else 64.dp)
                                .focusRequester(first).focusProperties{down=topLeft},false){back()}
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
                        val rows=available.chunked(columns)
                        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()){
                            val gap=if(portrait)9.dp else 12.dp
                            val cellHeight=((maxHeight-gap*(rows.size-1))/rows.size).coerceAtLeast(1.dp)
                            val cellWidth=((maxWidth-gap*(columns-1))/columns).coerceAtLeast(1.dp)
                            fun tileAt(index:Int)=platformKeys.getOrNull(index)?.let{tileFocus[it]} ?: FocusRequester.Cancel
                            Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(gap)){
                                rows.forEach{row->
                                    Row(Modifier.fillMaxWidth().height(cellHeight),horizontalArrangement=Arrangement.spacedBy(gap,Alignment.CenterHorizontally)){
                                        row.forEach{platform->
                                            key(platform.key){
                                                val index=platformKeys.indexOf(platform.key)
                                                val focusModifier=Modifier.focusRequester(tileFocus.getValue(platform.key))
                                                    .focusProperties {
                                                        // RTL grid: index zero is the rightmost tile.
                                                        right=if(index%columns>0)tileAt(index-1) else FocusRequester.Cancel
                                                        left=if(index%columns<columns-1)tileAt(index+1) else FocusRequester.Cancel
                                                        up=if(index>=columns)tileAt(index-columns) else first
                                                        down=tileAt(index+columns)
                                                    }
                                                Box(Modifier.width(cellWidth).fillMaxHeight()){
                                                    PlatformTile(platform.key,platform.label,logos[platform.key],cellHeight,focusModifier){
                                                        lastSelected=platform.key;selected=platform.key;type="all"
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    // Keep the skyline clear; navigation hints and metadata attribution are not shown here.
                    Spacer(Modifier.height(if(portrait)8.dp else (screenHeight*.12f).coerceIn(18.dp,64.dp)))
                }else{
                    // Compact header: platform identity, back, WAJED branding. No search or filters.
                    Row(
                        Modifier.fillMaxWidth().height(headerHeight),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (portrait) 8.dp else 14.dp)
                    ) {
                        PlatformBackAction(visual, Modifier.focusRequester(first), onClick = ::back)
                        Text(heading, color = Color.White, fontWeight = FontWeight.ExtraBold,
                            fontSize = if (portrait) 19.sp else 25.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        if (!portrait) WajedBrandLockup(compact = true, wordmarkWidth = 90.dp)
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(
                        Brush.horizontalGradient(listOf(Color.Transparent, visual.accent.copy(alpha = .75f), visual.accent.copy(alpha = .18f)))))
                    if(shelves==null)Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){CircularProgressIndicator(color=visual.accent)}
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
                            horizontalArrangement=Arrangement.spacedBy(9.dp),verticalArrangement=Arrangement.spacedBy(14.dp),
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
        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp,Alignment.CenterHorizontally)){
            Icon(icon,label,tint=Color.White,modifier=Modifier.size(21.dp))
            if(showLabel)Text(label,color=Color.White,fontSize=13.sp)
        }
    }
}

// The landing page uses isolated wordmarks rather than the old rectangular poster art.
private data class HubWordmark(val artwork: Int, val width: Float, val accent: Color)
private fun platformHubWordmark(key: String): HubWordmark? = when(key) {
    "shahid" -> HubWordmark(R.drawable.wajed_hub_logo_shahid, .66f, Color(0xFF22F5DA))
    "netflix" -> HubWordmark(R.drawable.wajed_hub_logo_netflix, .65f, Color(0xFFFF1734))
    "watchit" -> HubWordmark(R.drawable.wajed_hub_logo_watchit, .81f, Color(0xFFFFC51B))
    "starz" -> HubWordmark(R.drawable.wajed_hub_logo_starz, .75f, Color(0xFF00DCCA))
    "disney" -> HubWordmark(R.drawable.wajed_hub_logo_disney, .61f, Color(0xFF159BFF))
    "yango" -> HubWordmark(R.drawable.wajed_hub_logo_yango, .60f, Color(0xFFFF18CB))
    else -> null
}

@Composable
private fun PlatformTile(key:String,label:String,path:String?,height:androidx.compose.ui.unit.Dp,modifier:Modifier=Modifier,click:()->Unit){
    var focused by remember{mutableStateOf(false)}
    val wordmark=remember(key){platformHubWordmark(key)}
    val visual=remember(key){platformStyle(key)}
    val accent=wordmark?.accent ?: visual.accent
    val shape=RoundedCornerShape(17.dp)
    Card(onClick=click,modifier=modifier.onFocusChanged{focused=it.isFocused}.fillMaxWidth().height(height)
        .drawBehind{
            if(focused){
                // A soft, external focus halo. It does not change tile size or focus geometry.
                for(i in 4 downTo 1){
                    val spread=(i*2).dp.toPx()
                    drawRoundRect(color=accent.copy(alpha=.025f+i*.003f),
                        topLeft=Offset(-spread,-spread),
                        size=Size(size.width+spread*2,size.height+spread*2),
                        cornerRadius=CornerRadius(17.dp.toPx()+spread),
                        style=Stroke(width=4.dp.toPx()))
                }
            }
        }.semantics{contentDescription=label},
        shape=shape,
        border=BorderStroke(if(focused)2.7.dp else 0.8.dp,accent.copy(alpha=if(focused)1f else .9f)),
        colors=CardDefaults.cardColors(containerColor=visual.base)){
        BoxWithConstraints(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(
                    lerp(visual.base,visual.glow,if(focused).38f else .20f),
                    visual.base,visual.base)))
                .drawBehind{
                    // Small horizontal light beam inside each tile, as in the approved preview.
                    val center=Offset(size.width*.5f,size.height*.87f)
                    val radius=size.width.coerceAtLeast(1f)*.27f
                    scale(scaleX=1f,scaleY=.13f,pivot=center){
                        drawCircle(Brush.radialGradient(
                            colors=listOf(accent.copy(alpha=if(focused).65f else .44f),
                                accent.copy(alpha=.13f),Color.Transparent),
                            center=center,radius=radius),radius=radius,center=center)
                    }
                    val core=radius*.42f
                    scale(scaleX=1f,scaleY=.065f,pivot=center){
                        drawCircle(Brush.radialGradient(
                            colors=listOf(accent.copy(alpha=if(focused).94f else .72f),Color.Transparent),
                            center=center,radius=core),radius=core,center=center)
                    }
                },
            contentAlignment=Alignment.Center){
            val logoSize=(maxHeight*.55f).coerceIn(24.dp,80.dp)
            if(wordmark!=null){
                // Genuine existing wordmark pixels, with the old background removed.
                // Fit, not Crop: preserve logo proportions, including the Disney arc and Shahid dots.
                Image(painterResource(wordmark.artwork),null,
                    Modifier.fillMaxWidth(wordmark.width).fillMaxHeight(if(key=="disney") .72f else .58f)
                        .offset(y=-(maxHeight*.025f)),
                    contentScale=ContentScale.Fit)
            }else Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp),modifier=Modifier.padding(8.dp)){
                PlatformLogo(label,path,Modifier.size(logoSize))
                Text(label,color=Color.White,fontWeight=FontWeight.Bold,fontSize=13.sp,maxLines=2,textAlign=TextAlign.Center,overflow=TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun PlatformBackAction(style: PlatformVisualStyle, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        modifier = modifier.onFocusChanged { focused = it.isFocused }.size(40.dp),
        shape = RoundedCornerShape(50),
        color = if (focused) style.glow else style.base.copy(alpha = .45f),
        border = BorderStroke(if (focused) 2.dp else 1.dp, style.accent.copy(alpha = if (focused) 1f else .7f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.ArrowBack, "رجوع", tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun PlatformPageAction(label: String, style: PlatformVisualStyle, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        modifier = Modifier.onFocusChanged { focused = it.isFocused },
        shape = RoundedCornerShape(9.dp),
        color = if (focused) style.glow else Color.Transparent,
        border = BorderStroke(1.dp, if (focused) style.accent else Color.Transparent)
    ) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Icon(Icons.Rounded.ArrowBack, null, tint = style.accent, modifier = Modifier.size(17.dp))
        }
    }
}

@Composable
private fun PlatformPreviewShelf(title:String,works:List<PlatformShelfCatalogue.Work>,width:Dp,portrait:Boolean,platformKey:String,onAll:()->Unit,onOpen:(PlatformShelfCatalogue.Work)->Unit,firstFocus:FocusRequester?){
    val style = remember(platformKey) { platformStyle(platformKey) }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)){
        Row(Modifier.fillMaxWidth().height(35.dp),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(7.dp)){
            Box(Modifier.width(3.dp).height(20.dp).background(style.accent, RoundedCornerShape(2.dp)))
            Text(title,color=Color.White,fontSize=if(portrait)17.sp else 20.sp,fontWeight=FontWeight.ExtraBold,modifier=Modifier.weight(1f))
            PlatformPageAction("عرض الكل",style,onClick=onAll)
        }
        LazyRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp),contentPadding=PaddingValues(vertical=3.dp)){
            items(works,key={it.key}){work->
                Box(Modifier.width(width).height(width*1.43f+59.dp)){
                    PlatformPoster(work,platformKey,onOpen,if(work.key==works.first().key&&firstFocus!=null)Modifier.focusRequester(firstFocus)else Modifier)
                }
            }
        }
    }
}

/** Lightweight vector accents: one geometry for each platform, drawn over the frame.
 * No new bitmap overlays or network requests are needed for individual posters. */
private fun Modifier.platformFrameCorners(key: String, accent: Color, focused: Boolean) = drawWithContent {
    drawContent()
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return@drawWithContent
    val a = minOf(w, h) * .21f
    val inset = 1.5.dp.toPx()
    val stroke = Stroke(width = (if (focused) 1.8.dp else 1.dp).toPx())
    val pen = accent.copy(alpha = if (focused) .97f else .78f)
    val path = Path()
    // These are physical top-left / bottom-right accents, independent of RTL text direction.
    when (key) {
        "netflix" -> {
            path.moveTo(inset, a); path.lineTo(a, inset)
            path.moveTo(w-a, h-inset); path.lineTo(w-inset, h-a)
        }
        "starz" -> {
            path.moveTo(inset, a*.65f); path.lineTo(a*.65f, inset)
            path.moveTo(inset, a*.95f); path.lineTo(a*.95f, inset)
            path.moveTo(w-a, h-inset); path.lineTo(w-inset, h-a)
        }
        "disney" -> {
            path.moveTo(inset, a); path.quadraticTo(a*.35f, inset, a*1.35f, inset)
            path.moveTo(w-a*.75f, h-inset); path.quadraticTo(w-inset, h-inset, w-inset, h-a*.65f)
        }
        "watchit" -> {
            path.moveTo(inset, a*.9f); path.quadraticTo(inset, inset, a, inset)
            path.moveTo(w-a, h-inset); path.quadraticTo(w-inset, h-inset, w-inset, h-a)
        }
        "yango" -> {
            path.moveTo(inset, a); path.cubicTo(a*.14f, a*.25f, a*.75f, a*.15f, a*1.3f, inset)
            path.moveTo(w-a*1.3f, h-inset); path.cubicTo(w-a*.75f, h-a*.15f, w-a*.14f, h-a*.25f, w-inset, h-a)
        }
        "shahid" -> {
            path.moveTo(inset, a*.8f); path.quadraticTo(a*.18f, a*.12f, a, inset)
            path.moveTo(w-a*1.15f, h-inset); path.quadraticTo(w-a*.12f, h-a*.22f, w-inset, h-a*.8f)
        }
        else -> {}
    }
    drawPath(path, pen, style = stroke)
    if (key == "disney") {
        drawCircle(pen, radius = 1.5.dp.toPx(), center = Offset(a*1.35f, inset+1.dp.toPx()))
    }
}

@Composable
private fun PlatformFrameBrand(platformKey: String, style: PlatformVisualStyle, focused: Boolean) {
    val logo = platformArtwork(platformKey)
    Box(
        Modifier.fillMaxWidth().height(23.dp)
            .background(Brush.horizontalGradient(listOf(style.base, style.glow.copy(alpha=if(focused).85f else .55f), style.base))),
        contentAlignment=Alignment.Center
    ) {
        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(.65.dp)
            .background(Brush.horizontalGradient(listOf(Color.Transparent, style.accent.copy(alpha=.75f), Color.Transparent))))
        // Reuse the installed logos, cropped to a compact center strip. No per-card remote fetch.
        if(logo != null) {
            Image(painterResource(logo),null,
                Modifier.widthIn(max=82.dp).fillMaxWidth(.78f).height(20.dp)
                    .clip(RoundedCornerShape(3.dp)),contentScale=ContentScale.Crop)
        } else if(style.label.isNotBlank()) {
            Text(style.label,color=style.accent,fontWeight=FontWeight.ExtraBold,fontSize=10.sp,maxLines=1,
                overflow=TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PlatformPoster(work:PlatformShelfCatalogue.Work,platformKey:String,onOpen:(PlatformShelfCatalogue.Work)->Unit,modifier:Modifier=Modifier,fixedHeight:Boolean=true){
    var focused by remember { mutableStateOf(false) }
    val item = work.primary
    val style = remember(platformKey) { platformStyle(platformKey) }
    val shape = RoundedCornerShape(10.dp)
    val ratingText = work.rating?.takeIf { it.isFinite() && it > 0.0 && it <= 10.0 }
        ?.let { String.format(java.util.Locale.US, "%.1f", it) }
    Card(
        onClick = { onOpen(work) },
        modifier = (if (fixedHeight) modifier.fillMaxSize() else modifier.fillMaxWidth().aspectRatio(.55f))
            .onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = work.title + (style.label.takeIf { it.isNotBlank() }?.let { "، $it" } ?: "") + (ratingText?.let { "، تقييم TMDB " + it + " من 10" } ?: "") },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal=2.dp,vertical=2.dp)) {
            Column(
                Modifier.fillMaxWidth().weight(1f)
                    .clip(shape)
                    .background(style.base)
                    .border(if(focused)2.5.dp else 1.15.dp,style.accent.copy(alpha=if(focused)1f else .82f),shape)
                    .platformFrameCorners(platformKey,style.accent,focused)
                    .padding(1.5.dp)
            ) {
                Box(Modifier.fillMaxWidth().weight(1f).background(style.base),contentAlignment=Alignment.Center) {
                    Icon(if(item.kind==MediaKind.SERIES)Icons.Rounded.Tv else Icons.Rounded.Movie,null,tint=WajedInk.muted)
                    if(item.posterUrl.isNotBlank()) AsyncImage(item.posterUrl,null,Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
                    if(work.badge!=null) Text("جديد",color=style.badgeInk,fontWeight=FontWeight.Bold,fontSize=9.sp,
                        modifier=Modifier.align(Alignment.TopStart).padding(5.dp)
                            .background(if(platformKey=="netflix")Color(0xFFB50920)else if(platformKey=="yango")Color(0xFFFF86AE)else style.accent,RoundedCornerShape(50))
                            .padding(horizontal=6.dp,vertical=3.dp))
                    ratingText?.let { rating ->
                        Row(Modifier.align(Alignment.BottomEnd).padding(5.dp)
                            .background(Color.Black.copy(alpha=.82f),RoundedCornerShape(50))
                            .padding(horizontal=5.dp,vertical=3.dp),
                            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(3.dp)){
                            Text("★",color=style.accent,fontSize=10.sp,fontWeight=FontWeight.Bold)
                            Text(rating,color=Color.White,fontSize=10.sp,fontWeight=FontWeight.Bold,maxLines=1)
                        }
                    }
                }
                PlatformFrameBrand(platformKey,style,focused)
            }
            Box(Modifier.fillMaxWidth().height(34.dp).padding(horizontal=2.dp),contentAlignment=Alignment.Center){
                Text(work.title,color=Color.White,fontSize=12.sp,lineHeight=15.sp,maxLines=2,
                    overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center,fontWeight=FontWeight.SemiBold)
            }
            Box(Modifier.fillMaxWidth().height(2.dp).padding(horizontal=18.dp)
                .background(if(focused)Brush.horizontalGradient(listOf(Color.Transparent,style.accent,Color.Transparent))
                    else Brush.horizontalGradient(listOf(Color.Transparent,Color.Transparent))))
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

