package com.artiuillab.tieryourlife.feature.community.data.remote

import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityClock
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val ADDRESS = "https://tieryourlife.com/api/home"

/** As the site gave it on 24.12.2026, cut to what a phone reads. */
private const val ANSWER = """{"sections":[
{"id":"cars","name":"Cars","names":{},"pictureUrl":"https://tieryourlife.com/img/original/sections/cars/1","status":"approved","builtIn":false,"hidden":false,"rank":null,"approvedAt":1794500000000,"lists30d":13,"following":false},
{"id":"other","name":"Other","names":{},"pictureUrl":null,"status":"approved","builtIn":true,"hidden":false,"rank":8,"approvedAt":1,"lists30d":90,"following":false},
{"id":"games","name":"Games","names":{},"pictureUrl":"https://tieryourlife.com/img/original/sections/games/1","status":"approved","builtIn":true,"hidden":false,"rank":1,"approvedAt":1,"lists30d":4,"following":false},
{"id":"anime","name":"Anime","names":{},"pictureUrl":null,"status":"approved","builtIn":true,"hidden":false,"rank":0,"approvedAt":1,"lists30d":4,"following":false}],
"fresh":[{"id":"f1","title":"Fresh","names":{},"authorUid":"u","authorName":"Ann","anonymous":false,"category":"games","itemCount":9,"updatedAt":3}],
"popular":{"lists":[{"id":"p1","title":"Best pets","names":{"ru":"Лучшие домашние питомцы"},"authorUid":"","authorName":"","authorPhotoUrl":null,"anonymous":true,"tierCounts":[0,31],"category":"animals","itemCount":31,"coverImageUrl":null,"previewImages":[],"collageUrl":"https://tieryourlife.com/img/collage/p1.webp?v=1","tierColors":[],"topicId":null,"topicName":null,"updatedAt":2,"takeCount":0,"rankingCount":0,"basedOn":null,"featured":true}],"nextCursor":"p1"},
"at":1798131374000}"""

class SiteFirstScreensTest {

    private val asked = mutableListOf<Request>()
    private val clock = FakeCommunityClock(now = 1_000L)
    private var code = 200

    private fun screens(address: String? = ADDRESS) = SiteFirstScreens(
        OkHttpClient.Builder().addInterceptor { chain ->
            synchronized(asked) { asked += chain.request() }
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_2).code(code).message("").body(ANSWER.toResponseBody()).build()
        }.build(),
        clock,
        address,
    )

    @Test
    fun `everything the first screen needs is in one answer, the sections in the server's order`() = runBlocking {
        val screen = screens().get()!!

        assertEquals(listOf("anime", "games", "cars", "other"), screen.sections.map { it.id })
        assertEquals(listOf("f1"), screen.fresh.map { it.id })
        assertEquals(listOf("p1"), screen.popular.lists.map { it.id })
        assertTrue(screen.popular.lists.single().featured)
        assertEquals("p1", screen.popular.nextCursor)
        assertEquals(1_798_131_374_000L, screen.atMillis)
    }

    // The whole point: it waits for no token, and says nothing of who asks.
    @Test
    fun `it is asked with no token and once for everybody who waits`() = runBlocking {
        val screens = screens()
        assertNull(screens.ready)

        List(4) { async { screens.get() } }.awaitAll()

        val request = asked.single()
        assertEquals(ADDRESS, request.url.toString())
        assertEquals(emptySet<String>(), request.headers.names())
        assertEquals("p1", screens.ready?.popular?.lists?.single()?.id)
    }

    @Test
    fun `one that is old is asked for again, and a failure is no screen`() = runBlocking {
        val screens = screens()
        screens.get()
        clock.now += 11 * 60 * 1000L
        assertNull(screens.ready)

        code = 503
        assertNull(screens.get())
        assertEquals(2, asked.size)
        code = 200
        assertEquals("p1", screens.get()?.popular?.lists?.single()?.id)
    }

    @Test
    fun `a checkout with no site to ask asks nobody`() = runBlocking {
        assertNull(screens(address = null).get())
        assertTrue(asked.isEmpty())
    }
}
