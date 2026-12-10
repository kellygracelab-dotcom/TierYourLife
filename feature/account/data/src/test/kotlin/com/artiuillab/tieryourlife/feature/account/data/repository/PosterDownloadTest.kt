package com.artiuillab.tieryourlife.feature.account.data.repository

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.net.InetSocketAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.system.measureTimeMillis

/** Codex AD39: a poster for a face is fetched within a time and a size, and nothing half-written stays behind. */
class PosterDownloadTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply { start() }
    private val released = CountDownLatch(1)
    private val limits = PosterLimits(connectMs = 2_000, readMs = 2_000, wholeMs = 1_000, mostBytes = 1_000)

    @After
    fun stop() {
        released.countDown()
        server.stop(0)
    }

    private fun serve(handler: (HttpExchange) -> Unit): String {
        server.createContext("/poster") { exchange -> runCatching { handler(exchange) }.also { exchange.close() } }
        return "http://127.0.0.1:${server.address.port}/poster"
    }

    private fun leftBehind() = folder.root.listFiles().orEmpty().toList()

    @Test
    fun anOrdinaryPoster_arrivesWhole() = runBlocking {
        val bytes = ByteArray(800) { it.toByte() }
        val address = serve {
            it.sendResponseHeaders(200, bytes.size.toLong())
            it.responseBody.write(bytes)
        }

        val file = fetchPoster(address, folder.root, limits)

        assertArrayEquals(bytes, file.readBytes())
    }

    @Test
    fun aPosterSaidToBeTooLarge_isRefusedBeforeReading() = runBlocking {
        val address = serve {
            it.sendResponseHeaders(200, 5_000)
            it.responseBody.write(ByteArray(5_000))
        }

        val failure = runCatching { fetchPoster(address, folder.root, limits) }.exceptionOrNull()

        assertTrue(failure is IOException)
        assertEquals(emptyList<Any>(), leftBehind())
    }

    @Test
    fun aPosterTooLargeWithoutSaying_isRefusedPartWay_andItsFileGoes() = runBlocking {
        // Chunked: the size is not said up front.
        val address = serve {
            it.sendResponseHeaders(200, 0)
            repeat(10) { _ -> it.responseBody.write(ByteArray(500)) }
        }

        val failure = runCatching { fetchPoster(address, folder.root, limits) }.exceptionOrNull()

        assertTrue(failure is IOException)
        assertEquals(emptyList<Any>(), leftBehind())
    }

    @Test
    fun aPosterBrokenOffMidway_leavesNoFile() = runBlocking {
        val address = serve {
            it.sendResponseHeaders(200, 900)
            it.responseBody.write(ByteArray(300))
            it.responseBody.flush()
        }

        val failure = runCatching { fetchPoster(address, folder.root, limits) }.exceptionOrNull()

        assertTrue(failure is IOException)
        assertEquals(emptyList<Any>(), leftBehind())
    }

    @Test
    fun aServerTricklingSlowerThanTheWholeLimit_isGivenUpOnInTime() = runBlocking {
        val address = serve { exchange ->
            exchange.sendResponseHeaders(200, 0)
            repeat(20) {
                exchange.responseBody.write(ByteArray(10))
                exchange.responseBody.flush()
                released.await(200, TimeUnit.MILLISECONDS)
            }
        }

        var failure: Throwable? = null
        val took = measureTimeMillis { failure = runCatching { fetchPoster(address, folder.root, limits) }.exceptionOrNull() }

        assertTrue("$failure", failure is IOException)
        assertTrue("took $took ms", took < limits.wholeMs + SLACK_MS)
        assertEquals(emptyList<Any>(), leftBehind())
    }

    @Test
    fun cancelledWhileTheServerSaysNothing_letsGoAtOnce_andLeavesNoFile() = runBlocking {
        val address = serve { exchange ->
            exchange.sendResponseHeaders(200, 900)
            exchange.responseBody.write(ByteArray(100))
            exchange.responseBody.flush()
            released.await(10, TimeUnit.SECONDS)
        }
        val patient = limits.copy(readMs = 10_000, wholeMs = 10_000)

        val fetching = async(Dispatchers.IO) { fetchPoster(address, folder.root, patient) }
        delay(300)
        val took = measureTimeMillis {
            fetching.cancel()
            runCatching { fetching.await() }
        }

        assertTrue("took $took ms", took < SLACK_MS)
        assertEquals(emptyList<Any>(), leftBehind())
    }

    private companion object {
        const val SLACK_MS = 1_500L
    }
}
