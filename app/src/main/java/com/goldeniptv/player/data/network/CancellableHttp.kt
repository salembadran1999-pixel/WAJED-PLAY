package com.goldeniptv.player.data.network

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import java.io.IOException

/**
 * Keep the call cancellable until the entire response is consumed. A tab/session
 * cancellation closes the socket, including a blocked body read. Never return
 * the raw response to a caller that may be cancelled before closing it.
 */
internal suspend fun <T> Call.consumeCancellable(consume: (Response) -> T): T =
    suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWith(Result.failure(e))
            }
            override fun onResponse(call: Call, response: Response) {
                response.use {
                    if (!continuation.isActive) return
                    val result = runCatching { consume(it) }
                    if (continuation.isActive) continuation.resumeWith(result)
                }
            }
        })
    }
