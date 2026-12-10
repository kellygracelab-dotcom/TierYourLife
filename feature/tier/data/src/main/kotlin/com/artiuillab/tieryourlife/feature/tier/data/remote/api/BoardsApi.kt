package com.artiuillab.tieryourlife.feature.tier.data.remote.api

import com.artiuillab.tieryourlife.core.network.ExpectedUser
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeepBoardRequestDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptBoardDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptBoardIndexDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptBoardRevisionDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Tag

/**
 * Writing answers with the whole response, not the body alone: a refused
 * write carries the board that was already there. The index and a removal
 * name whose they are: read as someone else, an index is that account's, and
 * what it lacks reads as gone (QA N-A1).
 */
interface BoardsApi {

    @GET("boards")
    suspend fun index(@Tag expectedUser: ExpectedUser, @Query("after") after: String? = null): KeptBoardIndexDto

    @GET("boards/{uid}")
    suspend fun board(@Path("uid") uid: String): KeptBoardDto

    @PUT("boards/{uid}")
    suspend fun keep(
        @Path("uid") uid: String,
        @Body request: KeepBoardRequestDto,
    ): Response<KeptBoardRevisionDto>

    @DELETE("boards/{uid}")
    suspend fun forget(@Path("uid") uid: String, @Query("removal") removal: String, @Tag expectedUser: ExpectedUser)
}

/** Why a board left the account, as its marker keeps it. */
object BoardRemoval {
    /** The person deleted it for good: every phone lets go of it. */
    const val FOREVER = "forever"

    /** Only the account's copy went: each phone keeps its own. */
    const val CLOUD = "cloud"
}
