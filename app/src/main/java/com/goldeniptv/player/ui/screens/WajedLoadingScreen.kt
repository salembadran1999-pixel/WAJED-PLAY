package com.goldeniptv.player.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import com.goldeniptv.player.R

private val WajedBackground = Color(0xFF08040D)
private val WajedPurple = Color(0xFFB52CFF)
private val WajedPink = Color(0xFFE45BFF)
private val WajedMuted = Color(0xFFB8ACBF)

@Composable
fun WajedLoadingScreen(message: String?) {
    val validateMessage = stringResource(R.string.golden_loading_validate)
    val backupMessage = stringResource(R.string.golden_loading_backup)

    val isValidating = message == validateMessage
    val isTryingBackup = message == backupMessage
    val stage = if (isValidating || isTryingBackup) 0 else 1
    val progressTarget = if (stage == 0) 0.30f else 0.70f
    val progress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = tween(700, easing = FastOutSlowInEasing),
        label = "wajed-loading-progress"
    )

    val ambient = rememberInfiniteTransition(label = "wajed-loading-glow")
    val glowAlpha by ambient.animateFloat(
        initialValue = 0.12f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wajed-loading-glow-alpha"
    )
    val rotation by ambient.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(9000, easing = FastOutSlowInEasing)
        ),
        label = "wajed-loading-ring-rotation"
    )

    val statusTitle = when {
        isTryingBackup -> "جارٍ تأمين اتصال بديل"
        isValidating -> "فحص الاتصال والتحقق من الاشتراك"
        else -> "جارٍ تحميل مكتبتك"
    }
    val statusDescription = when {
        isTryingBackup -> "نبحث عن سيرفر متاح لإكمال الاتصال"
        isValidating -> "نتحقق من بيانات الاشتراك والاتصال"
        else -> "نجهّز القنوات والأفلام والمسلسلات"
    }
    val stageLabel = if (stage == 0) "المرحلة 1 من 3" else "المرحلة 2 من 3"

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(WajedBackground)
    ) {
        val wide = maxWidth >= 700.dp && maxWidth > maxHeight

        // Soft purple ambient lighting; no decorative content competes with the status.
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(if (wide) 460.dp else 300.dp)
                .alpha(glowAlpha)
                .background(
                    Brush.radialGradient(
                        colors = listOf(WajedPurple, Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .size(if (wide) 380.dp else 240.dp)
                .alpha(glowAlpha * 0.55f)
                .background(
                    Brush.radialGradient(
                        colors = listOf(WajedPink, Color.Transparent)
                    )
                )
        )

        if (wide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp, vertical = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(36.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LoadingStatusPanel(
                    modifier = Modifier.weight(1.08f),
                    title = statusTitle,
                    description = statusDescription,
                    stageLabel = stageLabel,
                    progress = progress,
                    isTryingBackup = isTryingBackup
                )
                LoadingBrand(
                    modifier = Modifier
                        .weight(0.92f)
                        .fillMaxHeight(),
                    glowAlpha = glowAlpha,
                    rotation = rotation
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                LoadingBrand(
                    modifier = Modifier.fillMaxWidth(),
                    glowAlpha = glowAlpha,
                    rotation = rotation
                )
                Spacer(Modifier.height(28.dp))
                LoadingStatusPanel(
                    modifier = Modifier.fillMaxWidth(),
                    title = statusTitle,
                    description = statusDescription,
                    stageLabel = stageLabel,
                    progress = progress,
                    isTryingBackup = isTryingBackup
                )
            }
        }
    }
}

@Composable
private fun LoadingBrand(
    modifier: Modifier,
    glowAlpha: Float,
    rotation: Float
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(116.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(glowAlpha + 0.35f)
                    .background(
                        Brush.radialGradient(
                            listOf(WajedPurple, Color.Transparent)
                        ),
                        CircleShape
                    )
            )
            Box(
                modifier = Modifier
                    .size(108.dp)
                    .rotate(rotation)
                    .border(
                        width = 1.5.dp,
                        brush = Brush.sweepGradient(
                            listOf(
                                WajedPink,
                                Color.Transparent,
                                WajedPurple,
                                Color.Transparent,
                                WajedPink
                            )
                        ),
                        shape = CircleShape
                    )
            )
            Image(
                painter = painterResource(R.drawable.wajed_brand_mark),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
            )
        }

        Spacer(Modifier.height(18.dp))
        Text(
            text = "واجد بلاي",
            color = Color.White,
            fontSize = 36.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = "مع واجد كل شيء واجد",
            color = WajedPink,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun LoadingStatusPanel(
    modifier: Modifier,
    title: String,
    description: String,
    stageLabel: String,
    progress: Float,
    isTryingBackup: Boolean
) {
    val panelShape = RoundedCornerShape(25.dp)

    Column(
        modifier = modifier
            .clip(panelShape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xE9160D1D),
                        Color(0xE90D0913)
                    )
                )
            )
            .border(
                width = 1.dp,
                color = WajedPurple.copy(alpha = 0.58f),
                shape = panelShape
            )
            .padding(horizontal = 22.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "حالة الاتصال",
            color = Color.White,
            fontSize = 23.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(20.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF281432))
                .border(
                    width = 1.dp,
                    color = WajedPink.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(18.dp)
                )
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(25.dp),
                color = WajedPink,
                trackColor = Color(0xFF55305F),
                strokeWidth = 3.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = description,
                    color = WajedMuted,
                    fontSize = 12.sp,
                    textAlign = TextAlign.End
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stageLabel,
                color = WajedPink,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = if (isTryingBackup) "إعادة الاتصال" else "يرجى الانتظار",
                color = WajedMuted,
                fontSize = 11.sp
            )
        }

        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(CircleShape),
            color = WajedPink,
            trackColor = Color(0xFF382441)
        )
    }
}
