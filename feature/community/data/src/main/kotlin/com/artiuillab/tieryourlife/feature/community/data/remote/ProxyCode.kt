package com.artiuillab.tieryourlife.feature.community.data.remote

import com.artiuillab.tieryourlife.core.network.networkJson
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.OwnCardsDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedListDto
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.HttpException
import java.net.HttpURLConnection.HTTP_FORBIDDEN

private const val TARGET_IS_MODERATOR = "TARGET_IS_MODERATOR"

@Serializable
private data class CodedRefusalDto(
    @SerialName("code") val code: String? = null,
    @SerialName("detail") val detail: String? = null,
    @SerialName("error") val error: String? = null,
    @SerialName("because") val because: String? = null,
    @SerialName("revision") val revision: Long? = null,
    @SerialName("outcome") val outcome: String? = null,
    @SerialName("published") val published: PublishedListDto? = null,
    @SerialName("listId") val listId: String? = null,
    @SerialName("ownCards") val ownCards: OwnCardsDto? = null,
)

/**
 * The proxy names every refusal in its body, since one status answers several
 * of them. Null when the failure is not an HTTP one, or the body says nothing.
 */
fun Throwable.proxyCode(): String? = codedRefusal()?.code

/** A moderator acting on a list by staff, which only the owner may. */
fun Throwable.isTargetStaff(): Boolean =
    this is HttpException && code() == HTTP_FORBIDDEN && proxyCode() == TARGET_IS_MODERATOR

/** A staff-only read refused to someone who is not staff, which the proxy answers with a 403. */
fun Throwable.isTurnedAway(): Boolean = this is HttpException && code() == HTTP_FORBIDDEN

/** Which field a `400 INVALID` was about, such as "category". */
fun Throwable.proxyDetail(): String? = codedRefusal()?.detail

/** Why a `422 PICTURE_REFUSED` picture was refused: adult, racy, violence, or unchecked. */
internal fun Throwable.proxyBecause(): String? = codedRefusal()?.because

/** The revision a `409 LIST_CHANGED` says the list has now; only an Update's carries one. */
internal fun Throwable.proxyRevision(): Long? = codedRefusal()?.revision

/** An Update's `409 LIST_CHANGED`: "conflict" or "baseUnknown"; null from a server before 14.12.2026. */
internal fun Throwable.proxyOutcome(): String? = codedRefusal()?.outcome

/** The list as its author sees it now, which an Update's `409 LIST_CHANGED` carries since 14.12.2026. */
internal fun Throwable.proxyPublished(): PublishedListDto? = codedRefusal()?.published

/** The list a `410 LINK_OFF` link was of, while everybody may open it. */
internal fun Throwable.proxyListId(): String? = codedRefusal()?.listId

/** One's own cards as another device kept them since, which a `409 OWN_CARDS_GONE` names while they are there. */
internal fun Throwable.proxyOwnCards(): OwnCardsDto? = codedRefusal()?.ownCards

/** The refusal in words, which is all that tells one `413 TOO_LARGE` limit from another. */
internal fun Throwable.proxyError(): String? = codedRefusal()?.error

private fun Throwable.codedRefusal(): CodedRefusalDto? =
    runCatching { networkJson.decodeFromString<CodedRefusalDto>(errorText()) }.getOrNull()

/**
 * The body of a refusal, read without using it up: one failure is asked
 * about by more than one of these in turn.
 */
internal fun Throwable.errorText(): String {
    val body = (this as? HttpException)?.response()?.errorBody() ?: return ""
    return runCatching { body.source().peek().readUtf8() }.getOrDefault("")
}
