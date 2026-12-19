package com.goldeniptv.player.ui.screens

import com.goldeniptv.player.ui.theme.WajedInk

import androidx.compose.foundation.border

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldeniptv.player.R
import com.goldeniptv.player.data.model.UserProfile

private val ProfileGold = WajedInk.violet
private val ProfileGoldBright = WajedInk.violet
private val ProfileCard = Color(0xED191F30)
private val ProfileMuted = WajedInk.muted

private val AvatarOptions = listOf(
    "👨", "👩", "🧔", "👨‍💻",
    "👩‍💻", "🧑‍🚀", "🥷", "🦁",
    "🐯", "🦊", "🐼", "🐺"
)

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
                    Text(AvatarOptions[index], fontSize = 29.sp)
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
    onSelect: (String) -> Unit,
    onAdd: (String, Int) -> Unit,
    onUpdateAvatar: (String, Int) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showAvatarDialog by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var selectedAvatar by remember { mutableIntStateOf(0) }
    var avatarProfileId by remember { mutableStateOf("") }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(Modifier.fillMaxSize().background(Color(0xFF070A10))) {
            Image(
                painter = painterResource(R.drawable.profile_cinematic_backdrop),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to Color(0x79050910),
                        0.48f to Color(0xB8080C14),
                        1f to Color(0xE9080A10)
                    )
                )
            )
            Box(
                Modifier.align(Alignment.TopStart).size(310.dp).background(
                    Brush.radialGradient(
                        listOf(Color(0x36E4BE68), Color(0x12E4BE68), Color.Transparent)
                    ),
                    CircleShape
                )
            )
            Box(
                Modifier.align(Alignment.BottomEnd).size(280.dp).background(
                    Brush.radialGradient(
                        listOf(Color(0x156762AD), Color.Transparent),
                        radius = 420f
                    ),
                    CircleShape
                )
            )

            Column(
                Modifier.fillMaxSize().padding(horizontal = 30.dp, vertical = 20.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(R.drawable.wajed_brand_mark),
                        contentDescription = "WAJED PLAY",
                        modifier = Modifier.size(54.dp).clip(RoundedCornerShape(13.dp))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            stringResource(R.string.app_name),
                            color = ProfileGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.1.sp
                        )
                        Text(
                            "اختر ملفك الشخصي",
                            color = WajedInk.text,
                            fontSize = 27.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            "كل ملف يحتفظ بحسابه واشتراكه ومكتبته بشكل مستقل",
                            color = ProfileMuted,
                            fontSize = 12.sp
                        )
                    }

                    Surface(
                        color = Color(0xA51A1E27),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Color(0x66887BAD))
                    ) {
                        Row(
                            Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                Modifier.size(7.dp).clip(CircleShape).background(ProfileGold)
                            )
                            Text(
                                "${profiles.size} ملفات",
                                color = WajedInk.text,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                BoxWithConstraints(
                    Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    val columns = when {
                        maxWidth < 700.dp -> 2
                        profiles.size + 1 <= 2 -> 2
                        else -> 3
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier.widthIn(max = 1240.dp).fillMaxSize(),
                        contentPadding = PaddingValues(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        items(profiles, key = { it.id }) { profile ->
                            var cardFocused by remember(profile.id) { mutableStateOf(false) }
                            val hasCredentials = profile.username.isNotBlank() &&
                                profile.password.isNotBlank() &&
                                profile.activationCode.isNotBlank()
                            val active = profile.id == activeProfileId

                            Card(
                                onClick = { if (!isLoading) onSelect(profile.id) },
                                modifier = Modifier.fillMaxWidth().height(226.dp)
                                    .onFocusChanged { cardFocused = it.isFocused },
                                shape = RoundedCornerShape(24.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (active) Color(0xF2342E51) else ProfileCard
                                ),
                                border = BorderStroke(
                                    when {
                                        cardFocused -> 3.dp
                                        active -> 2.dp
                                        else -> 1.dp
                                    },
                                    when {
                                        cardFocused -> ProfileGoldBright
                                        active -> ProfileGold
                                        else -> Color(0x663E4654)
                                    }
                                ),
                                elevation = CardDefaults.cardElevation(
                                    defaultElevation = if (active) 9.dp else 3.dp,
                                    pressedElevation = 1.dp
                                )
                            ) {
                                Box(Modifier.fillMaxSize().padding(15.dp)) {
                                    if (active) {
                                        Row(
                                            Modifier.align(Alignment.TopEnd)
                                                .clip(RoundedCornerShape(50))
                                                .background(Color(0x22C1ADFF))
                                                .padding(horizontal = 9.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = ProfileGold,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                "نشط الآن",
                                                color = ProfileGold,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    IconButton(
                                        enabled = !isLoading,
                                        onClick = {
                                            avatarProfileId = profile.id
                                            selectedAvatar = profile.avatarId.coerceIn(0, AvatarOptions.lastIndex)
                                            showAvatarDialog = true
                                        },
                                        modifier = Modifier.align(Alignment.TopStart)
                                            .size(30.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = "تغيير الصورة",
                                            tint = ProfileMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    Column(
                                        Modifier.fillMaxSize().padding(top = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Box(
                                            Modifier.size(76.dp).clip(CircleShape).background(
                                                Brush.linearGradient(
                                                    listOf(WajedInk.focusPanel, WajedInk.selected, WajedInk.panel)
                                                )
                                            ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                AvatarOptions.getOrElse(profile.avatarId) { AvatarOptions[0] },
                                                fontSize = 39.sp
                                            )
                                        }
                                        Spacer(Modifier.height(9.dp))
                                        Text(
                                            profile.name,
                                            color = WajedInk.text,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            when {
                                                active -> "الملف المستخدم حاليًا"
                                                hasCredentials -> "حساب محفوظ وجاهز للدخول"
                                                else -> "أكمل بيانات الدخول لهذا الملف"
                                            },
                                            color = if (active) ProfileGold else ProfileMuted,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        Surface(
                                            color = if (active) WajedInk.violet else Color(0x332B3442),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Row(
                                                Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.PlayArrow,
                                                    contentDescription = null,
                                                    tint = if (active) WajedInk.canvas else ProfileGold,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    if (active) "الملف الحالي" else "اختيار الملف",
                                                    color = if (active) WajedInk.canvas else ProfileGold,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "golden-add-profile") {
                            var addFocused by remember { mutableStateOf(false) }
                            val addShape = RoundedCornerShape(24.dp)
                            Card(
                                onClick = {
                                    if (!isLoading) {
                                        newName = ""
                                        selectedAvatar = 0
                                        showAddDialog = true
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(226.dp)
                                    .onFocusChanged { addFocused = it.isFocused }
                                    .border(
                                        if (addFocused) 2.dp else 1.dp,
                                        if (addFocused) ProfileGoldBright else Color(0x995B657F),
                                        addShape
                                    ),
                                shape = addShape,
                                colors = CardDefaults.cardColors(
                                    containerColor = if (addFocused) WajedInk.selected else Color(0xEE191F30)
                                ),
                                elevation = CardDefaults.cardElevation(defaultElevation = if (addFocused) 10.dp else 3.dp)
                            ) {
                                Box(
                                    Modifier.fillMaxSize().background(
                                        Brush.linearGradient(
                                            listOf(Color(0xB8342E51), Color(0xB81B202A), Color(0xF20B1019))
                                        )
                                    ).padding(18.dp)
                                ) {
                                    Text(
                                        "ملف جديد",
                                        modifier = Modifier.align(Alignment.TopEnd)
                                            .clip(RoundedCornerShape(50))
                                            .background(Color(0x332EBD8A))
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                        color = Color(0xFF9BE0BE),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Column(
                                        Modifier.fillMaxSize(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Box(
                                            Modifier.size(76.dp).clip(CircleShape)
                                                .background(Brush.linearGradient(listOf(WajedInk.focusPanel, WajedInk.line)))
                                                .border(1.dp, Color(0x88FFE3A0), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, tint = ProfileGoldBright, modifier = Modifier.size(39.dp))
                                        }
                                        Spacer(Modifier.height(13.dp))
                                        Text(
                                            "إضافة ملف شخصي",
                                            color = WajedInk.text,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 16.sp
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            "حساب مستقل · مكتبة واشتراك خاص",
                                            color = ProfileMuted,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(12.dp))
                                        Row(
                                            Modifier.clip(RoundedCornerShape(50))
                                                .background(if (addFocused) ProfileGoldBright else WajedInk.line)
                                                .padding(horizontal = 15.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text("ابدأ الآن", color = if (addFocused) WajedInk.canvas else ProfileGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = if (addFocused) WajedInk.canvas else ProfileGold, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (isLoading) {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(19.dp),
                            color = ProfileGold,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(9.dp))
                        Text(
                            loadingMessage ?: "جارٍ تأمين الاتصال بالحساب…",
                            color = WajedInk.text,
                            fontSize = 11.sp
                        )
                    }
                }

                if (!error.isNullOrBlank()) {
                    Text(
                        error,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        color = Color(0xFFFF9A9A),
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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
