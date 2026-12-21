package com.goldeniptv.player

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock

/** Original, tiny preloaded UI sounds. Never takes audio focus or changes media volume. */
internal class UiSoundEffects(context: Context, private val allowed: () -> Boolean) {
    private val app = context.applicationContext
    private val pool = SoundPool.Builder().setMaxStreams(1).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    ).build()
    private val ready = mutableSetOf<Int>()
    private val samples = mutableMapOf<String, Int>()
    private var pendingStartup = false
    private var active = true
    private var released = false
    private var lastPlay = 0L

    init {
        pool.setOnLoadCompleteListener { _, id, status ->
            if (!released && status == 0) {
                ready.add(id)
                if (pendingStartup && id == samples["startup"]) {
                    pendingStartup = false
                    play("startup")
                }
            }
        }
        samples["startup"] = pool.load(app, R.raw.wajed_ui_start, 1)
        samples["move"] = pool.load(app, R.raw.wajed_ui_move, 1)
        samples["ok"] = pool.load(app, R.raw.wajed_ui_ok, 1)
        samples["back"] = pool.load(app, R.raw.wajed_ui_back, 1)
    }

    fun startup() {
        if (samples["startup"]?.let { it in ready } == true) play("startup")
        else pendingStartup = enabled(app) && allowed()
    }

    fun play(name: String) {
        if (released || !active || !allowed() || !enabled(app)) return
        val sample = samples[name] ?: return
        if (sample !in ready) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastPlay < 90) return
        lastPlay = now
        pool.play(sample, .40f, .40f, 1, 0, 1f)
    }

    fun pause() {
        active = false
        pendingStartup = false
        if (!released) pool.autoPause()
    }

    fun resume() { active = true }
    fun release() {
        if (!released) { released = true; pool.release() }
    }

    companion object {
        private const val PREFS = "wajed_ui_audio"
        fun enabled(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("enabled", true)
        fun setEnabled(context: Context, value: Boolean) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("enabled", value).apply()
        }
    }
}
