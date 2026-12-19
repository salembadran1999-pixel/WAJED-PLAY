package com.goldeniptv.player.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.zIndex
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldeniptv.player.R
import com.goldeniptv.player.core.enrollment.DeviceEnrollment
import androidx.compose.material3.TextButton

private val WajedViolet = Color(0xFFB52CFF)
private val WajedVioletBright = Color(0xFFD65BFF)
private val WajedOrange = Color(0xFFFF8A00)
private val WajedMuted = Color(0xFFC7C0D0)
private val WajedField = Color(0xD91B1425)

@Composable
fun LoginScreen(
    isLoading: Boolean,
    error: String?,
    loadingMessage: String? = null,
    onBack: (() -> Unit)? = null,
    onConnectGolden: (username: String, password: String, activationCode: String) -> Unit
) {
    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var activationCode by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    fun contextString(resourceId: Int): String = context.getString(resourceId)
    // Keep the entered password in memory on a failed validation attempt.
    // Only the form's visual subtree is replaced while loading.
    if (isLoading) {
        WajedStartupScreen(loadingMessage)
        return
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        disabledTextColor = WajedMuted,
        focusedContainerColor = WajedField,
        unfocusedContainerColor = WajedField,
        disabledContainerColor = WajedField.copy(alpha = 0.72f),
        focusedBorderColor = WajedVioletBright,
        unfocusedBorderColor = Color(0xFF59436C),
        focusedLabelColor = WajedVioletBright,
        unfocusedLabelColor = WajedMuted,
        cursorColor = WajedVioletBright
    )

    val submit: () -> Unit = {
        val validation = when {
            username.isBlank() -> contextString(R.string.golden_login_username_required)
            password.isBlank() -> contextString(R.string.golden_login_password_required)
            activationCode.isBlank() -> contextString(R.string.golden_login_code_required)
            else -> null
        }
        localError = validation
        if (validation == null) {
            onConnectGolden(username.trim(), password, activationCode.trim())
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF090510))
    ) {
        val landscape = maxWidth > maxHeight * 1.12f && maxWidth >= 600.dp
        val compact = maxHeight < 430.dp

        Image(
            painter = painterResource(R.drawable.login_wajed_cinema),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    0f to Color(0x18070012),
                    0.43f to Color(0x18070012),
                    0.57f to Color(0xA0060310),
                    1f to Color(0xB0060310)
                )
            )
        )

        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .zIndex(2f)
                    .padding(12.dp)
                    .background(
                        Color(0x99090612),
                        CircleShape
                    )
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
        }

        if (landscape) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    BrandShowcase(
                        modifier = Modifier
                            .weight(0.52f)
                            .fillMaxHeight()
                            .padding(start = 24.dp, top = 20.dp, bottom = 20.dp),
                        compact = compact
                    )
                    Box(
                        modifier = Modifier
                            .weight(0.48f)
                            .fillMaxHeight()
                            .padding(
                                start = if (compact) 5.dp else 12.dp,
                                end = if (compact) 18.dp else 30.dp,
                                top = if (compact) 10.dp else 20.dp,
                                bottom = if (compact) 10.dp else 20.dp
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        LoginGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 610.dp)
                                .fillMaxHeight(if (compact) 0.98f else 0.91f),
                            compact = compact,
                            username = username,
                            onUsernameChange = { username = it; localError = null },
                            password = password,
                            onPasswordChange = { password = it; localError = null },
                            activationCode = activationCode,
                            onActivationCodeChange = { activationCode = it.uppercase(); localError = null },
                            showPassword = showPassword,
                            onTogglePassword = { showPassword = !showPassword },
                            fieldColors = fieldColors,
                            isLoading = isLoading,
                            loadingMessage = loadingMessage,
                            error = localError ?: error,
                            onSubmit = submit
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                BrandMarkCompact()
                Spacer(Modifier.height(14.dp))
                LoginGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp),
                    compact = false,
                    username = username,
                    onUsernameChange = { username = it; localError = null },
                    password = password,
                    onPasswordChange = { password = it; localError = null },
                    activationCode = activationCode,
                    onActivationCodeChange = { activationCode = it.uppercase(); localError = null },
                    showPassword = showPassword,
                    onTogglePassword = { showPassword = !showPassword },
                    fieldColors = fieldColors,
                    isLoading = isLoading,
                    loadingMessage = loadingMessage,
                    error = localError ?: error,
                    onSubmit = submit
                )
            }
        }
    }
}

@Composable
private fun BrandShowcase(modifier: Modifier, compact: Boolean) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 7.dp),
            modifier = Modifier.padding(top = if (compact) 2.dp else 10.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.wajed_brand_mark),
                contentDescription = "WAJED PLAY",
                modifier = Modifier.size(if (compact) 58.dp else 78.dp),
                contentScale = ContentScale.Fit
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("WAJED", color = Color.White, fontSize = if (compact) 25.sp else 32.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                Spacer(Modifier.width(7.dp))
                Text("PLAY", color = WajedOrange, fontSize = if (compact) 25.sp else 32.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            }
            Text(
                stringResource(R.string.golden_login_tagline),
                color = Color.White.copy(alpha = 0.92f),
                fontSize = if (compact) 12.sp else 15.sp,
                fontWeight = FontWeight.Medium
            )
            Box(
                Modifier
                    .padding(top = 3.dp)
                    .width(if (compact) 130.dp else 190.dp)
                    .height(2.dp)
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, WajedVioletBright, WajedOrange, Color.Transparent)))
            )
        }

        val context = LocalContext.current
        val link = remember(context) { DeviceEnrollment.supportLink(DeviceEnrollment.supportReference(context)) }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(Color(0xDB160D20)).border(1.dp, Color(0xFF704D8A), RoundedCornerShape(16.dp)).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SupportQr(link, Modifier.size(if (compact) 78.dp else 100.dp))
            Column(Modifier.weight(1f)) {
                Text("تواصل مع الدعم", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("امسح الرمز للتواصل عبر واتساب", color = WajedMuted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun ShowcaseTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xB5120B1D))
            .border(1.dp, WajedViolet.copy(alpha = 0.48f), RoundedCornerShape(14.dp))
            .padding(horizontal = 3.dp, vertical = if (compact) 7.dp else 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = WajedVioletBright, modifier = Modifier.size(if (compact) 20.dp else 27.dp))
        Text(label, color = Color.White, fontSize = if (compact) 8.sp else 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, textAlign = TextAlign.Center)
    }
}

