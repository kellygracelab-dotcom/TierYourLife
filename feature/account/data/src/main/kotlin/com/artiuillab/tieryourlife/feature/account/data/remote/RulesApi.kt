package com.artiuillab.tieryourlife.feature.account.data.remote

import com.artiuillab.tieryourlife.core.network.ExpectedUser
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.PUT
import retrofit2.http.Tag

/** Proxy CONTRACT.md, boards, "Rules for public content": the version accepted, read with [SettingsApi.settings]. */
interface RulesApi {
    /** For the account that was shown them: accepted after a switch would be accepted for someone else. */
    @PUT("boards/settings/rules")
    suspend fun accept(@Body body: AcceptRulesDto, @Tag expectedUser: ExpectedUser): Response<RulesDto>
}

/** The rules in force, what the account accepted, and whether public contributions need them yet. */
@Serializable
data class RulesDto(
    val version: String = "",
    val acceptedVersion: String? = null,
    val acceptedAt: Long? = null,
    val required: Boolean = false,
)

@Serializable
data class AcceptRulesDto(val version: String)
