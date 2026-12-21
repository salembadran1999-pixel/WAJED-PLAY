package com.goldeniptv.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.goldeniptv.player.R
import com.goldeniptv.player.ui.theme.WajedInk

private val playlistAvatars = listOf(
    R.drawable.playlist_avatar_00, R.drawable.playlist_avatar_01, R.drawable.playlist_avatar_02,
    R.drawable.playlist_avatar_03, R.drawable.playlist_avatar_04, R.drawable.playlist_avatar_05,
    R.drawable.playlist_avatar_06, R.drawable.playlist_avatar_07, R.drawable.playlist_avatar_08,
    R.drawable.playlist_avatar_09, R.drawable.playlist_avatar_10, R.drawable.playlist_avatar_11
)

internal fun playlistDisplayName(name: String): String =
    if (name.equals("Main Profile", ignoreCase = true)) "القائمة الرئيسية" else name

@Composable
internal fun PlaylistAvatar(index: Int, size: Dp, selected: Boolean = false) {
    Image(
        painter = painterResource(playlistAvatars.getOrElse(index) { playlistAvatars[0] }),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(size).clip(CircleShape)
            .border(if (selected) 2.dp else 1.dp,
                if (selected) WajedInk.amber else WajedInk.violet, CircleShape)
    )
}

/** Shared by the entry chooser and the signed-in lists screen. Stored IDs remain unchanged. */
@Composable
internal fun PlaylistEditorDialog(
    initialName: String = "",
    initialAvatar: Int = 0,
    editing: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (String, Int) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var avatar by remember(initialAvatar) { mutableIntStateOf(initialAvatar.coerceIn(0, playlistAvatars.lastIndex)) }
    val config = LocalConfiguration.current
    val wide = config.screenWidthDp >= 500 && config.screenWidthDp > config.screenHeightDp
    val tv = WajedRemoteMode()
    val initialFocus = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val compact = maxHeight < 430.dp
                val columns = if (wide && maxWidth >= 420.dp) 6 else 4
                val tileHeight = if (compact) 48.dp else 58.dp
                val shape = RoundedCornerShape(20.dp)
                Surface(
                    modifier = Modifier.widthIn(max = if (wide) 500.dp else 360.dp)
                        .fillMaxWidth(.94f).heightIn(max = (maxHeight - 12.dp).coerceAtLeast(140.dp)),
                    color = Color(0xFF181025), shape = shape,
                    border = BorderStroke(1.dp, WajedInk.violet)
                ) {
                    Column(Modifier.padding(if (compact) 10.dp else 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (editing) "تعديل قائمة التشغيل" else "إنشاء قائمة تشغيل",
                            color = WajedInk.text, fontSize = if (compact) 18.sp else 21.sp,
                            fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                        // The full grid normally fits. Scroll only if the keyboard or an unusually
                        // short display reduces the available space; actions stay visible.
                        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(value = name, onValueChange = { name = it.take(60) },
                                singleLine = true, modifier = Modifier.fillMaxWidth(),
                                label = { Text("اسم قائمة التشغيل") },
                                textStyle = TextStyle(textAlign = TextAlign.Center, fontSize = 15.sp, color = Color.White),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = WajedInk.amber, focusedLabelColor = WajedInk.amber,
                                    cursorColor = WajedInk.amber))
                            Text("اختر صورة القائمة", color = WajedInk.muted, fontSize = 12.sp)
                            for (start in playlistAvatars.indices step columns) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    for (offset in 0 until columns) {
                                        val index = start + offset
                                        if (index >= playlistAvatars.size) {
                                            Spacer(Modifier.weight(1f))
                                        } else {
                                            var focused by remember(index) { mutableStateOf(false) }
                                            val selected = avatar == index
                                            Card(onClick = { avatar = index },
                                                modifier = Modifier.weight(1f).height(tileHeight)
                                                    .then(if (index == initialAvatar.coerceIn(0, 11)) Modifier.focusRequester(initialFocus) else Modifier)
                                                    .onFocusChanged { focused = it.isFocused },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = CardDefaults.cardColors(containerColor = if (selected || focused) Color(0xFF432553) else Color(0xFF21182D)),
                                                border = BorderStroke(if (selected || focused) 2.dp else 1.dp,
                                                    if (selected || focused) WajedInk.amber else WajedInk.line)) {
                                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                    PlaylistAvatar(index, tileHeight - 8.dp, selected || focused)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onSave(name.trim(), avatar) }, enabled = name.isNotBlank(),
                                modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(
                                    containerColor = WajedInk.actionViolet, contentColor = Color.White)) {
                                Text(if (editing) "حفظ" else "إنشاء")
                            }
                            OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("إلغاء", color = Color.White) }
                        }
                    }
                }
            }
            WajedInitialFocus(initialFocus, tv)
        }
    }
}
