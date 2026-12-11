package com.artiuillab.tieryourlife.feature.push.data.remote

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.HTTP
import retrofit2.http.PUT

/** This phone's token, by the account signed in on it (CONTRACT.md, «A device's token»). */
interface PushApi {
    @PUT("lists/push/token")
    suspend fun register(@Body request: PushTokenDto): PushRegisteredDto

    @HTTP(method = "DELETE", path = "lists/push/token", hasBody = true)
    suspend fun forget(@Body request: ForgetTokenDto)
}

@Serializable
data class PushTokenDto(
    val token: String,
    val platform: String = "android",
    val lang: String,
    val channels: PushChannelsDto,
)

@Serializable
data class PushChannelsDto(val admin: Boolean, val askedFor: Boolean, val news: Boolean)

@Serializable
data class PushRegisteredDto(val ok: Boolean = false, val admin: Boolean = false)

@Serializable
data class ForgetTokenDto(val token: String)
