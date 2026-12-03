package com.goldeniptv.player.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldeniptv.player.R

private val LoginGold = Color(0xFFC04BFF)
private val LoginGoldDeep = Color(0xFFFF8A00)
private val LoginButtonGold = Color(0xFFFF8A00)
private val LoginBackground = Color(0xFF080A0F)
private val LoginSurface = Color(0xF0141720)
private val LoginField = Color(0xD90A0D13)
private val LoginMuted = Color(0xFFB6BAC4)
private val LoginLine = Color(0xFF343947)

@Composable
fun LoginScreen(
    isLoading: Boolean,
    error: String?,
    loadingMessage: String? = null,
    onBack: (() -> Unit)? = null,
    onConnectGolden: (username: String, password: String, activationCode: String) -> Unit
) {
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var activationCode by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    fun contextString(resourceId: Int): String = context.getString(resourceId)

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        disabledTextColor = LoginMuted,
        focusedContainerColor = LoginField,
        unfocusedContainerColor = LoginField,
        disabledContainerColor = LoginField.copy(alpha = 0.72f),
        focusedBorderColor = LoginGold,
        unfocusedBorderColor = LoginLine,
        focusedLabelColor = LoginGold,
        unfocusedLabelColor = LoginMuted,
        cursorColor = LoginGold
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(LoginBackground),
        contentAlignment = Alignment.Center
    ) {
        val landscapeLayout = maxWidth >= 680.dp && maxWidth > maxHeight * 1.12f
        val compact = maxHeight < 500.dp

        // The wide landscape asset preserves the complete logo and gold frame on
        // extra-wide tablets. Standard landscape screens keep the original 16:9 art.
        val extraWideLandscape = landscapeLayout && maxWidth >= maxHeight * 1.95f
        val loginBackground = when {
            extraWideLandscape -> R.drawable.login_vip_backdrop_wide
            landscapeLayout -> R.drawable.login_vip_backdrop
            else -> R.drawable.login_cinematic_bg
        }

        Image(
            painter = painterResource(loginBackground),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = if (landscapeLayout) ContentScale.Crop else ContentScale.Fit
        )
        if (!landscapeLayout) {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(Color(0xB305070B), Color(0xE6080A10), Color(0xF208090D))
                    )
                )
            )
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 28.dp, end = 38.dp)
                    .size(190.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0x2EE6C477), Color(0x00E6C477))
                        )
                    )
            )
        }

        Card(
            modifier = if (landscapeLayout) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .fillMaxWidth(0.94f)
                    .fillMaxHeight(0.96f)
                    .widthIn(max = 1120.dp)
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(LoginGold.copy(alpha = 0.92f), Color(0xFF4A285E), Color(0xFF292B32))
                        ),
                        shape = RoundedCornerShape(28.dp)
                    )
            },
            shape = if (landscapeLayout) RoundedCornerShape(0.dp) else RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (landscapeLayout) Color.Transparent else LoginSurface
            ),
            elevation = CardDefaults.cardElevation(
                defaultElevation = if (landscapeLayout) 0.dp else 24.dp
            )
        ) {
            if (landscapeLayout) {
                // The supplied backdrop places the WAJED PLAY logo on the physical left
                // and the empty gold frame on the physical right. Keep the outer row
                // LTR so the form always lands inside that frame, regardless of the
                // Arabic app layout direction; restore RTL inside the Arabic form.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(Modifier.fillMaxSize()) {
                        // Shift the complete login group slightly right to center it within the gold frame.
                        Box(
                            Modifier.weight(0.47f).fillMaxHeight(),
                            contentAlignment = Alignment.BottomStart
                        ) {
                            SocialContactIcons(
                                Modifier.padding(start = 24.dp, bottom = 24.dp)
                            )
                        }
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            LoginFormPanel(
                                modifier = Modifier.weight(0.43f).fillMaxHeight(),
                                compact = compact,
                                landscape = true,
                                onBack = onBack,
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
                                error = localError ?: error,
                                onSubmit = {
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
                            )
                        }
                        Spacer(Modifier.weight(0.10f).fillMaxHeight())
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    BrandPanel(
                        modifier = Modifier.fillMaxWidth().height(if (compact) 105.dp else 142.dp),
                        compact = compact,
                        horizontal = true
                    )
                    LoginFormPanel(
                        modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                        compact = compact,
                        onBack = onBack,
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
                        error = localError ?: error,
                        onSubmit = {
                            val validation = when {
                                username.isBlank() -> contextString(R.string.golden_login_username_required)
                                password.isBlank() -> contextString(R.string.golden_login_password_required)
                                activationCode.isBlank() -> contextString(R.string.golden_login_code_required)
                                else -> null
                            }
                            localError = validation
                            if (validation == null) onConnectGolden(username.trim(), password, activationCode.trim())
                        }
                    )
                }
            }
        }
    }
}


