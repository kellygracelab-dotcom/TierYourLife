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
internal data class HeldVersionsDto(val before: PublishedListDto, val after: PublishedListDto)

@Serializable
internal data class HeldWhyDto(val words: HeldWordsDto? = null, val pictures: List<EdgePictureDto> = emptyList())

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
