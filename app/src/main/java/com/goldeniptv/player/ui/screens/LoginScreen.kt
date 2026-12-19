package com.goldeniptv.player.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldeniptv.player.R
import com.goldeniptv.player.core.enrollment.DeviceEnrollment
import com.goldeniptv.player.ui.theme.WajedInk

@Composable
private fun Choice(text: String, chosen: Boolean, modifier: Modifier, action: () -> Unit) {
    var focus by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Button(onClick = action, shape = shape,
        modifier = modifier.height(44.dp).onFocusChanged { focus = it.isFocused }
            .border(if (focus) 2.dp else 1.dp, if (focus) WajedInk.focus else WajedInk.line, shape),
        contentPadding = PaddingValues(horizontal = 3.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (chosen) WajedInk.violet else WajedInk.panel,
            contentColor = if (chosen) WajedInk.onAccent else WajedInk.text)) {
        Text(text, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun LoginScreen(
    manual: Boolean, onMode: (Boolean) -> Unit, status: String, checkCode: String,
    isLoading: Boolean, error: String?, onSaved: () -> Unit,
    onConnectGolden: (String,String,String) -> Unit,
    onSource: (String,String,String,String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val focus = LocalFocusManager.current
    val code = remember { DeviceEnrollment.supportReference(context) }
    val link = remember(code) { DeviceEnrollment.supportLink(code) }
    var mode by remember { mutableStateOf(0) }
    var name by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var activation by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var step by remember { mutableIntStateOf(0) }
    var local by remember { mutableStateOf<String?>(null) }
    fun submit() {
        focus.clearFocus()
        if (isLoading) return
        local = null
        when {
            mode == 0 && (name.isBlank() || secret.isBlank() || activation.isBlank()) -> local = "أكمل بيانات الاشتراك"
            mode == 0 -> onConnectGolden(name.trim(),secret,activation.trim())
            url.isBlank() -> local = "أدخل رابط المصدر"
            else -> onSource(if (mode == 1) "xtream" else "m3u",url.trim(),name,secret)
        }
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        BoxWithConstraints(Modifier.fillMaxSize().background(wajedStageBrush()).imePadding().padding(10.dp),
            contentAlignment = Alignment.Center) {
            val wide = maxWidth >= 630.dp && maxHeight >= 275.dp
            val tight = maxHeight < 380.dp
            val paged = manual && maxHeight < 360.dp
            val tiny = manual && maxHeight < 205.dp
            val room = maxHeight
            val showLogo = !tight && (wide || maxHeight > 495.dp)
            if (isLoading) {
                CircularProgressIndicator()
                return@BoxWithConstraints
            }
            Row(Modifier.widthIn(max = 920.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (wide) {
                    Column(Modifier.weight(.38f), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Image(painterResource(R.drawable.wajed_brand_mark), "واجد", Modifier.size(if (tight) 54.dp else 84.dp))
                        Text("WAJED PLAY", color = WajedInk.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        if (!manual && room >= 300.dp) SupportQr(link, Modifier.size(if (tight) 98.dp else 132.dp))
                        Text(if (manual) "اختار طريقة تسجيل الدخول" else "تواصل مع الدعم لتفعيل جهازك",
                            color = WajedInk.muted, fontSize = 13.sp, textAlign = TextAlign.Center)
                    }
                }
                Column(Modifier.weight(.62f).widthIn(max = 530.dp),
                    verticalArrangement = Arrangement.spacedBy(if (tight) 4.dp else 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    if (!wide && showLogo) {
                        Image(painterResource(R.drawable.wajed_brand_mark), "واجد", Modifier.size(66.dp))
                        Text("WAJED PLAY", color = WajedInk.text, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    }
                    if (!tiny) Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Choice("تفعيل عن بُعد",!manual,Modifier.weight(1f)) { focus.clearFocus(); local=null; onMode(false) }
                        Choice("دخول يدوي",manual,Modifier.weight(1f)) { local=null; onMode(true) }
                    }
                    if (!manual) {
                        if (room >= 300.dp) Text("عنوان واجد للجهاز",color=WajedInk.muted,fontSize=14.sp)
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(code,Modifier.fillMaxWidth().background(WajedInk.panel,RoundedCornerShape(14.dp))
                                .padding(vertical=if (tight) 5.dp else 14.dp),color=WajedInk.amber,
                                fontSize=if (tight || !wide) 21.sp else 28.sp,fontWeight=FontWeight.Bold,
                                maxLines=1,textAlign=TextAlign.Center)
                        }
                        Text("رمز المطابقة  ${checkCode.ifBlank { "—" }}",fontSize=13.sp,color=WajedInk.muted)
                        Text(error ?: status, color=if(error!=null) MaterialTheme.colorScheme.error else WajedInk.violet,
                            textAlign=TextAlign.Center,fontSize=13.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
                        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                            Choice("نسخ العنوان",false,Modifier.weight(1f)) {
                                clipboard.setText(AnnotatedString(code))
                                Toast.makeText(context,"تم النسخ",Toast.LENGTH_SHORT).show()
                            }
                            Choice("واتساب",false,Modifier.weight(1f)) {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(link))) }
                                    .onFailure { Toast.makeText(context,"انسخ العنوان وأرسله للدعم",Toast.LENGTH_LONG).show() }
                            }
                        }
                        if (room >= 280.dp) TextButton(onClick=onSaved) { Text("فتح آخر قائمة مستلمة") }
                    } else {
                        if (!tiny) Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                            listOf("واجد","Xtream","M3U").forEachIndexed { index, label ->
                                Choice(label, mode==index, Modifier.weight(1f)) {
                                    if (mode != index) {
                                        mode=index; step=0; local=null; name=""; secret=""; activation=""; url=""
                                        onMode(true)
                                    }
                                }
                            }
                        }
                        val fields = when(mode) {
                            0 -> listOf(0,1,2)
                            1 -> listOf(3,0,1)
                            else -> listOf(3)
                        }
                        val onlineStep = step.coerceIn(fields.indices)
                        val visible = if (paged) listOf(fields[onlineStep]) else fields
                        val next = paged && onlineStep < fields.lastIndex &&
                            !(mode==1 && url.contains("username=") && url.contains("password="))
                        val advance = { if (next) { step=onlineStep+1; local=null } else submit() }
                        Column(verticalArrangement=Arrangement.spacedBy(5.dp)) {
                            visible.forEach { index ->
                                val label = when(index) {
                                    0 -> "اسم المستخدم"
                                    1 -> "كلمة المرور"
                                    2 -> "كود تفعيل واجد"
                                    else -> if(mode==1) "السيرفر أو رابط get.php" else "رابط M3U أو M3U8"
                                }
                                val hidden = index==1 || index==2
                                val value = when(index) { 0 -> name; 1 -> secret; 2 -> activation; else -> url }
                                OutlinedTextField(value=value, onValueChange={ v ->
                                    local=null
                                    when(index) { 0 -> name=v; 1 -> secret=v; 2 -> activation=v; else -> url=v }
                                }, modifier=Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused && !paged) step=fields.indexOf(index) }, singleLine=true,
                                    placeholder={ Text(label,fontSize=14.sp) },
                                    textStyle=TextStyle(fontSize=16.sp, textDirection=androidx.compose.ui.text.style.TextDirection.Ltr),
                                    shape=RoundedCornerShape(12.dp),
                                    visualTransformation=if(hidden) PasswordVisualTransformation() else VisualTransformation.None,
                                    keyboardOptions=KeyboardOptions(
                                        keyboardType=if(hidden) KeyboardType.Password else if(index==3) KeyboardType.Uri else KeyboardType.Text,
                                        imeAction=if(!paged && index!=fields.last()) ImeAction.Next else ImeAction.Done),
                                    keyboardActions=KeyboardActions(onDone={ advance() }))
                            }
                        }
                        val problem = local ?: error
                        if (!problem.isNullOrBlank() && room >= 160.dp)
                            Text(problem,color=MaterialTheme.colorScheme.error,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                            if (paged && onlineStep>0) Choice("السابق",false,Modifier.weight(1f)) { step=onlineStep-1 }
                            Choice(if(next) "التالي" else "تسجيل الدخول",true,Modifier.weight(2f),advance)
                        }
                    }
                }
            }
        }
    }
}
