package com.goldeniptv.player.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.vector.ImageVector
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

/** Original WAJED icon: a mosaic of streaming screens, independent of third-party brand marks. */
@Composable
internal fun WajedPlatformsGlyph(modifier: Modifier = Modifier) {
    val colors=listOf(Color(0xFF9B45D5),Color(0xFFDA5BB7),Color(0xFF6655CF),Color(0xFFF9B95C))
    val icons=listOf(Icons.Rounded.PlayArrow,Icons.Rounded.Movie,Icons.Rounded.Tv,Icons.Rounded.PlayArrow)
    Column(modifier,verticalArrangement=Arrangement.spacedBy(3.dp)) {
        repeat(2){ row ->
            Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(3.dp)){
                repeat(2){col ->
                    val i=row*2+col
                    Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(6.dp))
                        .background(Brush.linearGradient(listOf(colors[i],colors[i].copy(alpha=.53f)))),contentAlignment=Alignment.Center){
                        Icon(icons[i],null,Modifier.fillMaxSize(.73f),tint=Color.White)
                    }
                }
            }
        }
    }
}

@Composable
internal fun PlatformsScreen(library: List<MediaItem>, tmdb: TmdbCatalogueState, onOpen: (MediaItem) -> Unit, onBack: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf("all") }
    var query by rememberSaveable { mutableStateOf("") }
    var credits by remember { mutableStateOf(false) }
    val verified = tmdb.verified
    val grouped by produceState<Map<String, List<MediaItem>>?>(null, library, verified) {
        value = withContext(Dispatchers.Default) { PlatformCatalogue.group(library, verified, strict = true) }
    }
    val available by produceState<List<WajedPlatform>>(emptyList(), grouped, verified) {
        value = withContext(Dispatchers.Default) { PlatformCatalogue.availablePlatforms(grouped.orEmpty(),verified) }
    }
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
    val first = remember { FocusRequester() }
    WajedInitialFocus(first, WajedRemoteMode())
    fun back() {
        if(selected.isNotBlank()){selected="";query="";type="all"}else onBack()
    }
    BackHandler(enabled=selected.isNotBlank()){back()}
    if (credits) AlertDialog(onDismissRequest = { credits = false },
        title = { Text("مصادر بيانات المنصات") },
        text = { Text("الإتاحة من JustWatch عبر TMDB في جميع الدول التي تتوفر لها بيانات (أو الدولة المحددة من الإدارة)، ومنصات العرض الأصلية الموثقة للمسلسلات.\nThis product uses the TMDB API but is not endorsed or certified by TMDB.") },
        confirmButton = { TextButton(onClick = { credits = false }) { Text("إغلاق") } })
    val label = when(selected){
        "all" -> "كل المحتوى"
        "unknown" -> "غير مؤكد"
        "" -> "المنصات"
        else -> available.firstOrNull { it.key==selected }?.label ?: PlatformCatalogue.platforms.firstOrNull { it.key==selected }?.label ?: "المنصة"
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        BoxWithConstraints(Modifier.fillMaxSize().background(wajedStageBrush())){
            val portrait=maxWidth<600.dp
            val minTile=if(portrait) 108.dp else 150.dp
            Column(Modifier.fillMaxSize().padding(if(portrait) 12.dp else 18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    IconButton(onClick={back()},modifier=Modifier.focusRequester(first)){Icon(Icons.Rounded.ArrowBack,"رجوع",tint=Color.White)}
                    if(selected.isBlank()) WajedPlatformsGlyph(Modifier.size(34.dp))
                    else if(selected!="all"&&selected!="unknown") PlatformLogo(label,logos[selected],Modifier.size(43.dp))
                    Column(Modifier.weight(1f)){
                        Text(label,color=Color.White,fontWeight=FontWeight.Bold,fontSize=if(portrait) 20.sp else 25.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text(when {
                            tmdb.unavailable -> "آخر النتائج المتحققة فقط"
                            tmdb.syncing -> "يتم تحديث المنصات تلقائياً"
                            tmdb.region=="ALL" -> "جميع الدول المتاحة"
                            tmdb.region.isNotBlank() -> "دولة الإتاحة: ${tmdb.region}"
                            else -> "تصفح منصات مكتبتك"
                        },color=WajedInk.muted,fontSize=12.sp,maxLines=2)
                    }
                    if(tmdb.syncing) CircularProgressIndicator(Modifier.size(17.dp),strokeWidth=2.dp,color=WajedInk.amber)
                    TextButton(onClick={credits=true}){Text("TMDB",fontSize=11.sp)}
                    if(!portrait) WajedBrandLockup(compact=true,wordmarkWidth=75.dp)
                }
                if(selected.isBlank()){
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
                        PlatformChip("كل المحتوى",false){selected="all"}
                        if(grouped?.get("unknown")?.isNotEmpty()==true)PlatformChip("غير مؤكد",false){selected="unknown"}
                    }
                    if(available.isEmpty()){
                        Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){
                            Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)){
                                if(tmdb.syncing || grouped==null)CircularProgressIndicator(color=WajedInk.amber)
                                else WajedPlatformsGlyph(Modifier.size(50.dp))
                                Text(if(tmdb.syncing||grouped==null) "جاري تجهيز منصات مكتبتك" else "لا توجد منصات مؤكدة بعد",color=Color.White,fontWeight=FontWeight.SemiBold)
                                Text("يمكنك مشاهدة مكتبتك من كل المحتوى",color=WajedInk.muted,fontSize=12.sp,textAlign=TextAlign.Center)
                            }
                        }
                    }else LazyVerticalGrid(columns=GridCells.Adaptive(minTile),modifier=Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement=Arrangement.spacedBy(10.dp),verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(bottom=12.dp)){
                        items(available,key={it.key}){ platform ->
                            PlatformTile(platform.label,logos[platform.key],if(portrait) 68.dp else 78.dp){selected=platform.key;type="all";query=""}
                        }
                    }
                }else {
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        listOf("all" to "الكل","movie" to "أفلام","series" to "مسلسلات").forEach { (id,text) -> PlatformChip(text,type==id){type=id} }
                        if(!portrait) OutlinedTextField(query,{query=it.take(180)},Modifier.weight(1f),singleLine=true,
                            placeholder={Text("ابحث بالاسم",maxLines=1)},leadingIcon={Icon(Icons.Rounded.Search,null)})
                    }
                    if(portrait) OutlinedTextField(query,{query=it.take(180)},Modifier.fillMaxWidth(),singleLine=true,
                        placeholder={Text("ابحث بالاسم",maxLines=1)},leadingIcon={Icon(Icons.Rounded.Search,null)})
                    if(selected=="unknown")Text("أعمال قيد الفحص أو لا تتوفر لها منصة مؤكدة.",color=WajedInk.muted,fontSize=12.sp)
                    val results=filtered
                    if(results==null)Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){CircularProgressIndicator(color=WajedInk.amber)}
                    else if(results.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){Text("لا يوجد محتوى مطابق",color=WajedInk.muted)}
                    else LazyVerticalGrid(columns=GridCells.Adaptive(if(portrait) 105.dp else 120.dp),modifier=Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                        items(results,key={"${it.sourceKey}:${it.kind}:${it.id}"}){item ->
                            var focused by remember { mutableStateOf(false) }
                            Card(onClick={onOpen(item)},modifier=Modifier.onFocusChanged{focused=it.isFocused},
                                shape=RoundedCornerShape(12.dp),border=BorderStroke(if(focused) 3.dp else 1.dp,if(focused)WajedInk.amber else Color(0xFF493652)),
                                colors=CardDefaults.cardColors(containerColor=Color(0xFF21162B))){
                                Box(Modifier.fillMaxWidth().aspectRatio(.70f).background(Color(0xFF302038)),contentAlignment=Alignment.Center){
                                    Icon(if(item.kind==MediaKind.SERIES)Icons.Rounded.Tv else Icons.Rounded.Movie,null,tint=WajedInk.muted)
                                    if(item.posterUrl.isNotBlank())AsyncImage(item.posterUrl,item.title,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
                                }
                                Text(item.title,color=Color.White,fontSize=12.sp,maxLines=3,modifier=Modifier.fillMaxWidth().padding(8.dp),fontWeight=FontWeight.SemiBold)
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
private fun PlatformTile(label:String,path:String?,logoSize:androidx.compose.ui.unit.Dp,click:()->Unit){
    var focused by remember{mutableStateOf(false)}
    Card(onClick=click,modifier=Modifier.onFocusChanged{focused=it.isFocused}.fillMaxWidth(),shape=RoundedCornerShape(15.dp),
        border=BorderStroke(if(focused)3.dp else 1.dp,if(focused)WajedInk.amber else Color(0xFF493652)),
        colors=CardDefaults.cardColors(containerColor=Color(0xFF21162B))){
        Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(if(focused)Color(0xFF55315D) else Color(0xFF30203C),Color(0xFF1B1126)))).padding(12.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){
            PlatformLogo(label,path,Modifier.size(logoSize))
            Text(label,color=Color.White,fontWeight=FontWeight.SemiBold,fontSize=13.sp,maxLines=2,
                textAlign=TextAlign.Center,overflow=TextOverflow.Ellipsis,modifier=Modifier.heightIn(min=32.dp))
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
