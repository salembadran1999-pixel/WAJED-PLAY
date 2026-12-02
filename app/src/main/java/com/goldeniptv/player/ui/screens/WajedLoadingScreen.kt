package com.goldeniptv.player.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldeniptv.player.R

private val WajedPurple = Color(0xFFB52CFF)
private val WajedPink = Color(0xFFE45BFF)
private val WajedOrange = Color(0xFFFF8A00)
private val WajedSurface = Color(0xFF100B18)

@Composable
fun WajedLoadingScreen(message: String?) {
    val validateMessage = stringResource(R.string.golden_loading_validate)
    val catalogueMessage = stringResource(R.string.golden_loading_catalogue)
    val backupMessage = stringResource(R.string.golden_loading_backup)
    val isValidating = message == validateMessage
    val isTryingBackup = message == backupMessage
    val stage = if (isValidating || isTryingBackup) 0 else 1
    // Progress represents completed workflow stages, never estimated download bytes.
    val progressTarget = if (stage == 0) 0.28f else 0.68f
    val progress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = tween(650, easing = FastOutSlowInEasing),
        label = "setup-progress"
    )

    val ambient = rememberInfiniteTransition(label = "wajed-ambient")
    val glowAlpha by ambient.animateFloat(
        initialValue = 0.10f,
        targetValue = 0.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambient-glow-alpha"
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = maxWidth >= 700.dp
        val backgroundRes = when {
            maxWidth >= 900.dp -> R.drawable.login_vip_backdrop_wide
            wide -> R.drawable.login_vip_backdrop
            else -> R.drawable.login_cinematic_bg
        }
        // Reuse the exact login/profile artwork already shipped with the app.
        Image(
            painter = painterResource(backgroundRes),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.linearGradient(
                    listOf(
                        Color(0xE605020B),
                        Color(0xA90B0314),
                        Color(0xD905020B)
                    )
                )
            )
        )
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .size(360.dp)
                .background(
                    Brush.radialGradient(
                        listOf(WajedPurple.copy(alpha = glowAlpha), Color.Transparent)
                    )
                )
        )
        if (wide) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LoadingBrandPanel(
                    modifier = Modifier.weight(1.15f).fillMaxHeight(),
                    progress = progress,
                    stage = stage,
                    message = message,
                    isTryingBackup = isTryingBackup
                )
                LoadingSteps(
                    modifier = Modifier.weight(0.85f),
                    stage = stage,
                    isTryingBackup = isTryingBackup
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                LoadingBrandPanel(
                    modifier = Modifier.fillMaxWidth(),
                    progress = progress,
                    stage = stage,
                    message = message,
                    isTryingBackup = isTryingBackup
                )
                Spacer(Modifier.height(26.dp))
                LoadingSteps(
                    modifier = Modifier.fillMaxWidth(),
                    stage = stage,
                    isTryingBackup = isTryingBackup
                )
            }
        }
    }
}

@Composable
private fun LoadingBrandPanel(
    modifier: Modifier,
    progress: Float,
    stage: Int,
    message: String?,
    isTryingBackup: Boolean
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(R.drawable.wajed_brand_mark),
            contentDescription = stringResource(R.string.app_name),
            modifier = Modifier.size(104.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "واجد بلاي",
            color = Color.White,
            fontSize = 34.sp,
            fontWeight = FontWeight.Black
        )
        Text(
            text = "مع واجد كل شيء واجد",
            color = WajedPink,
            fontSize = 13.sp,
            letterSpacing = 1.sp
        )
        Spacer(Modifier.height(26.dp))
        Box(
            modifier = Modifier
                .size(116.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFF542078), Color(0xFF160B24), Color.Transparent)))
                .border(1.dp, WajedPurple.copy(alpha = 0.75f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(82.dp),
                color = WajedPink,
                trackColor = Color(0xFF392044),
                strokeWidth = 5.dp
            )
            Image(
                painter = painterResource(R.drawable.wajed_brand_mark),
                contentDescription = null,
                modifier = Modifier.size(50.dp)
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = if (isTryingBackup) "جارٍ اختيار أفضل سيرفر بديل" else "جاري تجهيز مكتبتك...",
            color = Color.White,
            fontSize = 23.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message.orEmpty().ifBlank { "نجهّز القنوات والأفلام والمسلسلات لتبدأ المشاهدة" },
            color = Color(0xFFBDB4C7),
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(22.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.weight(1f).height(9.dp).clip(CircleShape),
                color = WajedPurple,
                trackColor = Color(0xFF382044)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = if (stage == 0) "1 / 3" else "2 / 3",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            FeatureTag(Icons.Rounded.CloudDownload, "تحميل متوازي")
            FeatureTag(Icons.Rounded.Tune, "تهيئة ذكية")
            FeatureTag(Icons.Rounded.Movie, "مكتبتك")
        }
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(30.dp))
                .background(Color(0xFF171020))
                .border(1.dp, WajedPurple.copy(alpha = 0.7f), RoundedCornerShape(30.dp))
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("سيتم الدخول تلقائيًا بعد اكتمال التجهيز", color = Color.White, fontSize = 11.sp)
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF19D66B)))
        }
    }
}

@Composable
private fun FeatureTag(icon: ImageVector, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.material3.Icon(icon, contentDescription = null, tint = WajedPink, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, color = Color(0xFFD6C9DF), fontSize = 9.sp)
    }
}

@Composable
private fun LoadingSteps(modifier: Modifier, stage: Int, isTryingBackup: Boolean) {
    val steps = listOf(
        Triple(Icons.Rounded.Dns, "فحص الهوست والتحقق من الاشتراك", 0),
        Triple(Icons.Rounded.CloudDownload, "تحميل التصنيفات والقنوات والأفلام والمسلسلات بالتوازي", 1),
        Triple(Icons.Rounded.CheckCircle, "الدخول التلقائي إلى واجد بلاي", 2)
    )
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(WajedSurface.copy(alpha = 0.76f))
            .border(1.2.dp, WajedPink.copy(alpha = 0.62f), RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("حالة الاتصال", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        steps.forEach { (icon, label, index) ->
            val completed = if (isTryingBackup) index == 0 else index < stage
            val active = index == stage && !isTryingBackup
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(15.dp))
                    .background(if (active) Color(0xCC35164B) else Color(0x9917131D))
                    .border(1.dp, if (active) WajedPink.copy(alpha = 0.95f) else Color(0x6633263D), RoundedCornerShape(15.dp))
                    .padding(horizontal = 12.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (completed) {
                    androidx.compose.material3.Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF18D66B), modifier = Modifier.size(22.dp))
                } else if (active) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = WajedPink, strokeWidth = 2.dp)
                } else {
                    androidx.compose.material3.Icon(icon, contentDescription = null, tint = Color(0xFF9C6CB2), modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    label,
                    color = if (completed || active) Color.White else Color(0xFF93899B),
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
        Text(
            if (isTryingBackup) "يتم التحويل تلقائيًا إلى سيرفر آخر دون إدخال البيانات مرة أخرى" else "يتم تحميل بيانات المكتبة بالتوازي، ثم فتح الصفحة الرئيسية تلقائيًا",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 10.sp,
            lineHeight = 16.sp
        )
    }
}
