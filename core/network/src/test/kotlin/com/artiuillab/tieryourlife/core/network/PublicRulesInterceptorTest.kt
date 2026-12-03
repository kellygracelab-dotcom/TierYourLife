package com.artiuillab.tieryourlife.core.network

import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Codex AD08, Play §2.1: nothing of one's own goes public before the rules are accepted, and after, the same request goes. */
class PublicRulesInterceptorTest {

    private class Gate(var accepts: Boolean = true, var acceptsWhenRefused: Boolean = true) : PublicRulesGate {
        var asked = 0
        var refusals = 0

        override suspend fun ensureAccepted(): Boolean {
            asked++
            return accepts
        }

        override suspend fun refused(): Boolean {
            refusals++
            return acceptsWhenRefused
        }
    }

    /** The proxy, answering in turn; each body it was sent is kept. */
    private class Proxy(vararg val answers: Pair<Int, String>) : Interceptor {
        val bodies = mutableListOf<String>()

        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            bodies += request.body?.let { body -> Buffer().also { body.writeTo(it) }.readUtf8() }.orEmpty()
            val (code, body) = answers[(bodies.size - 1).coerceAtMost(answers.size - 1)]
            return Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("")
                .body(body.toResponseBody(JSON))
                .build()
        }
    }

    private fun client(gate: Gate, proxy: Proxy) = OkHttpClient.Builder()
        .addInterceptor(PublicRulesInterceptor { gate })
        .addInterceptor(proxy)
        .build()

    private fun post(path: String) = Request.Builder().url("$BASE$path").post("""{"title":"Films"}""".toRequestBody(JSON)).build()

    @Test
    fun aDeclinedPublish_goesNowhere() {
        val gate = Gate(accepts = false)
        val proxy = Proxy(200 to "{}")

        val thrown = runCatching { client(gate, proxy).newCall(post("lists")).execute() }.exceptionOrNull()

        assertTrue(thrown is RulesNotAccepted)
        assertTrue(proxy.bodies.isEmpty())
    }

    @Test
    fun aRefusalForTheRules_isAskedAbout_andTheSameRequestGoesAgain() {
        val gate = Gate()
        val proxy = Proxy(403 to """{"error":"x","code":"RULES_NOT_ACCEPTED"}""", 200 to """{"id":"l1"}""")

        val answer = client(gate, proxy).newCall(post("lists/l1")).execute()

        assertEquals(200, answer.code)
        assertEquals(1, gate.refusals)
        assertEquals(listOf("""{"title":"Films"}""", """{"title":"Films"}"""), proxy.bodies)
    }

    @Test
    fun aRefusalDeclinedAgain_isNotSentAgain() {
        val gate = Gate(acceptsWhenRefused = false)
        val proxy = Proxy(403 to """{"code":"RULES_NOT_ACCEPTED"}""")

        val thrown = runCatching { client(gate, proxy).newCall(post("lists")).execute() }.exceptionOrNull()

        assertTrue(thrown is RulesNotAccepted)
        assertEquals(1, proxy.bodies.size)
    }

    @Test
    fun anotherRefusal_isLeftToItsCaller() {
        val gate = Gate()
        val proxy = Proxy(403 to """{"code":"BANNED"}""")

        assertEquals(403, client(gate, proxy).newCall(post("lists")).execute().code)
        assertEquals(0, gate.refusals)
    }

    @Test
    fun readsAndPrivateWrites_areNeverAsked() {
        val gate = Gate(accepts = false)
        val proxy = Proxy(200 to "{}")
        val client = client(gate, proxy)

        client.newCall(Request.Builder().url("${BASE}lists/l1").build()).execute()
        client.newCall(post("lists/classify")).execute()
        client.newCall(post("lists/l1/report")).execute()
        client.newCall(post("lists/report")).execute()
        client.newCall(post("lists/stats")).execute()
        client.newCall(post("lists/search-misses")).execute()
        client.newCall(post("lists/follow/u1")).execute()
        client.newCall(Request.Builder().url("${BASE}boards/started/l1").put("{}".toRequestBody(JSON)).build()).execute()

        assertEquals(0, gate.asked)
    }

    /** 03.12, Play 678: the counts sent at every start asked a person who had done nothing for the rules. */
    @Test
    fun theUsageCountsAtTheStart_neverAsk() {
        val gate = Gate(accepts = false)
        val proxy = Proxy(200 to "{}")

        assertEquals(200, client(gate, proxy).newCall(post("lists/stats")).execute().code)
        assertEquals(0, gate.asked)
    }

    @Test
    fun theContractsPublicRoutes_areKnown_underAnyPrefix() {
        fun public(method: String, path: String) = Request.Builder()
            .url("http://10.0.2.2:5001/demo/europe-west1/$path")
            .method(method, if (method == "GET") null else "{}".toRequestBody(JSON))
            .build()
            .isPublicContribution()

        assertTrue(public("POST", "lists"))
        assertTrue(public("POST", "lists/l1"))
        assertTrue(public("PUT", "lists/l1/rankings/mine"))
        assertTrue(public("PATCH", "lists"))
        assertTrue(public("POST", "lists/topics"))
        assertTrue(public("POST", "lists/sections/proposals"))
        assertFalse(public("PUT", "lists/l1/rankings/u1/like"))
        assertFalse(public("POST", "lists/face/p1"))
        assertFalse(public("POST", "lists/stats"))
        assertFalse(public("DELETE", "lists/l1"))
        assertFalse(public("GET", "lists/sections/proposals"))
    }

    private companion object {
        const val BASE = "http://proxy.test/"
        val JSON = "application/json".toMediaType()
    }
}
