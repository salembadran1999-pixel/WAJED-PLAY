package com.goldeniptv.player.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldeniptv.player.ui.presentation.LoginRoute
import com.goldeniptv.player.ui.presentation.LoginLayoutPolicy
import com.goldeniptv.player.ui.theme.WajedInk

@Composable
internal fun LoginChoiceScreen(error: String?, onDismissError: () -> Unit, onChoose: (LoginRoute) -> Unit) {
    if (error != null) {
        AlertDialog(onDismissRequest = onDismissError,
            title = { Text("تعذّر إكمال الطلب") },
            text = { Text(error, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { TextButton(onClick = onDismissError) { Text("حسنًا") } })
    }
    val tv = WajedRemoteMode()
    val remoteFocus = remember { FocusRequester() }
    WajedInitialFocus(remoteFocus, remember { tv })
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val layout = LoginLayoutPolicy.forViewport(maxWidth.value, maxHeight.value, false, false, tv)
            val compact = layout.compact
            val stacked = maxWidth < 360.dp
            val tileHeight = if (compact) (maxHeight * .34f).coerceIn(96.dp, 144.dp)
                else (maxHeight * .34f).coerceIn(150.dp, 218.dp)
            val gap = if (compact) 10.dp else 18.dp
            Column(
                Modifier.widthIn(max = if (tv) 820.dp else 700.dp).fillMaxWidth()
                    .verticalScroll(rememberScrollState(), enabled = stacked || maxHeight < 260.dp)
                    .heightIn(min = maxHeight).padding(horizontal = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Top
            ) {
                LoginEntryHeader(layout, "اختر طريقة الدخول")

                if (stacked) {
                    LoginChoiceTile("تفعيل عن بُعد", Icons.Rounded.LiveTv, Icons.Rounded.Wifi,
                        Modifier.fillMaxWidth().focusRequester(remoteFocus), tileHeight, compact) { onChoose(LoginRoute.REMOTE) }
                    Spacer(Modifier.height(gap))
                    LoginChoiceTile("دخول يدوي", Icons.Rounded.Person, Icons.Rounded.VpnKey,
                        Modifier.fillMaxWidth(), tileHeight, compact) { onChoose(LoginRoute.MANUAL) }
                } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    LoginChoiceTile("تفعيل عن بُعد", Icons.Rounded.LiveTv, Icons.Rounded.Wifi,
                        Modifier.weight(1f).focusRequester(remoteFocus), tileHeight, compact) { onChoose(LoginRoute.REMOTE) }
                    LoginChoiceTile("دخول يدوي", Icons.Rounded.Person, Icons.Rounded.VpnKey,
                        Modifier.weight(1f), tileHeight, compact) { onChoose(LoginRoute.MANUAL) }
                }
            }
        }
    }
}

@Composable
private fun LoginChoiceTile(
    label: String, mainIcon: ImageVector, detailIcon: ImageVector, modifier: Modifier,
    height: Dp, compact: Boolean, onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(if (compact) 18.dp else 26.dp)
    val iconSize = if (compact) 51.dp else 78.dp
    val glow by animateColorAsState(if (focused) WajedInk.magenta else WajedInk.violet,
        tween(150), label = "entry-icon-glow")
    val rim by animateColorAsState(if (focused) WajedInk.focus else WajedInk.magenta.copy(alpha = .62f),
        tween(150), label = "entry-card-rim")
    val halo by animateDpAsState(if (focused) 10.dp else 0.dp, tween(150), label = "entry-card-halo")
    val centre by animateColorAsState(if (focused) Color(0xEA50216C) else Color(0xC0351849),
        tween(150), label = "entry-card-fill")
    Column(
        modifier.height(height).onFocusChanged { focused = it.isFocused }
            .shadow(halo, shape, clip = false, ambientColor = WajedInk.magenta, spotColor = WajedInk.magenta)
            .clip(shape)
            .background(Brush.radialGradient(listOf(centre, Color(0xD91B0D29))))
            .border(if (focused) 2.dp else 1.dp, rim, shape)
            .clickable(role = Role.Button, onClick = onClick).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.size(iconSize), contentAlignment = Alignment.Center) {
            Box(Modifier.matchParentSize().background(
                Brush.radialGradient(listOf(glow.copy(alpha = if (focused) .38f else .17f), glow.copy(alpha = .04f))),
                CircleShape).border(if (focused) 2.dp else 1.dp, glow.copy(alpha = .78f), CircleShape))
            Icon(mainIcon, null, Modifier.size(iconSize * .64f), tint = if (focused) Color.White else WajedInk.violet)
            Box(Modifier.align(Alignment.BottomEnd).size(iconSize * .44f)
                .background(Color(0xFF251336), CircleShape)
                .border(1.dp, WajedInk.magenta, CircleShape), contentAlignment = Alignment.Center) {
                Icon(detailIcon, null, Modifier.size(iconSize * .27f), tint = WajedInk.amber)
            }
        }
        Spacer(Modifier.height(if (compact) 7.dp else 15.dp))
        Text(label, color = WajedInk.text, textAlign = TextAlign.Center,
            fontSize = if (compact) 17.sp else 26.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
    }
}
