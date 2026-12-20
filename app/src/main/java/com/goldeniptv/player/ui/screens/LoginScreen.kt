package com.goldeniptv.player.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldeniptv.player.core.enrollment.DeviceEnrollment
import com.goldeniptv.player.ui.theme.WajedInk
import com.goldeniptv.player.ui.presentation.LoginLayoutPolicy

/** Memory-only form data survives the loading route, not process recreation. */
internal class LoginDraft {
    var name by mutableStateOf("")
    var secret by mutableStateOf("")
    var activation by mutableStateOf("")
    fun clear() {
        name = ""; secret = ""; activation = ""
    }
}

@Composable
private fun LoginAction(
    text: String, primary: Boolean, modifier: Modifier = Modifier,
    compact: Boolean = false, icon: ImageVector? = null, tab: Boolean = false, dense: Boolean = false, action: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val brush = if (primary && tab) Brush.horizontalGradient(listOf(WajedInk.selected, Color(0xFF442052)))
        else if (primary) Brush.horizontalGradient(listOf(WajedInk.actionViolet, WajedInk.actionMagenta))
        else Brush.horizontalGradient(listOf(WajedInk.raised, WajedInk.panel))
    Button(
        onClick = action, shape = shape,
        modifier = modifier.height(if (dense) 36.dp else if (compact) 44.dp else 52.dp)
            .onFocusChanged { focused = it.isFocused }
            .clip(shape).background(brush)
            .border(if (focused) 2.dp else 1.dp, if (focused) WajedInk.focus else
                if (primary) WajedInk.violet else WajedInk.line, shape),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.White),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = if (dense) 2.dp else if (compact) 5.dp else 10.dp)
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(if (compact) 16.dp else 20.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, fontSize = if (compact) 13.sp else 16.sp, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, lineHeight = if (compact) 18.sp else 23.sp)
    }
}

