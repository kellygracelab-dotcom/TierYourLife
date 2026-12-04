package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.core.network.ProxyModule
import com.artiuillab.tieryourlife.feature.community.data.remote.api.CommunityApi
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.sync.OwnPictures
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

class UpdateResponseTimeTest {
    @Test fun reorderAndCatalogueAdditionEachUseOneUpdateEvenWhenTheProxyNeedsLonger() {
        val slowMillis = System.getenv("TYL_TEST_RESPONSE_MS")?.toLong() ?: 1_600L
        val baseMillis = if (slowMillis > 10_000) 10_000L else 1_000L
        val pictures = object : OwnPictures {
            override fun pictureIdOf(imageUrl: String?): String? = null
            override suspend fun sendNow(pictureIds: List<String>): Set<String> {
                assertTrue(pictureIds.isEmpty())
                return emptySet()
            }
        }
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val bodies = java.util.concurrent.CopyOnWriteArrayList<String>()
        server.createContext("/lists/test-list") { exchange ->
            exchange.use {
                val body = it.requestBody.bufferedReader().readText()
                bodies.add(body)
                if ("catalogue.jpg" in body) Thread.sleep(slowMillis)
                val response = """{"id":"test-list","revision":8}""".toByteArray()
                it.responseHeaders.add("Content-Type", "application/json")
                it.sendResponseHeaders(200, response.size.toLong())
                it.responseBody.use { stream -> stream.write(response) }
            }
        }
        server.start()
        try {
            val requestStart = AtomicLong()
            val gotHeaders = AtomicLong()
            val client = OkHttpClient.Builder()
                .readTimeout(baseMillis, TimeUnit.MILLISECONDS)
                .addNetworkInterceptor { chain ->
                    requestStart.set(System.nanoTime())
                    chain.proceed(chain.request()).also { gotHeaders.set(System.nanoTime()) }
                }.build()
            val api = ProxyModule.proxyRetrofit("http://127.0.0.1:${server.address.port}/", client).create(CommunityApi::class.java)
            val placed = TierItem(1, "Moved", null)
            val added = TierItem(2, "From search", "https://example.test/catalogue.jpg")
            val other = TierItem(3, "Kept", null)
            val row = Tier(1, "A", "#000000", "#FFFFFF", listOf(placed, other))
            val pool = Tier(2, "Pool", "#000000", "#FFFFFF", emptyList(), isPool = true)
            val board = TierList(1, "Test", listOf(row, pool), publishedId = "test-list", publishedRevision = 7)
            runBlocking {
                for (item in listOf(null, added)) {
                    val current = board.copy(tiers = listOf(row.copy(items = row.items.reversed()), pool.copy(items = listOfNotNull(item))))
                    val start = System.nanoTime()
                    val sent = ownedPublication(current, "test", { "test" }, pictures, api)
                    sent.fingerprintOf(current, pictures::pictureIdOf)
                    val finish = System.nanoTime()
                    assertEquals("test-list", sent.answer.id)
                    val phase = if (item == null) "reorder" else "catalogue"
                    val beforeSend = TimeUnit.NANOSECONDS.toMillis(requestStart.get() - start)
                    val wait = TimeUnit.NANOSECONDS.toMillis(gotHeaders.get() - requestStart.get())
                    val afterHeaders = TimeUnit.NANOSECONDS.toMillis(finish - gotHeaders.get())
                    println("$phase client-to-send=${beforeSend}ms send-to-headers=${wait}ms headers-to-result=${afterHeaders}ms")
                }
            }
            assertEquals(2, bodies.size)
            assertTrue(bodies.all { it.contains("\"baseRevision\":7") })
            assertTrue(bodies.all { it.indexOf("Kept") in 0 until it.indexOf("Moved") })
            assertTrue(bodies.last().contains("catalogue.jpg"))
        } finally {
            server.stop(0)
        }
    }
}
