package com.goldeniptv.player.ui.screens

import com.goldeniptv.player.ui.theme.WajedInk

import androidx.compose.foundation.border

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.activity.compose.BackHandler
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldeniptv.player.data.model.UserProfile

private val ProfileGold = WajedInk.amber
private val ProfileGoldBright = WajedInk.focus
private val ProfileMuted = WajedInk.muted

// Preserve the stored IDs (0..11), but replace emoji with clear vector avatars.
private val AvatarOptions = listOf(
    Icons.Rounded.Person, Icons.Rounded.Face, Icons.Rounded.AccountCircle, Icons.Rounded.Computer,
    Icons.Rounded.Work, Icons.Rounded.RocketLaunch, Icons.Rounded.Shield, Icons.Rounded.Pets,
    Icons.Rounded.Star, Icons.Rounded.Favorite, Icons.Rounded.Spa, Icons.Rounded.NightsStay
)

private val AvatarTints = listOf(
    0xFFE9ACFF, 0xFFFFAFDA, 0xFFD7B4FF, 0xFFA8CEFF, 0xFFFFCC83, 0xFFA8F2E5,
    0xFFDAD5FF, 0xFFFFCCAB, 0xFFFFDF91, 0xFFFFB9D6, 0xFFB2E3C4, 0xFFC7CCFF
)

@Composable
private fun PremiumAvatar(icon: ImageVector, tint: Color, size: Dp, focused: Boolean = false) {
    Box(Modifier.size(size).premiumNeon(focused, CircleShape).clip(CircleShape)
        .background(Brush.linearGradient(listOf(Color(0xFFB20AC6), Color(0xFF71128B), Color(0xFF3C104E))))
        .border(1.5.dp, Brush.linearGradient(listOf(Color(0xFFF5B4FF), WajedInk.magenta, Color(0xFF713E8E))), CircleShape),
        contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(size * .65f), tint = tint)
    }
}

@Composable
private fun AvatarGrid(
    selected: Int,
    onSelect: (Int) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        modifier = Modifier.fillMaxWidth().height(180.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        items(AvatarOptions.size) { index ->
            var focused by remember(index) { mutableStateOf(false) }
            Card(
                onClick = { onSelect(index) },
                modifier = Modifier.fillMaxWidth().height(64.dp)
                    .onFocusChanged { focused = it.isFocused },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (selected == index) WajedInk.selected else Color(0xFF202630)
                ),
                border = BorderStroke(
                    when {
                        focused -> 3.dp
                        selected == index -> 2.dp
                        else -> 1.dp
                    },
                    when {
                        focused -> ProfileGoldBright
                        selected == index -> ProfileGold
                        else -> Color(0xFF343B47)
                    }
                )
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    PremiumAvatar(AvatarOptions[index], Color(AvatarTints[index]), 46.dp, focused || selected == index)
                }
            }
        }
    }
}