@Composable
internal fun LoginScreen(
    draft: LoginDraft, manual: Boolean, onMode: (Boolean) -> Unit, status: String, checkCode: String,
    error: String?, onSaved: () -> Unit, onConnectGolden: (String, String, String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val focus = LocalFocusManager.current
    val tv = WajedRemoteMode()
    val firstFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }
    val packageFocus = remember { FocusRequester() }
    val code = remember { DeviceEnrollment.supportReference(context) }
    val link = remember(code) { DeviceEnrollment.supportLink(code) }
    var reveal by remember { mutableStateOf(false) }
    var local by remember { mutableStateOf<String?>(null) }
    fun submit() {
        local = null
        if (draft.name.isBlank() || draft.secret.isBlank() || draft.activation.isBlank()) {
            local = "أكمل اسم المستخدم وكلمة المرور وكود الباقة"
            return
        }
        reveal = false
        focus.clearFocus()
        onConnectGolden(draft.name.trim(), draft.secret, draft.activation.trim())
    }
    WajedInitialFocus(firstFocus, tv)
    val visibleError = local ?: error
    var dismissedError by remember(visibleError) { mutableStateOf(false) }
    if (visibleError != null && !dismissedError) {
        AlertDialog(onDismissRequest = { dismissedError = true },
            title = { Text("تعذّر إكمال الطلب") },
            text = { Text(visibleError, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { TextButton(onClick = { dismissedError = true }) { Text("حسنًا") } })
    }
    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        BoxWithConstraints(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.Center) {
            val layout = LoginLayoutPolicy.forViewport(maxWidth.value, maxHeight.value, manual, keyboardOpen, tv)
            val compact = layout.compact
            val sideBrand = layout.sideBrand
            val narrowSideBrand = maxWidth < 680.dp
            val showBrand = layout.showBrand
            val showQr = layout.showQr
            val dense = !manual && maxHeight < 265.dp
            val form: @Composable (Modifier) -> Unit = { formModifier ->
                Surface(
                    modifier = formModifier,
                    shape = RoundedCornerShape(if (compact) 16.dp else 24.dp),
                    color = WajedInk.panel,
                    border = androidx.compose.foundation.BorderStroke(1.dp, WajedInk.line)
                ) {
                    // Remote activation is never scrollable. Manual entry can scroll only
                    // when the IME or an unusually short window leaves insufficient space.
                    val manualScroll = layout.manualScroll
                    Column(
                        Modifier.fillMaxWidth()
                            .then(if (manualScroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                            .padding(if (dense) 5.dp else if (compact) 8.dp else 16.dp),
                        verticalArrangement = Arrangement.spacedBy(if (dense) 3.dp else if (compact) 5.dp else 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LoginAction("تفعيل عن بُعد", !manual,
                                Modifier.weight(1f).then(if (!manual) Modifier.focusRequester(firstFocus) else Modifier),
                                compact, tab = true, dense = dense) {
                                if (!tv) focus.clearFocus(); local = null; reveal = false; onMode(false)
                            }
                            LoginAction("دخول يدوي", manual,
                                Modifier.weight(1f).then(if (manual) Modifier.focusRequester(firstFocus) else Modifier),
                                compact, tab = true, dense = dense) {
                                if (!tv) focus.clearFocus(); local = null; onMode(true)
                            }
                        }
                        if (manual) {
                            LoginField(draft.name, { draft.name = it; local = null }, "اسم المستخدم",
                                Icons.Rounded.Person, compact, ImeAction.Next, KeyboardType.Text,
                                VisualTransformation.None, null, KeyboardActions(onNext = { passwordFocus.requestFocus() }))
                            LoginField(draft.secret, { draft.secret = it; local = null }, "كلمة المرور",
                                Icons.Rounded.Lock, compact, ImeAction.Next, KeyboardType.Password,
                                if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
                                {
                                    IconButton(onClick = { reveal = !reveal }, modifier = Modifier.size(if (compact) 32.dp else 40.dp)) {
                                        Icon(if (reveal) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            if (reveal) "إخفاء كلمة المرور" else "إظهار كلمة المرور", tint = WajedInk.muted)
                                    }
                                }, KeyboardActions(onNext = { packageFocus.requestFocus() }), Modifier.focusRequester(passwordFocus))
                            LoginField(draft.activation, { draft.activation = it; local = null }, "كود الباقة",
                                Icons.Rounded.VpnKey, compact, ImeAction.Done, KeyboardType.Text,
                                VisualTransformation.None, null, KeyboardActions(onDone = { dismissedError = false; submit() }),
                                Modifier.focusRequester(packageFocus))
                            LoginAction("تسجيل الدخول", true, Modifier.fillMaxWidth(), compact) {
                                dismissedError = false; submit()
                            }
                        } else {
                            BoxWithConstraints(Modifier.fillMaxWidth()) {
                                if (maxWidth >= 340.dp || (maxWidth >= 260.dp && compact && !showBrand)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        RemoteCodeCard("عنوان الجهاز", code, compact, Modifier.weight(1.9f), dense)
                                        RemoteCodeCard("رمز المطابقة", checkCode.ifBlank { "—" }, compact, Modifier.weight(1f), dense)
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        RemoteCodeCard("عنوان الجهاز", code, compact, Modifier.fillMaxWidth(), dense)
                                        RemoteCodeCard("رمز المطابقة", checkCode.ifBlank { "—" }, compact, Modifier.fillMaxWidth(), dense)
                                    }
                                }
                            }
                            Row(Modifier.fillMaxWidth().heightIn(min = if (dense) 18.dp else if (compact) 22.dp else 28.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center) {
                                Box(Modifier.size(7.dp).background(
                                    if (status.startsWith("متصل")) Color(0xFF70DAA5) else WajedInk.amber, CircleShape))
                                Spacer(Modifier.width(6.dp))
                                Text(status, color = WajedInk.text, fontSize = if (compact) 12.sp else 14.sp,
                                    lineHeight = if (compact) 16.sp else 19.sp,
                                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            if (showQr) SupportQr(link, Modifier.size(92.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                LoginAction("نسخ العنوان", false, Modifier.weight(1f), compact, Icons.Rounded.ContentCopy, dense = dense) {
                                    clipboard.setText(AnnotatedString(code))
                                    Toast.makeText(context, "تم النسخ", Toast.LENGTH_SHORT).show()
                                }
                                LoginAction("واتساب", false, Modifier.weight(1f), compact, Icons.Rounded.Chat, dense = dense) {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                                        .onFailure { Toast.makeText(context, "انسخ العنوان وأرسله للدعم", Toast.LENGTH_LONG).show() }
                                }
                            }
                            LoginAction("فتح آخر قائمة مستلمة", true, Modifier.fillMaxWidth(), compact, dense = dense, action = onSaved)
                        }
                    }
                }
            }
            if (sideBrand) {
                Row(Modifier.widthIn(max = 800.dp).fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    form(Modifier.weight(1f))
                    Box(Modifier.width(if (narrowSideBrand) 146.dp else 210.dp), contentAlignment = Alignment.Center) {
                        WajedBrandLockup(compact = true, wordmarkWidth = if (narrowSideBrand) 140.dp else 190.dp)
                    }
                }
            } else {
                Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 12.dp)) {
                    if (showBrand) WajedBrandLockup(compact, wordmarkWidth = if (compact) 110.dp else 170.dp)
                    form(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun RemoteCodeCard(label: String, value: String, compact: Boolean, modifier: Modifier, dense: Boolean) {
    Column(modifier.height(if (dense) 46.dp else if (compact) 56.dp else 76.dp)
        .background(WajedInk.canvas, RoundedCornerShape(10.dp))
        .border(1.dp, WajedInk.line, RoundedCornerShape(10.dp))
        .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Text(label, color = WajedInk.muted, fontSize = if (compact) 11.sp else 13.sp,
            lineHeight = if (compact) 14.sp else 17.sp, textAlign = TextAlign.Center, maxLines = 1)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val ideal = if (compact) 17f else 22f
                val font = (maxWidth.value / (value.length.coerceAtLeast(1) * .66f)).coerceIn(10f, ideal)
                Text(value, color = WajedInk.amber, modifier = Modifier.fillMaxWidth(),
                    fontSize = font.sp, lineHeight = (font + 5f).sp,
                    fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun LoginField(
    value: String, change: (String) -> Unit, title: String, icon: ImageVector,
    compact: Boolean, ime: ImeAction, keyboard: KeyboardType, transformation: VisualTransformation,
    trailing: (@Composable () -> Unit)?, actions: KeyboardActions, modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    BasicTextField(
        value = value, onValueChange = change, modifier = modifier.fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }.semantics { contentDescription = title },
        singleLine = true, textStyle = TextStyle(color = WajedInk.text, fontSize = if (compact) 14.sp else 17.sp,
            textDirection = TextDirection.Ltr, textAlign = TextAlign.Center),
        cursorBrush = SolidColor(WajedInk.violet), visualTransformation = transformation,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ime, autoCorrectEnabled = false),
        keyboardActions = actions,
        decorationBox = { inner ->
            Row(Modifier.fillMaxWidth().height(if (compact) 46.dp else 60.dp)
                .background(WajedInk.canvas, shape)
                .border(if (focused) 2.dp else 1.dp, if (focused) WajedInk.focus else WajedInk.line, shape)
                .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                val edge = if (compact) 32.dp else 40.dp
                Box(Modifier.size(edge), contentAlignment = Alignment.Center) {
                    Icon(icon, null, Modifier.size(if (compact) 19.dp else 23.dp), tint = WajedInk.violet)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center) {
                    if (value.isNotEmpty()) Text(title, modifier = Modifier.fillMaxWidth(),
                        color = WajedInk.muted, fontSize = 10.sp, lineHeight = 12.sp,
                        textAlign = TextAlign.Center, maxLines = 1)
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        if (value.isEmpty()) Text(title, modifier = Modifier.fillMaxWidth(), color = WajedInk.muted,
                            fontSize = if (compact) 14.sp else 16.sp, textAlign = TextAlign.Center, maxLines = 1)
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { inner() }
                        }
                    }
                }
                Box(Modifier.size(edge), contentAlignment = Alignment.Center) { trailing?.invoke() }
            }
        }
    )
}
