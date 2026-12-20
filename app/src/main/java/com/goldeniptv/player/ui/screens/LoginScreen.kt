package com.goldeniptv.player.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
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
import com.goldeniptv.player.R
import com.goldeniptv.player.core.enrollment.DeviceEnrollment
import com.goldeniptv.player.ui.theme.WajedInk

@Composable
private fun LoginAction(
    text: String,
    primary: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    action: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Button(
        onClick = action,
        enabled = enabled,
        shape = shape,
        modifier = modifier.heightIn(min = 50.dp).onFocusChanged { focused = it.isFocused }
            .border(if (focused) 3.dp else 1.dp, if (focused) WajedInk.focus else WajedInk.line, shape),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) WajedInk.violet else WajedInk.raised,
            contentColor = if (primary) WajedInk.onAccent else WajedInk.text
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Text(text, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun LoginBrand(compact: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Image(painterResource(R.drawable.wajed_brand_mark), "واجد", Modifier.size(if (compact) 48.dp else 86.dp))
        Text("WAJED PLAY", color = WajedInk.text, fontSize = if (compact) 20.sp else 28.sp,
            fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun LoginScreen(
    manual: Boolean, onMode: (Boolean) -> Unit, status: String, checkCode: String,
    isLoading: Boolean, error: String?, loadingMessage: String?, onSaved: () -> Unit,
    onConnectGolden: (String, String, String) -> Unit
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
    var name by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var activation by remember { mutableStateOf("") }
    var reveal by remember { mutableStateOf(false) }
    var local by remember { mutableStateOf<String?>(null) }
    fun submit() {
        if (isLoading) return
        local = null
        if (name.isBlank() || secret.isBlank() || activation.isBlank()) {
            local = "أكمل اسم المستخدم وكلمة المرور وكود الباقة"
            return
        }
        reveal = false
        focus.clearFocus()
        onConnectGolden(name.trim(), secret, activation.trim())
    }
    WajedInitialFocus(firstFocus, tv && !isLoading)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        BoxWithConstraints(
            Modifier.fillMaxSize().background(wajedStageBrush()).imePadding().padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            val wide = maxWidth >= 660.dp && maxHeight >= 250.dp
            val compact = maxHeight < 440.dp
            Row(
                Modifier.widthIn(max = 980.dp).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                if (wide) {
                    Column(Modifier.weight(0.38f), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        LoginBrand(compact)
                        if (!manual && !compact) SupportQr(link, Modifier.size(144.dp))
                        Text(if (manual) "سجّل الدخول بكود الباقة" else "أرسل عنوان الجهاز للدعم لتفعيل قائمتك",
                            color = WajedInk.muted, textAlign = TextAlign.Center)
                    }
                }
                Surface(
                    modifier = Modifier.weight(0.62f),
                    shape = RoundedCornerShape(22.dp),
                    color = WajedInk.panel,
                    border = androidx.compose.foundation.BorderStroke(1.dp, WajedInk.line)
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(if (compact) 12.dp else 22.dp),
                        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 13.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (!wide) LoginBrand(compact)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LoginAction("تفعيل عن بُعد", !manual, Modifier.weight(1f).focusRequester(firstFocus), !isLoading) {
                                focus.clearFocus(); local = null; reveal = false; onMode(false)
                            }
                            LoginAction("دخول يدوي", manual, Modifier.weight(1f), !isLoading) {
                                local = null; onMode(true)
                            }
                        }
                        if (manual) {
                            Text("تسجيل الدخول", style = MaterialTheme.typography.titleLarge, color = WajedInk.text)
                            LoginField(name, { name = it; local = null }, "اسم المستخدم", !isLoading,
                                ImeAction.Next, KeyboardType.Text, VisualTransformation.None, null,
                                KeyboardActions(onNext = { passwordFocus.requestFocus() }))
                            LoginField(secret, { secret = it; local = null }, "كلمة المرور", !isLoading,
                                ImeAction.Next, KeyboardType.Password,
                                if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
                                {
                                    IconButton(onClick = { reveal = !reveal }, enabled = !isLoading) {
                                        Icon(if (reveal) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            if (reveal) "إخفاء كلمة المرور" else "إظهار كلمة المرور")
                                    }
                                },
                                KeyboardActions(onNext = { packageFocus.requestFocus() }), Modifier.focusRequester(passwordFocus))
                            LoginField(activation, { activation = it; local = null }, "كود الباقة", !isLoading,
                                ImeAction.Done, KeyboardType.Text, VisualTransformation.None, null,
                                KeyboardActions(onDone = { submit() }), Modifier.focusRequester(packageFocus))
                            LoginAction(if (isLoading) "جارٍ تسجيل الدخول…" else "تسجيل الدخول",
                                true, Modifier.fillMaxWidth(), !isLoading, ::submit)
                        } else {
                            Text("عنوان الجهاز", style = MaterialTheme.typography.titleMedium, color = WajedInk.muted)
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(code, Modifier.fillMaxWidth().background(WajedInk.canvas, RoundedCornerShape(14.dp))
                                    .padding(12.dp), color = WajedInk.amber,
                                    fontSize = if (compact) 21.sp else 27.sp, fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center)
                            }
                            Text("رمز المطابقة  ${checkCode.ifBlank { "—" }}", color = WajedInk.muted)
                            if (!isLoading && error == null) Text(status, color = WajedInk.violet, textAlign = TextAlign.Center)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                LoginAction("نسخ العنوان", false, Modifier.weight(1f)) {
                                    clipboard.setText(AnnotatedString(code))
                                    Toast.makeText(context, "تم النسخ", Toast.LENGTH_SHORT).show()
                                }
                                LoginAction("واتساب", false, Modifier.weight(1f)) {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                                        .onFailure { Toast.makeText(context, "انسخ العنوان وأرسله للدعم", Toast.LENGTH_LONG).show() }
                                }
                            }
                            TextButton(onClick = onSaved, enabled = !isLoading) { Text("فتح آخر قائمة مستلمة") }
                        }
                        if (isLoading) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                            Text(loadingMessage ?: "جارٍ الاتصال…", color = WajedInk.muted, textAlign = TextAlign.Center)
                        } else (local ?: error)?.takeIf { it.isNotBlank() }?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoginField(
    value: String, change: (String) -> Unit, title: String, enabled: Boolean,
    ime: ImeAction, keyboard: KeyboardType, transformation: VisualTransformation,
    trailing: (@Composable () -> Unit)?, actions: KeyboardActions, modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value, onValueChange = change, label = { Text(title) },
        enabled = enabled, modifier = modifier.fillMaxWidth(), singleLine = true,
        shape = RoundedCornerShape(12.dp), trailingIcon = trailing,
        textStyle = TextStyle(fontSize = 16.sp, textDirection = TextDirection.Ltr),
        visualTransformation = transformation,
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = WajedInk.focus,
            focusedLabelColor = WajedInk.focus, unfocusedBorderColor = WajedInk.line),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ime, autoCorrectEnabled = false),
        keyboardActions = actions
    )
}
