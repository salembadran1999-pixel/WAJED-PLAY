package com.goldeniptv.player.data.portal

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class WajedPortalClient {

    companion object {
        private const val PAGE_URL =
            "https://goldenrq.xyz/rq/rq1/wj1.php?client=1"
    }

    private val cookies = PortalCookieJar()

    private val client = OkHttpClient.Builder()
        .cookieJar(cookies)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var csrfToken: String = ""

    private val jsonType =
        "application/json; charset=utf-8".toMediaType()

    private fun actionUrl(action: String): String {
        val base = PAGE_URL.toHttpUrl()
        return base.newBuilder()
            .addQueryParameter("action", action)
            .build()
            .toString()
    }

    suspend fun initialize(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(PAGE_URL)
            .header("Accept", "text/html")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Portal page HTTP ${response.code}")
            }

            val html = response.body?.string().orEmpty()

            val match = Regex(
                """<meta\s+name=["']csrf-token["']\s+content=["']([^"']+)["']""",
                RegexOption.IGNORE_CASE
            ).find(html)

            csrfToken = match?.groupValues?.get(1)
                ?: throw IOException("Portal CSRF token was not found")

            csrfToken.isNotBlank()
        }
    }

    suspend fun login(
        username: String,
        password: String
    ): JSONObject = withContext(Dispatchers.IO) {

        require(username.isNotBlank()) { "Username is required" }
        require(password.isNotBlank()) { "Password is required" }

        if (csrfToken.isBlank()) {
            initialize()
        }

        val payload = JSONObject()
            .put("username", username.trim())
            .put("password", password)

        val request = Request.Builder()
            .url(actionUrl("client_login"))
            .header("Accept", "application/json")
            .header("X-CSRF-Token", csrfToken)
            .post(payload.toString().toRequestBody(jsonType))
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()

            val result = runCatching {
                JSONObject(body)
            }.getOrElse {
                throw IOException("Invalid portal login response")
            }

            if (!response.isSuccessful || !result.optBoolean("ok")) {
                throw IOException(
                    result.optString("message")
                        .ifBlank { "Portal login failed (HTTP ${response.code})" }
                )
            }

            result
        }
    }

    suspend fun checkSession(): JSONObject =
        requestJson("client_check")

    suspend fun requestJson(
        action: String,
        payload: JSONObject? = null
    ): JSONObject = withContext(Dispatchers.IO) {

        val builder = Request.Builder()
            .url(actionUrl(action))
            .header("Accept", "application/json")

        if (payload == null) {
            builder.get()
        } else {
            builder
                .header("X-CSRF-Token", csrfToken)
                .post(payload.toString().toRequestBody(jsonType))
        }

        client.newCall(builder.build()).execute().use { response ->
            val body = response.body?.string().orEmpty()

            val result = runCatching {
                JSONObject(body)
            }.getOrElse {
                throw IOException("Invalid response from portal")
            }

            if (!response.isSuccessful) {
                throw IOException("Portal HTTP ${response.code}")
            }

            result
        }
    }

    fun clearSession() {
        cookies.clear()
        csrfToken = ""
    }

    private class PortalCookieJar : CookieJar {

        private val stored = mutableListOf<Cookie>()

        @Synchronized
        override fun saveFromResponse(
            url: HttpUrl,
            cookies: List<Cookie>
        ) {
            cookies.forEach { incoming ->
                stored.removeAll {
                    it.name == incoming.name &&
                    it.domain == incoming.domain &&
                    it.path == incoming.path
                }
                if (incoming.expiresAt > System.currentTimeMillis()) {
                    stored.add(incoming)
                }
            }
        }

        @Synchronized
        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val now = System.currentTimeMillis()
            stored.removeAll { it.expiresAt <= now }
            return stored.filter { it.matches(url) }
        }

        @Synchronized
        fun clear() {
            stored.clear()
        }
    }
}