@Composable
private fun BrandMarkCompact() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Image(painterResource(R.drawable.wajed_brand_mark), contentDescription = null, modifier = Modifier.size(44.dp))
        Spacer(Modifier.width(8.dp))
        Text("WAJED", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.width(5.dp))
        Text("PLAY", color = WajedOrange, fontSize = 22.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun LoginGlassCard(
    modifier: Modifier,
    compact: Boolean,
    username: String,
    onUsernameChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    activationCode: String,
    onActivationCodeChange: (String) -> Unit,
    showPassword: Boolean,
    onTogglePassword: () -> Unit,
    fieldColors: androidx.compose.material3.TextFieldColors,
    isLoading: Boolean,
    loadingMessage: String?,
    error: String?,
    onSubmit: () -> Unit
) {
    var passwordVisibilityFocused by rememberSaveable { mutableStateOf(false) }
    var submitFocused by rememberSaveable { mutableStateOf(false) }
    val shape = RoundedCornerShape(if (compact) 22.dp else 28.dp)

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xF21A1025), Color(0xE90D0917), Color(0xF51B1026))
                )
            )
            .border(
                1.2.dp,
                Brush.linearGradient(listOf(WajedVioletBright, Color(0xFF654078), Color(0xFF301C42), WajedViolet)),
                shape
            )
            .padding(horizontal = if (compact) 17.dp else 28.dp, vertical = if (compact) 12.dp else 20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                stringResource(R.string.golden_login_welcome),
                color = Color.White,
                fontSize = if (compact) 20.sp else 27.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.height(5.dp))
            Text(
                "سجّل دخولك لمتابعة محتواك المفضل",
                color = WajedMuted,
                fontSize = if (compact) 10.sp else 13.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(if (compact) 10.dp else 20.dp))

            OutlinedTextField(
                value = username,
                onValueChange = onUsernameChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.golden_login_username), color = WajedMuted) },
                leadingIcon = { Icon(Icons.Rounded.Person, null, tint = WajedVioletBright) },
                singleLine = true,
                enabled = !isLoading,
                shape = RoundedCornerShape(17.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
                colors = fieldColors
            )
            Spacer(Modifier.height(if (compact) 7.dp else 11.dp))

            OutlinedTextField(
                value = password,
                onValueChange = onPasswordChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.golden_login_password), color = WajedMuted) },
                leadingIcon = { Icon(Icons.Rounded.Lock, null, tint = WajedVioletBright) },
                trailingIcon = {
                    IconButton(
                        onClick = onTogglePassword,
                        enabled = !isLoading,
                        modifier = Modifier
                            .onFocusChanged { passwordVisibilityFocused = it.isFocused }
                            .border(
                                if (passwordVisibilityFocused) 2.dp else 0.dp,
                                if (passwordVisibilityFocused) WajedVioletBright else Color.Transparent,
                                RoundedCornerShape(50)
                            )
                    ) {
                        Icon(
                            if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = stringResource(if (showPassword) R.string.golden_login_hide_password else R.string.golden_login_show_password),
                            tint = WajedMuted
                        )
                    }
                },
                singleLine = true,
                enabled = !isLoading,
                shape = RoundedCornerShape(17.dp),
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                colors = fieldColors
            )
            Spacer(Modifier.height(if (compact) 7.dp else 11.dp))

            OutlinedTextField(
                value = activationCode,
                onValueChange = onActivationCodeChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.golden_login_activation), color = WajedMuted) },
                leadingIcon = { Icon(Icons.Rounded.Key, null, tint = WajedVioletBright) },
                singleLine = true,
                enabled = !isLoading,
                shape = RoundedCornerShape(17.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
                colors = fieldColors
            )

            if (!error.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .background(Color(0x33F04452)).padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(error, color = Color(0xFFFFA3A8), fontSize = 11.sp)
                }
            }

            Spacer(Modifier.height(if (compact) 10.dp else 17.dp))
            Button(
                onClick = onSubmit,
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 48.dp else 57.dp)
                    .onFocusChanged { submitFocused = it.isFocused }
                    .border(
                        if (submitFocused) 2.dp else 0.dp,
                        if (submitFocused) Color(0xFFFFD9A0) else Color.Transparent,
                        RoundedCornerShape(16.dp)
                    ),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = WajedOrange,
                    contentColor = Color(0xFF160A02),
                    disabledContainerColor = WajedOrange.copy(alpha = 0.55f)
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 7.dp, pressedElevation = 1.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(Modifier.size(19.dp), color = Color(0xFF160A02), strokeWidth = 2.dp)
                    Spacer(Modifier.width(9.dp))
                    Text(loadingMessage ?: stringResource(R.string.golden_login_connecting), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                } else {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(7.dp))
                    Text(stringResource(R.string.golden_login_action), fontWeight = FontWeight.Black, fontSize = 16.sp)
                }
            }
        }
    }
}
