package com.goldeniptv.player.ui.screens

import com.goldeniptv.player.ui.theme.WajedInk

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldeniptv.player.R
import com.goldeniptv.player.core.enrollment.DeviceEnrollment
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.EncodeHintType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private val ActivationPurple = WajedInk.violet
private val ActivationOrange = WajedInk.amber

@Composable
fun ActivationScreen(onManual: () -> Unit, onBack: (() -> Unit)?, onApproved: (String, String, String) -> Unit, error: String?) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var retry by remember { mutableIntStateOf(0) }
    val reference = remember { DeviceEnrollment.supportReference(context) }
    var code by remember { mutableStateOf(reference) }
    var status by remember { mutableStateOf("تواصل مع الدعم للحصول على بيانات الدخول") }
    val latestApproved by rememberUpdatedState(onApproved)
    LaunchedEffect(retry) {
        if (!DeviceEnrollment.configured) return@LaunchedEffect
        code = reference
        status = "جاري طلب كود التفعيل..."
        try {
            val ticket = DeviceEnrollment.start(context)
            code = ticket.code
            status = "بانتظار التفعيل"
            while (true) {
                delay(5000)
                when (val result = DeviceEnrollment.poll(ticket)) {
                    DeviceEnrollment.Result.Pending -> Unit
                    DeviceEnrollment.Result.Expired -> {
                        status = "انتهت صلاحية الكود. اطلب كوداً جديداً."
                        break
                    }
                    is DeviceEnrollment.Result.Approved -> {
                        status = "جاري التحقق من الاشتراك..."
                        latestApproved(result.username, result.password, result.activationCode)
                        break
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            status = "تعذر الاتصال بخدمة التفعيل. حاول مجدداً أو سجل الدخول يدوياً."
        }
    }
    val link = remember(code) { DeviceEnrollment.supportLink(code) }
    ActivationBackdrop { wide ->
        Column(
            Modifier.fillMaxWidth().widthIn(max = 640.dp).verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!wide) ActivationBrand()
            if (onBack != null) TextButton(onClick = onBack, modifier = Modifier.align(Alignment.End)) { Text("رجوع") }
            Text("فعّل اشتراكك", color = Color.White, fontSize = if (wide) 30.sp else 26.sp, fontWeight = FontWeight.Black)
            Text("أرسل كود جهازك للدعم لبدء المشاهدة", color = WajedInk.muted, textAlign = TextAlign.Center)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    SupportQr(link, Modifier.size(if (wide) 122.dp else 100.dp))
                    Text("امسح للتواصل", color = Color.White, fontSize = 11.sp)
                }
                Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(Color(0xF2191F30))
                    .border(1.dp, WajedInk.line, RoundedCornerShape(18.dp)).padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("كود الجهاز", color = WajedInk.muted, fontSize = 13.sp)
                    Text(code.chunked(if (code.length == 6) 3 else 4).joinToString(" "), color = Color.White,
                        fontWeight = FontWeight.ExtraBold, fontSize = if (code.length <= 6) 30.sp else 19.sp, textAlign = TextAlign.Center)
                    TextButton(onClick = { clipboard.setText(AnnotatedString(code)); Toast.makeText(context, "تم نسخ الكود", Toast.LENGTH_SHORT).show() }) {
                        Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("نسخ الكود")
                    }
                }
            }
            ActivationButton("إرسال الكود عبر واتساب", Color(0xFF16744C)) {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                    .onFailure { Toast.makeText(context, "امسح رمز QR بهاتفك للتواصل", Toast.LENGTH_LONG).show() }
            }
            ActivationButton("لدي بيانات دخول", ActivationOrange, onManual)
            Text(error ?: status, color = if (error != null) Color(0xFFFF9B9F) else ActivationPurple,
                fontSize = 13.sp, textAlign = TextAlign.Center)
            if (DeviceEnrollment.configured) TextButton(onClick = { retry++ }) {
                Icon(Icons.Rounded.Refresh, null); Text("طلب كود جديد")
            }
        }
    }
}

@Composable
internal fun ActivationBrand() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Image(painterResource(R.drawable.wajed_brand_mark), "WAJED PLAY", Modifier.size(54.dp), contentScale = ContentScale.Fit)
        Text("WAJED", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black)
        Text("PLAY", color = ActivationOrange, fontSize = 26.sp, fontWeight = FontWeight.Black)
    }
}
@Composable
private fun ActivationBackdrop(content: @Composable (Boolean) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(WajedInk.canvas)) {
        val wide = maxWidth >= 650.dp && maxWidth > maxHeight
        Image(painterResource(R.drawable.login_wajed_cinema), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(if (wide) Brush.horizontalGradient(listOf(Color(0x220A0510), Color(0xD50D111D), Color(0xF50D111D)))
            else Brush.verticalGradient(listOf(Color(0x990A0510), Color(0xF50D111D)))))
        if (wide) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(Modifier.fillMaxSize().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(0.46f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) { ActivationBrand() }
                    Box(Modifier.weight(0.54f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { content(true) }
                    }
                }
            }
        } else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content(false) }
    }
}
@Composable
internal fun SupportQr(link: String, modifier: Modifier = Modifier) {
    val bitmap = remember(link) {
        val matrix = QRCodeWriter().encode(link, BarcodeFormat.QR_CODE, 380, 380, mapOf(EncodeHintType.MARGIN to 3))
        val pixels = IntArray(matrix.width * matrix.height) { i ->
            if (matrix[i % matrix.width, i / matrix.width]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
        }
        Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
    Image(bitmap, "رمز QR للتواصل مع دعم واجد", modifier.clip(RoundedCornerShape(10.dp)).background(Color.White).padding(4.dp), contentScale = ContentScale.Fit)
}
@Composable
private fun ActivationButton(label: String, color: Color, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .onFocusChanged { focused = it.isFocused }
        .border(if (focused) 3.dp else 0.dp, if (focused) Color.White else Color.Transparent, RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = if (color == ActivationOrange) WajedInk.onAccent else Color.White)) {
        Text(label, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}
