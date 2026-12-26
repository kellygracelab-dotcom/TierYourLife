package com.artiuillab.tieryourlife.feature.community.data.remote.api

import com.artiuillab.tieryourlife.core.network.ExpectedUser
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.ClaimTokenDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.KeptCardsDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.LinkBodyDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.MadeLinkDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.MyLinksDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.SharedCardsDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.SharedRankingDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Tag

/** The site's links to one placing (CONTRACT.md, "Rankings"). */
internal interface RankingLinksApi {
    @GET("api/rank/{code}")
    suspend fun open(@Path("code") code: String): SharedRankingDto

    /** The account's links, wherever they were made. */
    @GET("api/me/rankings")
    suspend fun mine(@Tag expectedUser: ExpectedUser?): MyLinksDto

    @POST("api/rank")
    suspend fun make(@Body body: LinkBodyDto, @Tag expectedUser: ExpectedUser?): MadeLinkDto

    @PUT("api/rank/{code}")
    suspend fun change(@Path("code") code: String, @Body body: LinkBodyDto, @Tag expectedUser: ExpectedUser?)

    /** A guest's link becomes the account's. */
    @PATCH("api/rank/{code}")
    suspend fun claim(@Path("code") code: String, @Body token: ClaimTokenDto, @Tag expectedUser: ExpectedUser?)

    @HTTP(method = "DELETE", path = "api/rank/{code}", hasBody = true)
    suspend fun turnOff(@Path("code") code: String, @Body token: ClaimTokenDto, @Tag expectedUser: ExpectedUser?)
}

/** The proxy's half: a link's own cards, checked and copied there (CONTRACT.md, "A shared link's own cards"). */
internal interface SharedCardsApi {
    @PUT("lists/{id}/shared-cards/mine")
    suspend fun keep(@Path("id") listId: String, @Body cards: SharedCardsDto, @Tag expectedUser: ExpectedUser?): KeptCardsDto
}
