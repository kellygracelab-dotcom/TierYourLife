package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.feature.community.data.remote.api.AdminPicturesApi
import com.artiuillab.tieryourlife.feature.community.data.remote.api.PictureChecksAskDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.toJson
import com.artiuillab.tieryourlife.feature.community.domain.model.PictureChange
import com.artiuillab.tieryourlife.feature.community.domain.model.PictureLook
import com.artiuillab.tieryourlife.feature.community.domain.model.Topic
import com.artiuillab.tieryourlife.feature.community.domain.model.TopicStatus
import com.artiuillab.tieryourlife.feature.community.domain.repository.AdminPictures
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

/** The server takes at most this many addresses to look at in one go. */
internal const val LOOKS_AT_ONCE = 60
private const val TOPICS_PAGE = 50
private const val TOPIC_PAGES_MAX = 20

@Singleton
internal class RetrofitAdminPictures @Inject constructor(private val api: AdminPicturesApi) : AdminPictures {

    override suspend fun topicsOf(section: String): Result<List<Topic>> = runSuspendCatching {
        val topics = LinkedHashMap<String, Topic>()
        var cursor: String? = null
        for (page in 0 until TOPIC_PAGES_MAX) {
            val answer = api.topics(section, TOPICS_PAGE, cursor)
            answer.topics.forEach { topics.putIfAbsent(it.id, it.toDomain()) }
            val next = answer.nextCursor
            if (next == null || next == cursor) break
            cursor = next
        }
        topics.values.filter { it.status == TopicStatus.Approved }
    }

    override suspend fun lookAt(urls: List<String>): Result<Map<String, PictureLook?>> = runSuspendCatching {
        urls.distinct().chunked(LOOKS_AT_ONCE).flatMap { part ->
            api.check(PictureChecksAskDto(part)).checks.map { row -> row.url to row.check?.let { PictureLook(it.dim, it.narrow) } }
        }.toMap()
    }

    override suspend fun changeSection(id: String, change: PictureChange): Result<Unit> = runSuspendCatching {
        api.changeSection(id, change.toBody(credit = false))
    }

    override suspend fun changeTopic(id: String, change: PictureChange): Result<Unit> = runSuspendCatching {
        api.changeTopic(id, change.toBody(credit = true))
    }
}

/** The focus always goes, null for the centre; a picture only when it is new, and a topic's with the page it was found on. */
internal fun PictureChange.toBody(credit: Boolean): JsonObject = buildJsonObject {
    pictureId?.let { id ->
        put("pictureId", id)
        link?.takeIf { credit }?.let { page -> put("pictureAttribution", buildJsonObject { put("link", page) }) }
    }
    put("pictureFocus", focus.toJson())
}