@Composable
private fun SocialContactIcons(modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current

    fun open(url: String) {
        runCatching {
            context.startActivity(
                android.content.Intent(
                    android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse(url)
                )
            )
        }
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(44.dp)
                .clip(CircleShape)
                .background(Color(0x2225D366))
                .border(1.5.dp, Color(0xFF25D366), CircleShape)
                .clickable { open("https://wa.me/96598565457") },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Chat, null, tint = Color(0xFF25D366),
                modifier = Modifier.size(23.dp))
        }

        Box(
            Modifier.size(44.dp)
                .clip(CircleShape)
                .background(Color(0x22E1306C))
                .border(1.5.dp, Color(0xFFE1306C), CircleShape)
                .clickable {
                    open("https://www.instagram.com/wajedplay?knvt=ZHNubTlsb3J3bGFp")
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.CameraAlt, null, tint = Color(0xFFFF69A6),
                modifier = Modifier.size(23.dp))
        }

        Box(
            Modifier.size(44.dp)
                .clip(CircleShape)
                .background(Color(0x222D88FF))
                .border(1.5.dp, Color(0xFF3985FF), CircleShape)
                .clickable {
                    open("https://www.facebook.com/share/1T5diGT6Ze/")
                },
            contentAlignment = Alignment.Center
        ) {
            Text("f", color = Color(0xFF5B9BFF),
                fontSize = 27.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun BrandPanel(
    modifier: Modifier = Modifier,
    compact: Boolean,
    horizontal: Boolean = false
) {
    val panelContent: @Composable ColumnScope.() -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.wajed_brand_mark),
                    contentDescription = "WAJED PLAY",
                    modifier = Modifier.size(if (compact) 42.dp else 54.dp).clip(RoundedCornerShape(12.dp))
                )
                Spacer(Modifier.width(11.dp))
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        stringResource(R.string.app_name),
                        color = LoginGold,
                        fontSize = if (compact) 19.sp else 25.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.2.sp
                    )
                    Text(
                        "مع واجد كل شيء واجد",
                        color = LoginMuted,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.1.sp
                    )
                }
            }
            SocialContactIcons(Modifier.padding(top = 12.dp))
            Text(
                stringResource(R.string.golden_login_headline),
                color = Color.White,
                fontSize = if (compact) 14.sp else 22.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = if (compact) 19.sp else 30.sp
            )
            if (!compact) {
                Text(
                    stringResource(R.string.golden_login_tagline),
                    color = LoginMuted,
                    fontSize = 12.sp,
                    lineHeight = 19.sp
                )
            }
        }
        Spacer(Modifier.height(if (compact) 5.dp else 12.dp))
    }

    Column(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF292012), Color(0xFF171923), Color(0xFF10131B))
                )
            )
            .padding(if (compact) 17.dp else 30.dp),
        verticalArrangement = if (horizontal) Arrangement.Center else Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.Start
    ) {
        panelContent()

        // Fill the previously empty brand area with a restrained WAJED PLAY signature.
        // Kept out of compact/portrait layouts so the login form remains uncluttered.
        if (!horizontal && !compact) {
            Spacer(Modifier.weight(0.55f))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.45f),
                contentAlignment = Alignment.Center
            ) {
                // Premium cinematic frame: fills the former empty area without
                // introducing external artwork or changing the app background.
                Box(
                    Modifier
                        .fillMaxWidth(0.88f)
                        .fillMaxHeight(0.78f)
                        .clip(RoundedCornerShape(30.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF2A1836), Color(0xFF171A22), Color(0xFF10131B))
                            )
                        )
                        .border(
                            1.dp,
                            Brush.linearGradient(
                                listOf(LoginGold.copy(alpha = 0.72f), Color(0xFF4A285E), Color(0xFF252A34))
                            ),
                            RoundedCornerShape(30.dp)
                        )
                        .padding(horizontal = 22.dp, vertical = 18.dp)
                ) {
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                stringResource(R.string.app_name),
                                color = LoginGold.copy(alpha = 0.94f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 2.sp
                            )
                        }
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                Modifier
                                    .size(184.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(Color(0x42E6C477), Color(0x16E6C477), Color.Transparent)
                                        )
                                    )
                            )
                            Box(
                                Modifier
                                    .size(132.dp)
                                    .border(1.dp, LoginGold.copy(alpha = 0.34f), CircleShape)
                                    .padding(11.dp)
                                    .border(1.dp, LoginGold.copy(alpha = 0.58f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.wajed_brand_mark),
                                    contentDescription = "WAJED PLAY",
                                    modifier = Modifier.size(82.dp).clip(CircleShape)
                                )
                            }
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Text(
                                "LIVE TV  •  MOVIES  •  SERIES",
                                color = LoginGold.copy(alpha = 0.96f),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.7.sp,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                "كل ترفيهك… في مكان واحد",
                                color = Color.White.copy(alpha = 0.94f),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("LIVE TV", "MOVIES", "SERIES").forEach { label ->
                                    Box(
                                        Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(Color(0xFF29251D))
                                            .border(1.dp, LoginGold.copy(alpha = 0.30f), RoundedCornerShape(50))
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(label, color = LoginGold, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoginFormPanel(
    modifier: Modifier,
    compact: Boolean,
    landscape: Boolean = false,
    onBack: (() -> Unit)?,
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
    error: String?,
    onSubmit: () -> Unit
) {
    var passwordVisibilityFocused by rememberSaveable { mutableStateOf(false) }
    var submitFocused by rememberSaveable { mutableStateOf(false) }

    val panelShape = RoundedCornerShape(26.dp)
    Column(
        modifier = modifier
            .then(
                if (landscape) {
                    Modifier
                        .clip(panelShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xB51A1422),
                                    Color(0xA80D111A),
                                    Color(0xB51A1020)
                                )
                            )
                        )
                        .border(
                            1.dp,
                            Brush.linearGradient(
                                listOf(
                                    LoginGold.copy(alpha = 0.68f),
                                    Color(0x665A376D),
                                    Color(0x33FFFFFF)
                                )
                            ),
                            panelShape
                        )
                } else Modifier
            )
            .verticalScroll(rememberScrollState())
            .padding(
                horizontal = if (compact) 18.dp else if (landscape) 26.dp else 34.dp,
                vertical = if (compact) 10.dp else if (landscape) 16.dp else 22.dp
            ),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (onBack != null) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onBack,
                    enabled = !isLoading
                ) {
                    Icon(
                        Icons.Rounded.ArrowBack,
                        contentDescription = null,
                        tint = LoginGold,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        "العودة إلى الملفات الشخصية",
                        color = LoginGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(3.dp))
        }

        Text(
            stringResource(R.string.golden_login_welcome),
            color = Color.White,
            fontSize = if (compact) 20.sp else 26.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(Modifier.height(5.dp))
        Text(
            stringResource(R.string.golden_login_subtitle),
            color = LoginMuted,
            fontSize = if (compact) 10.sp else 12.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(if (compact) 10.dp else 16.dp))

        OutlinedTextField(
            value = username,
            onValueChange = onUsernameChange,
            modifier = Modifier.fillMaxWidth().height(if (compact) 58.dp else 68.dp),
            placeholder = { Text(stringResource(R.string.golden_login_username), color = LoginMuted) },
            leadingIcon = { Icon(Icons.Rounded.Person, null, tint = LoginGold) },
            singleLine = true,
            enabled = !isLoading,
            shape = RoundedCornerShape(17.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
            colors = fieldColors
        )
        Spacer(Modifier.height(if (compact) 7.dp else 10.dp))

        OutlinedTextField(
            value = password,
            onValueChange = onPasswordChange,
            modifier = Modifier.fillMaxWidth().height(if (compact) 58.dp else 68.dp),
            placeholder = { Text(stringResource(R.string.golden_login_password), color = LoginMuted) },
            leadingIcon = { Icon(Icons.Rounded.Lock, null, tint = LoginGold) },
            trailingIcon = {
                IconButton(
                    onClick = onTogglePassword,
                    enabled = !isLoading,
                    modifier = Modifier.onFocusChanged { passwordVisibilityFocused = it.isFocused }
                        .border(if (passwordVisibilityFocused) 2.dp else 0.dp, if (passwordVisibilityFocused) LoginGold else Color.Transparent, CircleShape)
                ) {
                    Icon(
                        if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = stringResource(
                            if (showPassword) R.string.golden_login_hide_password else R.string.golden_login_show_password
                        ),
                        tint = LoginMuted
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
        Spacer(Modifier.height(if (compact) 7.dp else 10.dp))

        OutlinedTextField(
            value = activationCode,
            onValueChange = onActivationCodeChange,
            modifier = Modifier.fillMaxWidth().height(if (compact) 58.dp else 68.dp),
            placeholder = { Text(stringResource(R.string.golden_login_activation), color = LoginMuted) },
            leadingIcon = { Icon(Icons.Rounded.Key, null, tint = LoginGold) },
            singleLine = true,
            enabled = !isLoading,
            shape = RoundedCornerShape(17.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
            colors = fieldColors
        )

        if (!error.isNullOrBlank()) {
            Spacer(Modifier.height(9.dp))
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(Color(0x33F04452)).padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Text(error, color = Color(0xFFFFA3A8), fontSize = 11.sp)
            }
        }

        Spacer(Modifier.height(if (compact) 10.dp else 15.dp))
        Button(
            onClick = onSubmit,
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth().height(if (compact) 50.dp else 58.dp)
                .onFocusChanged { submitFocused = it.isFocused }
                .border(if (submitFocused) 3.dp else 0.dp, if (submitFocused) Color(0xFFF2D6FF) else Color.Transparent, RoundedCornerShape(17.dp)),
            shape = RoundedCornerShape(17.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = LoginButtonGold,
                contentColor = Color(0xFF08090D),
                disabledContainerColor = LoginButtonGold.copy(alpha = 0.52f)
            ),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 5.dp, pressedElevation = 1.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(Modifier.size(19.dp), color = Color(0xFF08090D), strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.golden_login_connecting), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            } else {
                Text(stringResource(R.string.golden_login_action), fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
            }
        }

    }
}
