package com.goldeniptv.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.goldeniptv.player.data.model.CatalogueSearch
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.ui.theme.WajedInk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val SearchFace = Color(0xFF21152E)
private val SearchLine = Color(0xFF62476E)
private val SearchShape = RoundedCornerShape(20.dp)
private val SearchFieldShape = RoundedCornerShape(12.dp)

internal fun wajedSearchBackdrop() = Brush.linearGradient(
    listOf(Color(0xFF30163D), Color(0xFF1C112B), Color(0xFF120C1D))
)

internal fun wajedSearchRim() = Brush.horizontalGradient(
    listOf(WajedInk.amber.copy(alpha = .8f), WajedInk.violet, Color(0xFF654076))
)

/** The preview uses exactly the same items and matching rules as the section list. */
@Composable
internal fun WajedSectionSearchDialog(
    tab: String,
    query: String,
    items: List<MediaItem>?,
    scope: String,
    includeCategory: Boolean,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit
) {
    val (title, hint, sectionIcon) = when (tab) {
        "LIVE" -> Triple("البحث في القنوات", "اكتب اسم القناة", Icons.Rounded.LiveTv)
        "MOVIES" -> Triple("البحث في الأفلام", "اكتب اسم الفيلم", Icons.Rounded.Movie)
        "SERIES" -> Triple("البحث في المسلسلات", "اكتب اسم المسلسل", Icons.Rounded.Tv)
        else -> Triple("البحث في المحتوى", "اكتب اسم المحتوى", Icons.Rounded.Search)
    }
    var draft by rememberSaveable(tab, query) { mutableStateOf(query) }
    val term = draft.trim()
    var matches by remember(items, term, includeCategory) { mutableStateOf<List<MediaItem>?>(null) }
    LaunchedEffect(items, term, includeCategory) {
        if (items != null && term.isNotBlank()) {
            delay(150L)
            matches = withContext(Dispatchers.Default) { CatalogueSearch.filter(items, term, includeCategory) }
        }
    }
    val focus = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val keyboard = LocalSoftwareKeyboardController.current
        fun apply(value: String) {
            keyboard?.hide()
            onApply(value.trim())
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center) {
                val compact = maxHeight < 380.dp
                val showPreview = maxHeight >= 275.dp
                val wide = maxWidth >= 580.dp
                val panelWidth = maxWidth.coerceAtMost(if (wide) 640.dp else 450.dp)
                Column(
                    Modifier.width(panelWidth).clip(SearchShape).background(wajedSearchBackdrop())
                        .border(1.5.dp, wajedSearchRim(), SearchShape)
                        .verticalScroll(rememberScrollState()).padding(if (compact) 12.dp else 20.dp),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 13.dp)
                ) {
                    SearchDialogHeader(title, scope.takeIf { it.isNotBlank() }?.let { "التصنيف: $it" },
                        sectionIcon, onDismiss)
                    WajedSearchField(
                        value = draft,
                        onValueChange = { draft = it },
                        hint = hint,
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                        onSearch = { apply(draft) }
                    )
                    LaunchedEffect(Unit) {
                        runCatching { focus.requestFocus() }
                    }
                    if (items != null && term.isNotBlank()) {
                        val current = matches
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            if (current == null) CircularProgressIndicator(Modifier.size(15.dp),
                                color = WajedInk.violet, strokeWidth = 2.dp)
                            Text(when {
                                current == null -> "جارٍ البحث..."
                                current.isEmpty() -> "لا توجد نتائج مطابقة"
                                else -> if (LocalContentCounts.current) "${current.size} نتيجة مطابقة" else "تم العثور على نتائج مطابقة"
                            }, color = if (current?.isNotEmpty() == true) WajedInk.amber else WajedInk.muted,
                                fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SearchAction("عرض النتائج", Modifier.weight(1.45f), primary = true,
                            enabled = term.isNotBlank(), icon = Icons.Rounded.Search) { apply(draft) }
                        SearchAction("مسح البحث", Modifier.weight(1f), primary = false,
                            enabled = draft.isNotEmpty() || query.isNotEmpty()) { apply("") }
                    }
                    val preview = matches.orEmpty()
                    if (preview.isNotEmpty() && showPreview) {
                        HorizontalDivider(color = SearchLine.copy(alpha = .65f))
                        Text("معاينة النتائج", color = WajedInk.muted, fontSize = 12.sp)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            preview.take(if (wide) 2 else 1).forEach { item ->
                                SearchPreview(item, Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SearchDialogHeader(title: String, subtitle: String?, icon: ImageVector, onDismiss: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)) {
        Box(Modifier.size(46.dp).clip(SearchFieldShape)
            .background(Brush.linearGradient(listOf(Color(0xFF61316D), Color(0xFF332044))))
            .border(1.dp, WajedInk.violet.copy(alpha = .6f), SearchFieldShape),
            contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = WajedInk.amber, modifier = Modifier.size(26.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) Text(subtitle, color = WajedInk.muted,
                fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        SearchCloseControl("إغلاق", onDismiss)
    }
}

@Composable
internal fun WajedSearchField(
    value: String, onValueChange: (String) -> Unit, hint: String,
    modifier: Modifier = Modifier, onSearch: () -> Unit
) {
    OutlinedTextField(
        value = value, onValueChange = onValueChange, modifier = modifier,
        singleLine = true, shape = SearchFieldShape,
        placeholder = { Text(hint, color = WajedInk.muted, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = WajedInk.violet) },
        trailingIcon = { if (value.isNotEmpty()) SearchCloseControl("مسح النص") { onValueChange("") } },
        textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
            focusedContainerColor = Color(0xFF160F22), unfocusedContainerColor = SearchFace,
            focusedBorderColor = WajedInk.focus, unfocusedBorderColor = SearchLine,
            cursorColor = WajedInk.violet
        )
    )
}

@Composable
private fun SearchCloseControl(label: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    IconButton(onClick = onClick, modifier = Modifier.size(42.dp)
        .onFocusChanged { focused = it.isFocused }.clip(SearchFieldShape)
        .background(if (focused) Color(0xFF59346A) else Color(0xFF31233E))
        .border(if (focused) 2.dp else 1.dp, if (focused) WajedInk.focus else SearchLine, SearchFieldShape)) {
        Icon(Icons.Rounded.Close, label, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SearchAction(label: String, modifier: Modifier, primary: Boolean, enabled: Boolean,
    icon: ImageVector? = null, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    OutlinedButton(onClick = onClick, enabled = enabled,
        modifier = modifier.heightIn(min = 46.dp).onFocusChanged { focused = it.isFocused },
        shape = SearchFieldShape, contentPadding = PaddingValues(horizontal = 7.dp, vertical = 6.dp),
        border = BorderStroke(if (focused) 2.dp else 1.dp, when {
            focused -> WajedInk.focus
            primary && enabled -> WajedInk.violet
            else -> SearchLine
        }),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = when {
                focused -> Color(0xFF663575)
                primary -> Color(0xFF542467)
                else -> SearchFace
            },
            contentColor = Color.White, disabledContainerColor = Color(0xFF20182B), disabledContentColor = WajedInk.muted
        )) {
        if (icon != null) {
            Icon(icon, null, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SearchPreview(item: MediaItem, modifier: Modifier) {
    val shape = RoundedCornerShape(10.dp)
    Row(modifier.clip(shape).background(SearchFace).border(1.dp, SearchLine, shape).padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp, 52.dp).clip(RoundedCornerShape(7.dp)).background(Color(0xFF392347)),
            contentAlignment = Alignment.Center) {
            val icon = when (item.kind) {
                MediaKind.LIVE -> Icons.Rounded.LiveTv
                MediaKind.MOVIE -> Icons.Rounded.Movie
                else -> Icons.Rounded.Tv
            }
            Icon(icon, null, tint = WajedInk.violet, modifier = Modifier.size(23.dp))
            val artwork = if (item.kind == MediaKind.LIVE) item.logoUrl.ifBlank { item.posterUrl } else item.posterUrl.ifBlank { item.logoUrl }
            if (artwork.isNotBlank()) AsyncImage(artwork, null, Modifier.fillMaxSize(),
                contentScale = if (item.kind == MediaKind.LIVE) ContentScale.Fit else ContentScale.Crop)
        }
        Column(Modifier.weight(1f)) {
            Text(item.title, color = Color.White, fontSize = 13.sp, maxLines = 2,
                fontWeight = FontWeight.SemiBold, overflow = TextOverflow.Ellipsis)
            if (item.category.isNotBlank()) Text(item.category, color = WajedInk.muted,
                fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
