package com.goldeniptv.player.data.network

import okhttp3.OkHttpClient

/** Shared, owner-defined identity for WAJED HTTP requests. */
internal const val WAJED_USER_AGENT = "WAJED-PLAY BY SALEM BADRAN"

internal fun OkHttpClient.Builder.withWajedUserAgent(): OkHttpClient.Builder =
    addInterceptor { chain ->
        chain.proceed(chain.request().newBuilder().header("User-Agent", WAJED_USER_AGENT).build())
    }
