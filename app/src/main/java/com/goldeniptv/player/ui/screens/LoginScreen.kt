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
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldeniptv.player.core.enrollment.DeviceEnrollment
import com.goldeniptv.player.ui.theme.WajedInk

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
    compact: Boolean = false, icon: ImageVector? = null, tab: Boolean = false, action: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val brush = if (primary && tab) Brush.horizontalGradient(listOf(WajedInk.selected, Color(0xFF442052)))
        else if (primary) Brush.horizontalGradient(listOf(WajedInk.actionViolet, WajedInk.actionMagenta))
        else Brush.horizontalGradient(listOf(WajedInk.raised, WajedInk.panel))
    Button(
        onClick = action, shape = shape,
        modifier = modifier.heightIn(min = if (compact) 42.dp else 52.dp)
            .onFocusChanged { focused = it.isFocused }
            .clip(shape).background(brush)
            .border(if (focused) 2.dp else 1.dp, if (focused) WajedInk.focus else
                if (primary) WajedInk.violet else WajedInk.line, shape),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.White),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = if (compact) 5.dp else 10.dp)
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(if (compact) 16.dp else 20.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, fontSize = if (compact) 13.sp else 16.sp, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center, lineHeight = if (compact) 18.sp else 23.sp)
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
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        BoxWithConstraints(Modifier.fillMaxSize().imePadding(),
            contentAlignment = Alignment.Center) {
            val compact = maxHeight < 440.dp
            val cramped = maxHeight < 260.dp
            val wide = maxWidth >= 580.dp
            val showQr = tv && wide && maxHeight >= 560.dp
            Column(
                Modifier.widthIn(max = if (wide) 520.dp else 420.dp).fillMaxWidth()
                    .fillMaxHeight().padding(horizontal = if (compact) 10.dp else 20.dp,
                        vertical = if (compact) 6.dp else 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 16.dp, Alignment.CenterVertically)
            ) {
                if (!cramped) WajedBrandLockup(compact)
                Surface(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                    shape = RoundedCornerShape(if (compact) 16.dp else 24.dp),
                    color = WajedInk.panel,
                    border = androidx.compose.foundation.BorderStroke(1.dp, WajedInk.line)
                ) {
                    Column(Modifier.fillMaxWidth().padding(if (compact) 8.dp else 20.dp),
                        verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LoginAction("تفعيل عن بُعد", !manual,
                                Modifier.weight(1f).then(if (!manual) Modifier.focusRequester(firstFocus) else Modifier),
                                compact, tab = true) {
                                if (!tv) focus.clearFocus(); local = null; reveal = false; onMode(false)
                            }
                            LoginAction("دخول يدوي", manual,
                                Modifier.weight(1f).then(if (manual) Modifier.focusRequester(firstFocus) else Modifier),
                                compact, tab = true) {
                                if (!tv) focus.clearFocus(); local = null; onMode(true)
                            }
                        }
                        // Header and footer remain visible; only the fields scroll when necessary.
                        key(manual) {
                            Column(Modifier.weight(1f, fill = false).fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                if (manual) {
                                    LoginField(draft.name, { draft.name = it; local = null }, "اسم المستخدم",
                                        Icons.Rounded.Person, compact, ImeAction.Next, KeyboardType.Text,
                                        VisualTransformation.None, null, KeyboardActions(onNext = { passwordFocus.requestFocus() }))
                                    LoginField(draft.secret, { draft.secret = it; local = null }, "كلمة المرور",
                                        Icons.Rounded.Lock, compact, ImeAction.Next, KeyboardType.Password,
                                        if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
                                        {
                                            IconButton(onClick = { reveal = !reveal }, modifier = Modifier.size(if (compact) 36.dp else 44.dp)) {
                                                Icon(if (reveal) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                    if (reveal) "إخفاء كلمة المرور" else "إظهار كلمة المرور", tint = WajedInk.muted)
                                            }
                                        }, KeyboardActions(onNext = { packageFocus.requestFocus() }), Modifier.focusRequester(passwordFocus))
                                    LoginField(draft.activation, { draft.activation = it; local = null }, "كود الباقة",
                                        Icons.Rounded.VpnKey, compact, ImeAction.Done, KeyboardType.Text,
                                        VisualTransformation.None, null, KeyboardActions(onDone = { submit() }),
                                        Modifier.focusRequester(packageFocus))
                                } else {
                                    Text("عنوان الجهاز", color = WajedInk.muted, fontSize = if (compact) 12.sp else 16.sp)
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(code, Modifier.fillMaxWidth()
                                            .background(WajedInk.canvas, RoundedCornerShape(12.dp))
                                            .border(1.dp, WajedInk.line, RoundedCornerShape(12.dp))
                                            .padding(if (compact) 7.dp else 14.dp),
                                            color = WajedInk.amber, fontSize = if (compact) 20.sp else 27.sp,
                                            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1)
                                    }
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("رمز المطابقة", color = WajedInk.muted, fontSize = if (compact) 12.sp else 15.sp)
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Text(checkCode.ifBlank { "—" }, color = WajedInk.amber,
                                                fontWeight = FontWeight.SemiBold, fontSize = if (compact) 14.sp else 17.sp,
                                                modifier = Modifier.background(WajedInk.canvas, RoundedCornerShape(7.dp))
                                                    .padding(horizontal = 9.dp, vertical = 3.dp))
                                        }
                                    }
                                    if (error == null) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Box(Modifier.size(8.dp).background(
                                                if (status.startsWith("متصل")) Color(0xFF70DAA5) else WajedInk.amber, CircleShape))
                                            Text(status, color = WajedInk.text, fontSize = if (compact) 12.sp else 14.sp,
                                                textAlign = TextAlign.Center)
                                        }
                                    }
                                    if (showQr) SupportQr(link, Modifier.size(92.dp))
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        LoginAction("نسخ العنوان", false, Modifier.weight(1f), compact, Icons.Rounded.ContentCopy) {
                                            clipboard.setText(AnnotatedString(code))
                                            Toast.makeText(context, "تم النسخ", Toast.LENGTH_SHORT).show()
                                        }
                                        LoginAction("واتساب", false, Modifier.weight(1f), compact, Icons.Rounded.Chat) {
                                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                                                .onFailure { Toast.makeText(context, "انسخ العنوان وأرسله للدعم", Toast.LENGTH_LONG).show() }
                                        }
                                    }
                                }
                                (local ?: error)?.takeIf { it.isNotBlank() }?.let {
                                    Text(it, color = MaterialTheme.colorScheme.error,
                                        textAlign = TextAlign.Center, fontSize = if (compact) 12.sp else 14.sp)
                                }
                            }
                        }
                        if (manual) LoginAction("تسجيل الدخول", true, Modifier.fillMaxWidth(), compact, action = ::submit)
                        else LoginAction("فتح آخر قائمة مستلمة", true, Modifier.fillMaxWidth(), compact, action = onSaved)
                    }
                }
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
            textDirection = TextDirection.Ltr, textAlign = TextAlign.Left),
        cursorBrush = SolidColor(WajedInk.violet), visualTransformation = transformation,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ime, autoCorrectEnabled = false),
        keyboardActions = actions,
        decorationBox = { inner ->
            Row(Modifier.fillMaxWidth().heightIn(min = if (compact) 44.dp else 62.dp)
                .background(WajedInk.canvas, shape)
                .border(if (focused) 2.dp else 1.dp, if (focused) WajedInk.focus else WajedInk.line, shape)
                .padding(horizontal = 10.dp, vertical = if (compact) 3.dp else 7.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, null, Modifier.size(if (compact) 19.dp else 23.dp), tint = WajedInk.violet)
                Column(Modifier.weight(1f)) {
                    if (value.isNotEmpty()) Text(title, color = WajedInk.muted, fontSize = 10.sp, lineHeight = 12.sp)
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) Text(title, color = WajedInk.muted, fontSize = if (compact) 14.sp else 16.sp)
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) { inner() }
                        }
                    }
                }
                trailing?.invoke()
            }
        }
    )
}
