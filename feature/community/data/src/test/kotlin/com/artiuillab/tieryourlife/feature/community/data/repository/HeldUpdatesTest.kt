package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.core.network.networkJson
import com.artiuillab.tieryourlife.feature.community.data.remote.api.ApproveUpdateDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.HeldQueueDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.HeldUpdatesApi
import com.artiuillab.tieryourlife.feature.community.data.remote.api.HeldVersionsDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.RefuseUpdateDto
import com.artiuillab.tieryourlife.feature.community.domain.model.Likelihood
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateDecision
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/** Proxy CONTRACT, Updates held for staff: the queue, and what a decision comes to. */
class HeldUpdatesTest {

    private val queue = """
        {"updates":[{"id":"p-1","revision":7,"submittedAt":1764400000000,
          "why":{"words":{"sexual":0.734},"pictures":[{"name":"c2","adult":"LIKELY","racy":"VERY_LIKELY","violence":"SOMETHING_NEW"}]},
          "before":{"id":"p-1","title":"Films","authorName":"","itemCount":3,"updatedAt":1,"anonymous":true,"collageUrl":"https://x/c.webp"},
          "after":{"id":"p-1","title":"Films 2","authorName":"","itemCount":4,"updatedAt":2,"anonymous":true,"previewImages":["https://x/1.webp"]},
          "publishedBy":{"uid":"u-1","name":"Ann"}},
         {"id":"p-2","revision":1,"submittedAt":1,"why":{"words":null,"pictures":[]},
          "before":{"id":"p-2","title":"Songs","authorName":"Bo","itemCount":1,"updatedAt":1},
          "after":{"id":"p-2","title":"Songs","authorName":"Bo","itemCount":2,"updatedAt":2},
          "publishedBy":null}]}
    """.trimIndent()

    @Test
    fun `the queue says why each waits and whose it is`() = runBlocking {
        val held = RetrofitHeldUpdates(Api(networkJson.decodeFromString(HeldQueueDto.serializer(), queue)))

        val (first, second) = held.queue().getOrThrow()

        assertEquals(7L, first.revision)
        assertEquals(0.734, first.why.wordsSexual!!, 0.0)
        val picture = first.why.pictures.single()
        assertEquals(Likelihood.Likely, picture.adult)
        assertEquals(Likelihood.VeryLikely, picture.racy)
        assertEquals(Likelihood.Unknown, picture.violence)
        assertEquals("https://tieryourlife.com/img/original/published/p-1/c2", picture.url)
        assertEquals("Ann", first.publishedBy)
        assertTrue(first.after.anonymous)
        assertEquals("https://x/c.webp", first.before.collageUrl)
        assertNull(second.why.wordsSexual)
        assertNull(second.publishedBy)
    }

    @Test
    fun `a decision sends the revision, and a newer Update is told apart from a failure`() = runBlocking {
        val api = Api(HeldQueueDto())
        val held = RetrofitHeldUpdates(api)

        assertEquals(UpdateDecision.Done, held.approve("p-1", 7))
        assertEquals(UpdateDecision.Done, held.refuse("p-1", "  Words in a card ", 7))
        api.failure = refusal(409)
        assertEquals(UpdateDecision.Changed, held.approve("p-1", 7))
        api.failure = refusal(404)
        assertEquals(UpdateDecision.Failed, held.refuse("p-1", "Why", 7))
        api.failure = IOException("offline")
        assertEquals(UpdateDecision.Failed, held.approve("p-1", 7))

        assertEquals(ApproveUpdateDto(7), api.approved.first().second)
        assertEquals(RefuseUpdateDto("Words in a card", 7), api.refused.first().second)
    }

    @Test
    fun `a picture's name stays one part of its address`() {
        assertEquals("https://tieryourlife.com/img/original/published/p-1/a%2Fb", originalOf("p-1", "a/b"))
    }

    private fun refusal(code: Int) = HttpException(Response.error<Any>(code, "{}".toResponseBody("application/json".toMediaType())))

    private class Api(private val waiting: HeldQueueDto) : HeldUpdatesApi {
        var failure: Exception? = null
        val approved = mutableListOf<Pair<String, ApproveUpdateDto>>()
        val refused = mutableListOf<Pair<String, RefuseUpdateDto>>()

        override suspend fun queue() = waiting

        override suspend fun versions(id: String): HeldVersionsDto = error("not read here")

        override suspend fun approve(id: String, body: ApproveUpdateDto) {
            failure?.let { throw it }
            approved += id to body
        }

        override suspend fun refuse(id: String, body: RefuseUpdateDto) {
            failure?.let { throw it }
            refused += id to body
        }
    }
}
