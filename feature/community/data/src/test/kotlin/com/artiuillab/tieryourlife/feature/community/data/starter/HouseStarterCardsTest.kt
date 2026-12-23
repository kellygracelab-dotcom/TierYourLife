package com.artiuillab.tieryourlife.feature.community.data.starter

import com.artiuillab.tieryourlife.core.network.ProxyModule
import com.artiuillab.tieryourlife.feature.community.data.cache.FeedCacheDao
import com.artiuillab.tieryourlife.feature.community.data.cache.FeedCacheEntity
import com.artiuillab.tieryourlife.feature.community.data.remote.api.CommunityApi
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The House list popular cards come from: read under its own header, kept for a day. */
class HouseStarterCardsTest {

    private val asked = mutableListOf<Request>()
    private var code = 200
    private var now = 1_800_000_000_000L
    private val rows = mutableMapOf<String, FeedCacheEntity>()

    private val dao = object : FeedCacheDao {
        override suspend fun get(key: String) = rows[key]
        override suspend fun put(entity: FeedCacheEntity) {
            rows[entity.key] = entity
        }
        override suspend fun touch(key: String, at: Long) = Unit
        override suspend fun dropOpenedBefore(before: Long) = Unit
        override suspend fun drop(key: String) {
            rows -= key
        }
    }

    private val client = OkHttpClient.Builder().addInterceptor { chain ->
        asked += chain.request()
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("answer")
            .body((if (code == 200) BODY else "{}").toResponseBody("application/json".toMediaType())).build()
    }.build()
    private val cards = HouseStarterCards(ProxyModule.proxyRetrofit("https://example.test/", client).create(CommunityApi::class.java), dao) { now }

    @Test
    fun readUnderTheStarterHeader_andKeptForADay() = runBlocking {
        assertEquals(listOf("Portal"), cards.listFor("games")?.items?.map { it.title })
        assertEquals("/lists/dASUJSZvXBH3RnsV3kr1", asked.single().url.encodedPath)
        assertEquals("starter", asked.single().header("X-TYL-Service"))

        now += 23 * HOUR
        val kept = cards.listFor("games")
        assertEquals(1, asked.size)
        assertEquals("IGDB", kept?.items?.single()?.credit)

        now += 2 * HOUR
        cards.listFor("games")
        assertEquals(2, asked.size)
    }

    @Test
    fun aListTakenDown_takesItsCopyWithIt_andAnotherFailureSaysNothing() = runBlocking {
        cards.listFor("games")
        now += 25 * HOUR
        code = 503
        assertNull(cards.listFor("games"))
        assertEquals(1, rows.size)
        code = 404
        assertNull(cards.listFor("games"))
        assertTrue(rows.isEmpty())
    }

    @Test
    fun aThemeWithoutAList_isNotAskedAbout() = runBlocking {
        assertNull(cards.listFor("music"))
        assertTrue(asked.isEmpty())
    }

    private companion object {
        const val HOUR = 3_600_000L
        const val BODY = """{"id":"dASUJSZvXBH3RnsV3kr1","title":"Games","authorUid":"house","authorName":"TierYourLife","category":"games","itemCount":1,
            "updatedAt":1,"tiers":[{"label":"S","colorLight":"#B03A32","colorDark":"#F1948C"}],
            "items":[{"title":"Portal","imageUrl":"https://img.test/portal","credit":"IGDB","tierIndex":0}]}"""
    }
}
