package com.artiuillab.tieryourlife.feature.community.data.starter

import com.artiuillab.tieryourlife.core.network.ProxyModule
import com.artiuillab.tieryourlife.feature.community.data.remote.api.CommunityApi
import com.artiuillab.tieryourlife.feature.community.domain.FakeOpenedLists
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

class QuietOriginalListsTest {
    private val asked = mutableListOf<Request>()
    private var code = 200
    private val opened = FakeOpenedLists()
    private val client = OkHttpClient.Builder().addInterceptor { chain ->
        asked += chain.request()
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("answer")
            .body((if (code == 200) BODY else "{}").toResponseBody("application/json".toMediaType())).build()
    }.build()
    private val lists = QuietOriginalLists(ProxyModule.proxyRetrofit("https://example.test/", client).create(CommunityApi::class.java), opened)

    @Test
    fun readForItsWords_theListIsNotOpenedByAnybody() = runBlocking {
        val list = requireNotNull(lists.now("films"))
        assertEquals("Дюна", list.translations.t("uk", "Dune"))
        assertEquals("starter", asked.single().header("X-TYL-Service"))
        assertTrue("nor kept as one the reader opened", opened.kept.isEmpty())
    }

    @Test
    fun goneOrOutOfReach_itSaysNothing_andWhatThePhoneSawIsAskedOfThePhone() = runBlocking {
        val seen = requireNotNull(lists.now("films"))
        code = 404
        assertNull(lists.now("films"))
        opened.keep(seen)
        assertEquals(seen, lists.lastSeen("films"))
        assertEquals(2, asked.size)
    }

    private companion object {
        const val BODY = """{"id":"films","title":"Films","authorUid":"house","authorName":"TierYourLife","category":"film_tv","itemCount":1,
            "updatedAt":1,"tiers":[{"label":"S","colorLight":"#B03A32","colorDark":"#F1948C"}],
            "items":[{"title":"Dune","imageUrl":"https://img.test/dune","tierIndex":0}],"translations":{"uk":{"Dune":"Дюна"}}}"""
    }
}
