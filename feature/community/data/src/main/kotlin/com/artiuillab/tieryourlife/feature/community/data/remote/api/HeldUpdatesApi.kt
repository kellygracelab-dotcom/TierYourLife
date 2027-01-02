package com.artiuillab.tieryourlife.feature.community.data.remote.api

import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedListDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedListSummaryDto
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/** Updates held for staff (proxy CONTRACT, Updates held for staff). */
internal interface HeldUpdatesApi {
    @GET("lists/admin/updates")
    suspend fun queue(): HeldQueueDto

    @GET("lists/admin/updates/{id}")
    suspend fun versions(@Path("id") id: String): HeldVersionsDto

    @POST("lists/admin/updates/{id}/approve")
    suspend fun approve(@Path("id") id: String, @Body body: ApproveUpdateDto)

    @POST("lists/admin/updates/{id}/refuse")
    suspend fun refuse(@Path("id") id: String, @Body body: RefuseUpdateDto)
}

@Serializable
internal data class HeldQueueDto(val updates: List<HeldUpdateDto> = emptyList())

@Serializable
internal data class HeldUpdateDto(
    val id: String,
    val revision: Long = 0,
    val submittedAt: Long = 0,
    val why: HeldWhyDto? = null,
    val before: PublishedListSummaryDto,
    val after: PublishedListSummaryDto,
    val publishedBy: PublishedByDto? = null,
)

@Serializable
internal data class HeldVersionsDto(val before: PublishedListDto, val after: PublishedListDto, val notes: HeldNotesDto? = null)

/** The words on the Update's cards, by place, each beside what everybody reads there now. */
@Serializable
internal data class HeldNotesDto(val after: List<HeldNoteDto> = emptyList()) {
    override fun toString(): String = "HeldNotesDto"
}

@Serializable
internal data class HeldNoteDto(val at: Int = -1, val text: String = "", val was: String? = null) {
    override fun toString(): String = "HeldNoteDto"
}

@Serializable
internal data class HeldWhyDto(val words: HeldWordsDto? = null, val pictures: List<EdgePictureDto> = emptyList(), val texts: HeldTextsDto? = null)

@Serializable
internal data class HeldTextsDto(val sexual: Double? = null, val unchecked: Boolean = false)

@Serializable
internal data class HeldWordsDto(val sexual: Double? = null)

@Serializable
internal data class EdgePictureDto(
    val name: String = "",
    val adult: String = "",
    val racy: String = "",
    val violence: String = "",
)

@Serializable
internal data class PublishedByDto(val uid: String = "", val name: String = "")

@Serializable
internal data class ApproveUpdateDto(val revision: Long)

@Serializable
internal data class RefuseUpdateDto(val reason: String, val revision: Long)
