package com.goldeniptv.player.data.xtream

import com.goldeniptv.player.data.model.XtreamCredentials
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class DirectAuthenticationTest {
    private val source = XtreamCredentials("https://example.invalid", "viewer", "demo")
    private fun api(body: String, status: Int = 200) = XtreamApi(OkHttpClient.Builder().addInterceptor { chain ->
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
            .code(status).message("fixture").body(body.toResponseBody()).build()
    }.build())
    private fun denied(body: String, status: Int = 200) {
        assertThrows(IOException::class.java) {
            runBlocking { api(body,status).authenticate(source, requireExplicitAuth = true) }
        }
    }
    @Test fun activeAccountAllowed() = runBlocking {
        assertEquals("Active", api("""{"user_info":{"auth":1,"status":"Active"}}""")
            .authenticate(source, requireExplicitAuth = true).status)
    }
    @Test fun missingAuthorizationRejected() = denied("""{"user_info":{"status":"Active"}}""")
    @Test fun deniedAuthorizationRejected() = denied("""{"user_info":{"auth":0,"status":"Active"}}""")
    @Test fun missingStatusRejected() = denied("""{"user_info":{"auth":1}}""")
    @Test fun expiredAccountRejected() = denied("""{"user_info":{"auth":1,"status":"Active","exp_date":"1000000000"}}""")
    @Test fun disabledAccountRejected() = denied("""{"user_info":{"auth":1,"status":"Disabled"}}""")
    @Test fun forbiddenNotTreatedAsSuccess() = denied("""{"user_info":{"auth":1,"status":"Active"}}""",403)
    @Test fun htmlRejected() = denied("<html>Forbidden</html>")
}
