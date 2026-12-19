package com.goldeniptv.player.core.settings

import android.content.Context
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import java.security.MessageDigest

enum class LiveFormat(val label: String, val extension: String?) {
    SOURCE("تلقائي (صيغة المصدر)", null),
    TS("MPEG-TS", "ts"),
    HLS("HLS (M3U8)", "m3u8")
}

enum class ExternalPlayer(val label: String) {
    INTERNAL("مشغل واجد الداخلي"),
    VLC("VLC Player"),
    MX("MX Player")
}

enum class LiveSort(val label: String) {
    SOURCE("ترتيب المصدر"), NAME_ASC("الاسم A–Z"), NAME_DESC("الاسم Z–A")
}

enum class ControlMode(val label: String) {
    AUTO("تلقائي"), TV("تلفزيون / ريموت"), TOUCH("هاتف / لمس")
}

/** Local playback preferences. These settings never contain provider credentials. */
data class PlayerPreferenceState(
    val resizeMode: String = "FIT",
    val subtitlesEnabled: Boolean = true,
    val subtitleLanguage: String = "",
    val audioLanguage: String = "",
    val liveFormat: LiveFormat = LiveFormat.SOURCE,
    val externalPlayer: ExternalPlayer = ExternalPlayer.INTERNAL,
    val liveSort: LiveSort = LiveSort.SOURCE,
    val controlMode: ControlMode = ControlMode.AUTO
)

object PlayerPreferences {
    private const val FILE = "golden_player_preferences"
    private const val KEY_RESIZE = "resize_mode"
    private const val KEY_SUBTITLES_ENABLED = "subtitles_enabled"
    private const val KEY_SUBTITLE_LANGUAGE = "subtitle_language"
    private const val KEY_AUDIO_LANGUAGE = "audio_language"

    fun read(context: Context): PlayerPreferenceState {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        return PlayerPreferenceState(
            resizeMode = prefs.getString(KEY_RESIZE, "FIT") ?: "FIT",
            subtitlesEnabled = prefs.getBoolean(KEY_SUBTITLES_ENABLED, true),
            subtitleLanguage = prefs.getString(KEY_SUBTITLE_LANGUAGE, "").orEmpty(),
            audioLanguage = prefs.getString(KEY_AUDIO_LANGUAGE, "").orEmpty(),
            liveFormat = LiveFormat.values().firstOrNull { it.name == prefs.getString("live_format", "") } ?: LiveFormat.SOURCE,
            externalPlayer = ExternalPlayer.values().firstOrNull { it.name == prefs.getString("external_player", "") } ?: ExternalPlayer.INTERNAL,
            liveSort = LiveSort.values().firstOrNull { it.name == prefs.getString("live_sort", "") } ?: LiveSort.SOURCE,
            controlMode = ControlMode.values().firstOrNull { it.name == prefs.getString("control_mode", "") } ?: ControlMode.AUTO
        )
    }

    fun saveResizeMode(context: Context, value: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putString(KEY_RESIZE, value).apply()
    }

    fun saveSubtitleSettings(context: Context, enabled: Boolean, language: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SUBTITLES_ENABLED, enabled)
            .putString(KEY_SUBTITLE_LANGUAGE, language.trim())
            .apply()
    }

    fun saveAudioLanguage(context: Context, language: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putString(KEY_AUDIO_LANGUAGE, language.trim()).apply()
    }

    fun saveLiveFormat(context: Context, value: LiveFormat) = saveOption(context, "live_format", value.name)
    fun saveExternalPlayer(context: Context, value: ExternalPlayer) = saveOption(context, "external_player", value.name)
    fun saveLiveSort(context: Context, value: LiveSort) = saveOption(context, "live_sort", value.name)
    fun saveControlMode(context: Context, value: ControlMode) = saveOption(context, "control_mode", value.name)

    private fun saveOption(context: Context, key: String, value: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(key, value).apply()
    }

    // Hash source identity because a playlist URL may itself contain credentials.
    private fun hiddenKey(profileId: String, sourceKey: String): String {
        val hash = MessageDigest.getInstance("SHA-256").digest("$profileId|$sourceKey".toByteArray())
            .joinToString("") { "%02x".format(it) }
        return "hidden_categories_$hash"
    }

    fun hiddenCategories(context: Context, profileId: String, sourceKey: String): Set<String> =
        if (sourceKey.isBlank()) emptySet() else context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getStringSet(hiddenKey(profileId, sourceKey), emptySet()).orEmpty().toSet()

    fun saveHiddenCategories(context: Context, profileId: String, sourceKey: String, keys: Set<String>) {
        if (sourceKey.isBlank()) return
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putStringSet(hiddenKey(profileId, sourceKey), keys.toSet()).apply()
    }

    // Saved favorites/history do not retain provider category IDs, so match the visible label.
    fun categoryPreferenceKey(item: MediaItem): String {
        val kind = if (item.kind == MediaKind.EPISODE) MediaKind.SERIES else item.kind
        return "${kind.name}:${item.category.trim().ifBlank { "Uncategorized" }}"
    }
}
