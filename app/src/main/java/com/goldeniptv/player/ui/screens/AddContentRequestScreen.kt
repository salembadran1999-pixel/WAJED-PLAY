package com.goldeniptv.player.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import coil.compose.AsyncImage
import com.goldeniptv.player.data.model.MediaItem

@Composable
fun AddContentRequestScreen(
    items: List<MediaItem>,
    onBack: () -> Unit,
    onPlayExisting: (MediaItem) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var countryCode by remember { mutableStateOf("+20") }
    var imageUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var message by remember { mutableStateOf("") }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        imageUri = it
    }
    val match = remember(title, items) {
        if (title.trim().length < 2) null else items.firstOrNull {
            it.title.contains(title.trim(), ignoreCase = true)
        }
    }

    Column(
        Modifier.fillMaxSize().background(Color(0xFF08090D)).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("طلبات الإضافة", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            TextButton(onClick = onBack) { Text("رجوع", color = Color(0xFFD65BFF)) }
        }
        Text("ابحث عن الفيلم أو المسلسل أولاً داخل اشتراكك قبل إرسال طلب جديد.", color = Color(0xFFB9BFCA), fontSize = 13.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedTextField(
                    value = title, onValueChange = { title = it; message = "" },
                    modifier = Modifier.fillMaxWidth(), label = { Text("اسم الفيلم أو المسلسل") },
                    singleLine = true
                )
                if (match != null) {
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF173326))) {
                        Column(Modifier.padding(12.dp)) {
                            Text("هذا المحتوى موجود بالفعل في اشتراكك", color = Color(0xFF7CE0A5), fontWeight = FontWeight.Bold)
                            Text(match.title, color = Color.White)
                            TextButton(onClick = { onPlayExisting(match) }) { Text("تشغيل المحتوى") }
                        }
                    }
                } else if (title.trim().length >= 2) {
                    Text("لم يتم العثور عليه في المكتبة الحالية. يمكنك متابعة بيانات الطلب.", color = Color(0xFFFFD98B), fontSize = 12.sp)
                }
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("الاسم الكامل") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = countryCode, onValueChange = { countryCode = it.filter { c -> c.isDigit() || c == '+' }.take(5) }, modifier = Modifier.width(105.dp), label = { Text("مفتاح الدولة") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it.filter(Char::isDigit).take(15) }, modifier = Modifier.weight(1f), label = { Text("رقم واتساب") }, singleLine = true)
                }
                Text("اختيار الدولة تلقائياً يحتاج خدمة تحديد الدولة أو تهيئة الموقع؛ يمكنك تعديل مفتاح الدولة يدوياً حالياً.", color = Color(0xFF9297A2), fontSize = 11.sp)
            }
            Column(Modifier.weight(0.85f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Card(
                    modifier = Modifier.fillMaxWidth().height(210.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF191D27))
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (imageUri != null) {
                            AsyncImage(model = imageUri, contentDescription = "صورة المحتوى", modifier = Modifier.fillMaxSize())
                        } else {
                            Text("صورة الفيلم أو المسلسل مطلوبة", color = Color(0xFFB9BFCA))
                        }
                    }
                }
                Button(onClick = { imagePicker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (imageUri == null) "اختيار صورة *" else "تغيير الصورة")
                }
                Text("الصورة إلزامية لإرسال الطلب.", color = Color(0xFFFFD98B), fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = {
                        message = when {
                            match != null -> "المحتوى موجود بالفعل؛ شغّله من النتيجة أعلاه."
                            title.isBlank() || fullName.isBlank() || phone.isBlank() || imageUri == null ->
                                "أكمل الاسم ورقم واتساب واختر صورة إلزامية."
                            else -> "اكتملت البيانات محلياً. إرسال الطلب يتطلب ربط واجهة API الخاصة بموقع طلبات الإضافة."
                        }
                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = true
                ) { Text("مراجعة الطلب") }
            }
        }
        if (message.isNotBlank()) Text(message, color = Color(0xFFFFD98B), fontSize = 12.sp)
        Text("الربط مع موقع طلبات الإضافة غير مفعّل بعد؛ هذه الشاشة تجهّز التحقق والبيانات ولا ترسلها إلى الخادم.", color = Color(0xFF777F8D), fontSize = 11.sp)
    }
}
