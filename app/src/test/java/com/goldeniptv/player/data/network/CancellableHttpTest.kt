package com.goldeniptv.player.data.network

import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class CancellableHttpTest {
    @Test fun returnsConsumedBody() = runBlocking {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(200).message("fixture").body("hello".toResponseBody()).build()
        }.build()
        val call = client.newCall(Request.Builder().url("https://example.invalid/").build())
        assertEquals("hello", call.consumeCancellable { it.body!!.string() })
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
    }

    @Test fun cancelsInFlightCallWhenSessionEnds() = runBlocking {
        val entered = CountDownLatch(1)
        val proceed = CountDownLatch(1)
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            entered.countDown()
            proceed.await(5, TimeUnit.SECONDS)
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(200).message("fixture").body("late".toResponseBody()).build()
        }.build()
        val call = client.newCall(Request.Builder().url("https://example.invalid/").build())
        val job = launch(Dispatchers.Default) { call.consumeCancellable { it.body!!.string() } }
        try {
            assertTrue(entered.await(3, TimeUnit.SECONDS))
            withTimeout(2_000) { job.cancelAndJoin() }
            assertTrue(call.isCanceled())
        } finally {
            proceed.countDown()
            client.dispatcher.executorService.shutdown()
            client.connectionPool.evictAll()
        }
    }
}
