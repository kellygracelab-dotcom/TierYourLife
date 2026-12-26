package com.artiuillab.tieryourlife.core.network

import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test

class SiteAppCheckInterceptorTest {

    // The site refuses a POST whose token it has seen before (401 APP_UNVERIFIED).
    @Test
    fun everyPost_hasATokenOfItsOwn_andTheRestShareTheUsual() {
        var fresh = 0
        val sent = mutableListOf<String?>()
        val client = OkHttpClient.Builder()
            .addInterceptor(SiteAppCheckInterceptor(usual = { "usual" }, once = { "once-${++fresh}" }))
            .addInterceptor { chain ->
                sent += chain.request().header(APP_CHECK_HEADER)
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK").body("".toResponseBody()).build()
            }
            .build()

        listOf("POST", "PUT", "POST", "DELETE").forEach { method ->
            client.newCall(Request.Builder().url("https://site.test/api/rank").method(method, "{}".toRequestBody()).build()).execute().close()
        }

        assertEquals(listOf("once-1", "usual", "once-2", "usual"), sent)
    }
}
