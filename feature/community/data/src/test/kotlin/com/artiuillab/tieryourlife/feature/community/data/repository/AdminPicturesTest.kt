package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.core.network.networkJson
import com.artiuillab.tieryourlife.feature.community.data.remote.api.AdminPicturesApi
import com.artiuillab.tieryourlife.feature.community.data.remote.api.PictureChecksAskDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.PictureChecksDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.TopicPageDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.TopicDto
import com.artiuillab.tieryourlife.feature.community.domain.model.PictureChange
import com.artiuillab.tieryourlife.feature.community.domain.model.PictureLook
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Proxy CONTRACT: the tab «Pictures», `PATCH /lists/sections/{id}` and `/lists/topics/{id}`. */
class AdminPicturesTest {

    @Test
    fun `a section's topics come page after page, approved only, each once`() = runBlocking<Unit> {
        val api = Api(
            pages = mapOf(
                null to TopicPageDto(listOf(topic("a"), topic("b", "pending")), nextCursor = "9:b"),
                "9:b" to TopicPageDto(listOf(topic("b"), topic("c")), nextCursor = null),
            ),
        )

        val topics = RetrofitAdminPictures(api).topicsOf("games").getOrThrow()

        assertEquals(listOf("a", "c"), topics.map { it.id })
        assertEquals(listOf(null, "9:b"), api.cursors)
    }

    @Test
    fun `pictures are looked at sixty at a time, and one the server does not keep has no look`() = runBlocking<Unit> {
        val urls = (1..61).map { "https://tieryourlife.com/img/original/topics/t/$it" }
        val api = Api()

        val looks = RetrofitAdminPictures(api).lookAt(urls + urls.first()).getOrThrow()

        assertEquals(listOf(60, 1), api.asked.map { it.urls.size })
        assertEquals(PictureLook(dim = true, narrow = false), looks[urls[0]])
        assertNull(looks[urls[1]])
    }

    @Test
    fun `a section's new picture goes with its focus, and a kept one sends the focus alone, null for the centre`() = runBlocking<Unit> {
        val api = Api()
        val pictures = RetrofitAdminPictures(api)

        pictures.changeSection("birds", PictureChange("p1", link = "https://commons.wikimedia.org/x", focus = CoverFocus(0.2f, 0.3f, 1f))).getOrThrow()
        pictures.changeSection("birds", PictureChange(null, link = null, focus = null)).getOrThrow()

        assertEquals("""{"pictureId":"p1","pictureFocus":{"x":0.2,"y":0.3,"zoom":1.0}}""", api.sent[0].toString())
        assertEquals("""{"pictureFocus":null}""", api.sent[1].toString())
    }

    @Test
    fun `a topic's found picture names the page it came from for its credit`() = runBlocking<Unit> {
        val api = Api()

        RetrofitAdminPictures(api).changeTopic("t", PictureChange("p2", link = "https://www.themoviedb.org/movie/11", focus = null)).getOrThrow()

        assertEquals(
            """{"pictureId":"p2","pictureAttribution":{"link":"https://www.themoviedb.org/movie/11"},"pictureFocus":null}""",
            api.sent.single().toString(),
        )
    }

    private fun topic(id: String, status: String = "approved") = TopicDto(id = id, name = id.uppercase(), section = "games", status = status)

    private class Api(private val pages: Map<String?, TopicPageDto> = emptyMap()) : AdminPicturesApi {
        val cursors = mutableListOf<String?>()
        val asked = mutableListOf<PictureChecksAskDto>()
        val sent = mutableListOf<JsonObject>()

        override suspend fun topics(section: String, limit: Int, cursor: String?): TopicPageDto {
            cursors += cursor
            return pages.getValue(cursor)
        }

        override suspend fun check(body: PictureChecksAskDto): PictureChecksDto {
            asked += body
            val rows = body.urls.mapIndexed { index, url ->
                if (index == 0) {
                    """{"url":"$url","check":{"width":1600,"height":1000,"luminance":0.1,"dim":true,"narrow":false,"ok":false}}"""
                } else {
                    """{"url":"$url","check":null,"why":"not_ours"}"""
                }
            }
            return networkJson.decodeFromString(PictureChecksDto.serializer(), """{"checks":[${rows.joinToString(",")}]}""")
        }

        override suspend fun changeSection(id: String, body: JsonObject) {
            sent += body
        }

        override suspend fun changeTopic(id: String, body: JsonObject) {
            sent += body
        }
    }
}
