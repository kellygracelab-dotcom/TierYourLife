package com.artiuillab.tieryourlife.feature.community.data.remote.api

import com.artiuillab.tieryourlife.feature.community.data.remote.dto.TopicDto
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** The admin's Pictures tab (Proxy CONTRACT: picture-checks, `PATCH /lists/sections/{id}` and `/lists/topics/{id}`). */
internal interface AdminPicturesApi {
    @GET("lists/topics")
    suspend fun topics(
        @Query("section") section: String,
        @Query("limit") limit: Int,
        @Query("cursor") cursor: String? = null,
    ): TopicPageDto

    @POST("lists/admin/picture-checks")
    suspend fun check(@Body body: PictureChecksAskDto): PictureChecksDto

    @PATCH("lists/sections/{id}")
    suspend fun changeSection(@Path("id") id: String, @Body body: JsonObject)

    @PATCH("lists/topics/{id}")
    suspend fun changeTopic(@Path("id") id: String, @Body body: JsonObject)
}

@Serializable
internal data class TopicPageDto(val topics: List<TopicDto> = emptyList(), val nextCursor: String? = null)

@Serializable
internal data class PictureChecksAskDto(val urls: List<String>)

@Serializable
internal data class PictureCheckDto(val dim: Boolean = false, val narrow: Boolean = false)

@Serializable
internal data class PictureCheckRowDto(val url: String, val check: PictureCheckDto? = null)

@Serializable
internal data class PictureChecksDto(val checks: List<PictureCheckRowDto> = emptyList())