@Composable
fun ProfilePickerScreen(
    profiles: List<UserProfile>,
    activeProfileId: String,
    isLoading: Boolean,
    loadingMessage: String?,
    error: String?,
    onBack: () -> Unit,
    onSelect: (String) -> Unit,
    onAdd: (String, Int) -> Unit,
    onUpdateAvatar: (String, Int) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showAvatarDialog by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var selectedAvatar by remember { mutableIntStateOf(0) }
    var avatarProfileId by remember { mutableStateOf("") }

    val tv = WajedRemoteMode()
    val initialFocus = remember { FocusRequester() }
    val initialId = profiles.firstOrNull { it.id == activeProfileId }?.id ?: profiles.firstOrNull()?.id
    WajedInitialFocus(initialFocus, tv)
    BackHandler(enabled = !isLoading && !showAddDialog && !showAvatarDialog, onBack = onBack)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        // The parent paints the artwork outside the system/cutout insets.
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            val compact = maxHeight < 460.dp
            val wide = maxWidth >= 500.dp && maxWidth > maxHeight
            val headerHeight = if (wide) (maxHeight * .31f).coerceIn(85.dp, 185.dp) else 125.dp
            val bottomSpace = if (wide) (maxHeight * .145f).coerceIn(25.dp, 100.dp) else 12.dp
            val gutter = if (compact) 8.dp else 16.dp
            Column(Modifier.fillMaxSize().padding(horizontal = if (wide) 18.dp else 12.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(headerHeight), contentAlignment = Alignment.Center) {
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp)) {
                        WajedBrandLockup(compact, wordmarkWidth = (headerHeight * 1.05f).coerceIn(88.dp, if (compact) 142.dp else 200.dp))
                        Text("اختر ملفك الشخصي", color = WajedInk.text, fontSize = if (compact) 24.sp else 34.sp,
                            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                    }
                    val shape = RoundedCornerShape(40.dp)
                    var backFocused by remember { mutableStateOf(false) }
                    Row(Modifier.align(Alignment.TopStart).height(if (compact) 35.dp else 45.dp)
                        .onFocusChanged { backFocused = it.isFocused }.premiumNeon(backFocused, shape).clip(shape)
                        .background(premiumGlass(backFocused)).border(1.dp, premiumRim(backFocused), shape)
                        .clickable(enabled = !isLoading, role = Role.Button, onClick = onBack)
                        .padding(horizontal = if (compact) 9.dp else 16.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Rounded.ArrowBack, null, Modifier.size(17.dp), tint = WajedInk.text)
                        Text("رجوع", color = WajedInk.text, fontSize = if (compact) 13.sp else 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(gutter))
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.TopCenter) {
                    val columns = if (maxWidth < 370.dp) 1 else if (profiles.size <= 1 || maxWidth < 760.dp) 2 else 3
                    val cardHeight = if (wide) (maxHeight - gutter * 2).coerceIn(110.dp, if (compact) 215.dp else 305.dp)
                        else if (compact) 164.dp else 220.dp
                    LazyVerticalGrid(columns = GridCells.Fixed(columns),
                        modifier = Modifier.widthIn(max = if (profiles.size <= 1) 820.dp else 1160.dp).fillMaxSize(),
                        contentPadding = PaddingValues(gutter),
                        horizontalArrangement = Arrangement.spacedBy(gutter),
                        verticalArrangement = Arrangement.spacedBy(gutter)) {
                        items(profiles, key = { it.id }) { profile ->
                            val active = profile.id == activeProfileId
                            val hasCredentials = profile.username.isNotBlank() && profile.password.isNotBlank() && profile.activationCode.isNotBlank()
                            var focused by remember(profile.id) { mutableStateOf(false) }
                            val shape = RoundedCornerShape(if (compact) 19.dp else 26.dp)
                            val avatar = profile.avatarId.coerceIn(0, AvatarOptions.lastIndex)
                            Card(onClick = { if (!isLoading) onSelect(profile.id) },
                                modifier = Modifier.fillMaxWidth().height(cardHeight)
                                    .then(if (profile.id == initialId) Modifier.focusRequester(initialFocus) else Modifier)
                                    .onFocusChanged { focused = it.isFocused }
                                    .premiumNeon(focused, shape).wajedLift(focused, shape, compactMotion = true),
                                shape = shape,
                                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                                border = BorderStroke(if (focused || active) 2.5.dp else 1.dp, premiumRim(focused, active))) {
                                Box(Modifier.fillMaxSize().background(premiumGlass(focused, active)).padding(8.dp)) {
                                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center) {
                                        PremiumAvatar(AvatarOptions[avatar], Color(AvatarTints[avatar]),
                                            (cardHeight * .35f).coerceIn(36.dp, 100.dp), focused)
                                        Spacer(Modifier.height(if (compact) 5.dp else 11.dp))
                                        val name = if (profile.name.equals("Main Profile", ignoreCase = true)) "الملف الرئيسي" else profile.name
                                        Text(name, color = WajedInk.text, fontSize = if (compact) 17.sp else 24.sp,
                                            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1,
                                            overflow = TextOverflow.Ellipsis)
                                        Spacer(Modifier.height(if (compact) 5.dp else 9.dp))
                                        val status = if (active) "الملف الحالي" else if (hasCredentials) "اختيار الملف" else "أكمل بيانات الدخول"
                                        Text(status, color = if (active) WajedInk.amber else ProfileMuted, fontSize = if (compact) 11.sp else 15.sp,
                                            fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 1,
                                            modifier = Modifier.background(Color(0x4D553327), RoundedCornerShape(30.dp))
                                                .border(1.dp, if (active) WajedInk.amber.copy(alpha = .8f) else WajedInk.line, RoundedCornerShape(30.dp))
                                                .padding(horizontal = 12.dp, vertical = 3.dp))
                                    }
                                    IconButton(enabled = !isLoading, onClick = {
                                        avatarProfileId = profile.id
                                        selectedAvatar = avatar
                                        showAvatarDialog = true
                                    }, modifier = Modifier.align(Alignment.TopStart).size(if (compact) 31.dp else 40.dp)) {
                                        Icon(Icons.Rounded.Edit, "تغيير الصورة", Modifier.size(if (compact) 17.dp else 23.dp), tint = WajedInk.violet)
                                    }
                                }
                            }
                        }
                        item(key = "golden-add-profile") {
                            var focused by remember { mutableStateOf(false) }
                            val shape = RoundedCornerShape(if (compact) 19.dp else 26.dp)
                            Card(onClick = {
                                if (!isLoading) { newName = ""; selectedAvatar = 0; showAddDialog = true }
                            }, modifier = Modifier.fillMaxWidth().height(cardHeight)
                                .then(if (initialId == null) Modifier.focusRequester(initialFocus) else Modifier)
                                .onFocusChanged { focused = it.isFocused }.premiumNeon(focused, shape).wajedLift(focused, shape, compactMotion = true),
                                shape = shape, colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                                border = BorderStroke(if (focused) 2.5.dp else 1.dp, premiumRim(focused))) {
                                Column(Modifier.fillMaxSize().background(premiumGlass(focused)).padding(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center) {
                                    PremiumAvatar(Icons.Rounded.Add, WajedInk.violet, (cardHeight * .35f).coerceIn(36.dp, 100.dp), focused)
                                    Spacer(Modifier.height(if (compact) 7.dp else 13.dp))
                                    Text("إضافة ملف شخصي", color = WajedInk.text, fontSize = if (compact) 16.sp else 23.sp,
                                        textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(4.dp))
                                    Text("حساب ومكتبة مستقلة", color = ProfileMuted, fontSize = if (compact) 12.sp else 16.sp,
                                        textAlign = TextAlign.Center, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                if (isLoading) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = ProfileGold, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(loadingMessage ?: "جارٍ تأمين الاتصال بالحساب…", color = WajedInk.text, fontSize = 11.sp)
                }
                if (!error.isNullOrBlank()) Text(error, color = Color(0xFFFF9A9A), maxLines = 2,
                    fontSize = 11.sp, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                Spacer(Modifier.height(bottomSpace))
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = WajedInk.panel,
            title = { Text("إنشاء ملف شخصي", color = WajedInk.text, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        singleLine = true,
                        label = { Text("اسم الملف الشخصي") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ProfileGold,
                            focusedLabelColor = ProfileGold,
                            cursorColor = ProfileGold,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                    Text("اختر الصورة الشخصية", color = ProfileGold)
                    AvatarGrid(selected = selectedAvatar, onSelect = { selectedAvatar = it })
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleanName = newName.trim()
                        if (cleanName.isNotEmpty()) {
                            onAdd(cleanName, selectedAvatar)
                            newName = ""
                            showAddDialog = false
                        }
                    },
                    enabled = newName.isNotBlank()
                ) {
                    Text("إنشاء", color = ProfileGold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("إلغاء", color = Color.LightGray)
                }
            }
        )
    }

    if (showAvatarDialog) {
        AlertDialog(
            onDismissRequest = { showAvatarDialog = false },
            containerColor = WajedInk.panel,
            title = { Text("تغيير الصورة الشخصية", color = WajedInk.text, fontWeight = FontWeight.Bold) },
            text = {
                AvatarGrid(selected = selectedAvatar, onSelect = { selectedAvatar = it })
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateAvatar(avatarProfileId, selectedAvatar)
                    showAvatarDialog = false
                }) {
                    Text("حفظ", color = ProfileGold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAvatarDialog = false }) {
                    Text("إلغاء", color = Color.LightGray)
                }
            }
        )
    }
}
