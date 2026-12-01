package com.goldeniptv.player.core.settings

import android.content.Context

/** Local playback preferences. These settings never contain provider credentials. */
data class PlayerPreferenceState(
    val resizeMode: String = "FIT",
    val subtitlesEnabled: Boolean = true,
    val subtitleLanguage: String = "",
    val audioLanguage: String = ""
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
            audioLanguage = prefs.getString(KEY_AUDIO_LANGUAGE, "").orEmpty()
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
}
