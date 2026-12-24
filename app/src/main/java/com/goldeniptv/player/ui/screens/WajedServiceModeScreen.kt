package com.goldeniptv.player.ui.screens

import android.app.Activity
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.goldeniptv.player.R
import com.goldeniptv.player.notifications.PanelServiceStatus
import kotlinx.coroutines.delay
import java.util.Locale

/** Full-screen application gate, using the selected owner-approved 16:9 composition. */
@Composable
internal fun WajedServiceModeScreen(status: PanelServiceStatus, checking: Boolean, onRetry: () -> Unit, onExit: () -> Unit) {
    val remote = WajedRemoteMode()
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val view = LocalView.current
    val immersive = remote || configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    LaunchedEffect(immersive, view) {
        (context as? Activity)?.window?.let { window ->
            val controller = WindowInsetsControllerCompat(window, view)
            if (immersive) {
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    BackHandler(onBack = onExit)
    val update = status.mode == "update"
    val accent = if (update) Color(0xFFD645FF) else Color(0xFFFFCD46)
    val secondAccent = if (update) Color(0xFF19D6F6) else Color(0xFFBD791C)
    val title = if (update) "جاري تحديث التطبيق" else "التطبيق تحت الصيانة"
    val message = status.message.ifBlank {
        if (update) "نعمل على تجهيز التحديث، يرجى المحاولة لاحقاً" else "نعمل على تحسين تجربتكم، سنعود قريباً"
    }
    var remaining by remember(status) { mutableLongStateOf(status.remainingSeconds()) }
    LaunchedEffect(status) {
        while (true) {
            remaining = status.remainingSeconds()
            delay(500L)
        }
    }
    val focus = remember { FocusRequester() }
    WajedInitialFocus(focus, remote)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF100414))) {
            val wide = maxWidth >= 560.dp && maxWidth > maxHeight * 1.18f
            val h = maxHeight
            val w = maxWidth
            // Existing WAJED skyline artwork, darkened behind the actual interactive controls.
            Image(painterResource(R.drawable.wajed_premium_home_backdrop), null,
                Modifier.matchParentSize(), contentScale = ContentScale.Crop, alignment = Alignment.BottomCenter)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                0f to Color.Black.copy(alpha=.28f), .82f to Color.Black.copy(alpha=.53f), 1f to Color.Black.copy(alpha=.12f))))
            if (wide) {
                val pad = (w*.048f).coerceIn(16.dp,60.dp)
                val header = (h*.19f).coerceIn(44.dp,100.dp)
                val footer = (h*.105f).coerceIn(16.dp,70.dp)
                Column(Modifier.fillMaxSize().padding(horizontal=pad, vertical=6.dp)) {
                    Box(Modifier.fillMaxWidth().height(header), contentAlignment=Alignment.CenterEnd) {
                        WajedBrandLockup(compact = true, wordmarkWidth = (w*.15f).coerceIn(78.dp,160.dp))
                    }
                    Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment=Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.spacedBy((w*.022f).coerceIn(8.dp,28.dp))) {
                        Box(Modifier.weight(.43f).fillMaxHeight(), contentAlignment=Alignment.Center) {
                            ServiceModeArtwork(update,
                                Modifier.fillMaxSize(.94f))
                        }
                        Box(Modifier.weight(.57f).fillMaxHeight(), contentAlignment=Alignment.Center) {
                            ServiceModeDetails(title,message, remaining, checking, accent, secondAccent, focus,
                                (h.value/390f).coerceIn(.68f,1.28f), onRetry)
                        }
                    }
                    Spacer(Modifier.height(footer))
                }
            } else {
                Column(Modifier.fillMaxSize().then(if(immersive) Modifier else Modifier.windowInsetsPadding(WindowInsets.safeDrawing))
                    .verticalScroll(rememberScrollState()).padding(horizontal=20.dp, vertical=10.dp),
                    horizontalAlignment=Alignment.CenterHorizontally, verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Spacer(Modifier.height((h*.025f).coerceAtMost(20.dp)))
                    WajedBrandLockup(compact = true, wordmarkWidth = (w*.38f).coerceIn(86.dp,150.dp))
                    ServiceModeArtwork(update,Modifier.size((w*.65f).coerceIn(120.dp,260.dp)))
                    ServiceModeDetails(title,message,remaining,checking,accent,secondAccent,focus,
                        (w.value/370f).coerceIn(.72f,1.12f),onRetry)
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun ServiceModeArtwork(update:Boolean, modifier:Modifier) {
    BoxWithConstraints(modifier,contentAlignment=Alignment.Center) {
        val side=minOf(maxWidth,maxHeight)
        Image(painterResource(if(update) R.drawable.wajed_update_art else R.drawable.wajed_maintenance_art),
            null,Modifier.size(side),contentScale=ContentScale.Fit)
    }
}

@Composable
private fun ServiceModeDetails(title:String,message:String,remaining:Long,checking:Boolean,
    accent:Color,secondAccent:Color,focus:FocusRequester,scale:Float,onRetry:()->Unit) {
    var focused by remember { mutableStateOf(false) }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(Modifier.fillMaxWidth().padding(horizontal=2.dp),horizontalAlignment=Alignment.CenterHorizontally,
            verticalArrangement=Arrangement.spacedBy((6*scale).dp)) {
            Box(Modifier.width((45*scale).dp).height(2.dp).background(
                Brush.horizontalGradient(listOf(Color.Transparent,accent,Color.Transparent))))
            Text(title,color=Color.White,fontWeight=FontWeight.ExtraBold,fontSize=(30*scale).sp,
                lineHeight=(35*scale).sp,textAlign=TextAlign.Center,maxLines=2)
            Text(message,color=Color(0xFFF0DCEF),fontSize=(14*scale).sp,lineHeight=(18*scale).sp,
                textAlign=TextAlign.Center,maxLines=3,overflow=TextOverflow.Ellipsis)
            Spacer(Modifier.height((3*scale).dp))
            Text(if (remaining>0L) "الوقت المتبقي" else "جارٍ التحقق من انتهاء الوضع",
                color=accent,fontWeight=FontWeight.Bold,fontSize=(13*scale).sp,textAlign=TextAlign.Center)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(horizontalArrangement=Arrangement.spacedBy((6*scale).dp),verticalAlignment=Alignment.CenterVertically) {
                    TimerTile(remaining/3600L,"ساعة",accent,secondAccent,scale)
                    Text(":",color=accent,fontWeight=FontWeight.ExtraBold,fontSize=(26*scale).sp)
                    TimerTile((remaining/60L)%60L,"دقيقة",accent,secondAccent,scale)
                    Text(":",color=accent,fontWeight=FontWeight.ExtraBold,fontSize=(26*scale).sp)
                    TimerTile(remaining%60L,"ثانية",accent,secondAccent,scale)
                }
            }
            Spacer(Modifier.height((3*scale).dp))
            val shape=RoundedCornerShape(50)
            Surface(onClick=onRetry, modifier=Modifier.focusRequester(focus).onFocusChanged { focused=it.isFocused }
                .heightIn(min=(37*scale).dp),shape=shape,
                color=if(focused) Color(0xFF382040) else Color(0xFF120817),
                border=BorderStroke(if(focused) 2.5.dp else 1.4.dp,accent)) {
                Row(Modifier.padding(horizontal=(22*scale).dp,vertical=(7*scale).dp),
                    horizontalArrangement=Arrangement.spacedBy((8*scale).dp),verticalAlignment=Alignment.CenterVertically) {
                    Text(if(checking) "جارٍ التحقق…" else "إعادة المحاولة",color=Color.White,fontWeight=FontWeight.Bold,fontSize=(14*scale).sp)
                    Icon(Icons.Rounded.Refresh,null,tint=accent,modifier=Modifier.size((23*scale).dp))
                }
            }
        }
    }
}

@Composable
private fun TimerTile(value:Long,label:String,accent:Color,secondAccent:Color,scale:Float) {
    val shape=RoundedCornerShape((11*scale).dp)
    Column(Modifier.width((74*scale).dp).height((57*scale).dp)
        .background(Brush.verticalGradient(listOf(accent.copy(alpha=.12f),Color(0xFF100817))),shape)
        .border(BorderStroke(1.1.dp,Brush.verticalGradient(listOf(accent,secondAccent.copy(alpha=.65f)))),shape),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
        Text(String.format(Locale.ROOT,"%02d",value),color=Color.White,fontFamily=FontFamily.Monospace,
            fontWeight=FontWeight.Bold,fontSize=(25*scale).sp,lineHeight=(27*scale).sp,maxLines=1)
        Text(label,color=accent,fontWeight=FontWeight.SemiBold,fontSize=(11*scale).sp,maxLines=1)
    }
}
