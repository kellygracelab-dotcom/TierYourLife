package com.artiuillab.tieryourlife.feature.community.data.remote.api

import com.artiuillab.tieryourlife.core.network.ExpectedUser
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Tag

/** The words on published cards (proxy CONTRACT, card-text-public-2027-01-02). */
internal interface ListNotesApi {
    @GET("lists/{id}/notes")
    suspend fun read(@Path("id") id: String): ListNotesDto

    @GET("lists/{id}/notes")
    suspend fun readOwned(@Path("id") id: String, @Tag expectedUser: ExpectedUser): ListNotesDto

    @PUT("lists/{id}/notes")
    suspend fun change(@Path("id") id: String, @Body change: NotesChangeDto, @Tag expectedUser: ExpectedUser): NotesChoiceDto
}

/** To its author [hidden], [show] and [waiting] as well, and the cards by name. */
@Serializable
internal data class ListNotesDto(
    val version: Long = 0,
    val show: Boolean? = null,
    val hidden: List<String> = emptyList(),
    val notes: List<CardWordsDto> = emptyList(),
    val waiting: List<CardWordsDto>? = null,
) {
    override fun toString(): String = "ListNotesDto"
}

@Serializable
internal data class CardWordsDto(val at: Int = -1, val card: String? = null, val text: String = "") {
    override fun toString(): String = "CardWordsDto"
}

@Serializable
internal data class NotesChangeDto(
    val show: Boolean? = null,
    val hide: List<String>? = null,
    val unhide: List<String>? = null,
    val version: Long? = null,
)

@Serializable
internal data class NotesChoiceDto(val version: Long = 0, val show: Boolean? = null, val hidden: List<String> = emptyList())

/** On a publish: the words by the card's place among the request's items. */
@Serializable
data class NotesRequestDto(
    val show: Boolean? = null,
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val cards: List<NoteRequestDto> = emptyList(),
    val hide: List<String>? = null,
) {
    override fun toString(): String = "NotesRequestDto"
}

@Serializable
data class NoteRequestDto(val at: Int, val card: String, val text: String) {
    override fun toString(): String = "NoteRequestDto"
}

/** On a publish's answer: the places whose words went, or wait with the Update. */
@Serializable
data class NotesAnswerDto(val version: Long = 0, val show: Boolean? = null, val cards: List<Int> = emptyList(), val hidden: List<String> = emptyList())

/** On a list anybody opens: which cards have words. */
@Serializable
data class NotedCardsDto(val version: Long = 0, val cards: List<Int> = emptyList())
