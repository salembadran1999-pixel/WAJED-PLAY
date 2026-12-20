package com.goldeniptv.player.ui.presentation

/** Login loading is a route; a connected session's refresh stays on its current screen. */
internal enum class EntryLoading { STARTUP, CONNECTING, NONE }

internal fun entryLoading(startupReady: Boolean, connected: Boolean, isLoading: Boolean): EntryLoading =
    when {
        !startupReady -> EntryLoading.STARTUP
        !connected && isLoading -> EntryLoading.CONNECTING
        else -> EntryLoading.NONE
    }
