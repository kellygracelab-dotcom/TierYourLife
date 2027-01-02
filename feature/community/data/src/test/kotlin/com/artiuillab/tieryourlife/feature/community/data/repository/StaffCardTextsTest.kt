package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.core.network.ProxyModule
import com.artiuillab.tieryourlife.feature.community.data.remote.api.CommunityApi
import com.artiuillab.tieryourlife.feature.community.data.remote.api.HeldUpdatesApi
import com.artiuillab.tieryourlife.feature.community.data.remote.api.ListNotesApi
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Proxy CONTRACT §6: the words staff read before they decide, each on its card. */
class StaffCardTextsTest {

    private val answers = mutableMapOf<String, String>()
    private val asked = mutableListOf<Pair<String, String?>>()

    private val retrofit = ProxyModule.proxyRetrofit(
        "https://example.test/",
        OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            asked += request.url.encodedPath to request.header("X-TYL-Service")
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("-")
                .body(answers.getValue(request.url.encodedPath).toResponseBody("application/json".toMediaType())).build()
        }.build(),
    )
    private val texts = RetrofitStaffCardTexts(retrofit.create(CommunityApi::class.java), retrofit.create(ListNotesApi::class.java))
    private val held = RetrofitHeldUpdates(retrofit.create(HeldUpdatesApi::class.java))

    private fun list(version: Int) = """{"id":"p","title":"Films","authorName":"Ann","itemCount":2,"updatedAt":1,
        "tiers":[{"label":"S","colorLight":"#B03A32","colorDark":"#F1948C"},{"label":"A","colorLight":"#C06A25","colorDark":"#E9A867"}],
        "items":[{"title":"Alien","tierIndex":1},{"title":"Dune"},{"title":"Heat","tierIndex":0}],"notes":{"version":$version,"cards":[0,1]}}"""

    @Test
    fun `each text is on its card with its tier, and reading it is not an opening`() = runBlocking {
        answers["/lists/p"] = list(version = 4)
        answers["/lists/p/notes"] = """{"version":4,"notes":[{"at":0,"text":"Loud"},{"at":1,"text":"Sand"},{"at":9,"text":"Nowhere"}]}"""

        val read = texts.of("p").getOrThrow()

        assertEquals(listOf("Alien" to "Loud", "Dune" to "Sand"), read.map { it.card.title to it.text })
        assertEquals(listOf("A", null), read.map { it.tier?.label })
        assertEquals("starter", asked.first { it.first == "/lists/p" }.second)
        assertFalse("Loud" in read.toString())
    }

    @Test
    fun `a list changed between the two answers is not shown with the texts of another`() = runBlocking {
        answers["/lists/p"] = list(version = 4)
        answers["/lists/p/notes"] = """{"version":5,"notes":[{"at":0,"text":"Loud"}]}"""

        assertTrue(texts.of("p").isFailure)
    }

    @Test
    fun `of an Update only new and changed texts are read, a changed one beside the earlier`() = runBlocking {
        answers["/lists/admin/updates/p"] = """{"before":${list(4)},"after":${list(4)},"notes":{"before":[{"at":0,"text":"Quiet"}],
            "after":[{"at":0,"text":"Loud","was":"Quiet"},{"at":1,"text":"Same","was":"Same"},{"at":2,"text":"New","was":null}]}}"""

        val read = held.versions("p").getOrThrow().texts

        assertEquals(listOf(Triple("Alien", "Loud", "Quiet"), Triple("Heat", "New", null)), read.map { Triple(it.card.title, it.text, it.was) })
    }

    @Test
    fun `why an Update waits names its texts' score, or that they were not checked`() = runBlocking {
        fun update(id: String, why: String) = """{"id":"$id","revision":1,"submittedAt":1,"why":$why,
            "before":{"id":"$id","title":"Films","authorName":"Ann","itemCount":1,"updatedAt":1},"after":{"id":"$id","title":"Films","authorName":"Ann","itemCount":1,"updatedAt":1}}"""
        answers["/lists/admin/updates"] = """{"updates":[${update("a", """{"texts":{"sexual":0.81,"unchecked":false}}""")},
            ${update("b", """{"texts":{"sexual":null,"unchecked":true}}""")},${update("c", """{"texts":null}""")}]}"""

        val (scored, unchecked, other) = held.queue().getOrThrow().map { it.why.texts }

        assertEquals(0.81, scored?.sexual!!, 0.0)
        assertEquals(true, unchecked?.unchecked)
        assertNull(unchecked?.sexual)
        assertNull(other)
    }
}
