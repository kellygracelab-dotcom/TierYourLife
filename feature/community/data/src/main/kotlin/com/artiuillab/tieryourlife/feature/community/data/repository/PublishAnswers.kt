package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.core.network.ExpectedUserMismatch
import com.artiuillab.tieryourlife.core.network.RulesNotAccepted
import com.artiuillab.tieryourlife.feature.community.data.remote.banNotice
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishListRequestDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedIdDto
import com.artiuillab.tieryourlife.feature.community.data.remote.isAppUnverified
import com.artiuillab.tieryourlife.feature.community.data.remote.isPictureUnchecked
import com.artiuillab.tieryourlife.feature.community.data.remote.isPicturesCheckedToday
import com.artiuillab.tieryourlife.feature.community.data.remote.isTooManyWebPictures
import com.artiuillab.tieryourlife.feature.community.data.remote.isWebPicturesToday
import com.artiuillab.tieryourlife.feature.community.data.remote.proxyCode
import com.artiuillab.tieryourlife.feature.community.data.remote.proxyDetail
import com.artiuillab.tieryourlife.feature.community.data.remote.proxyError
import com.artiuillab.tieryourlife.feature.community.data.remote.proxyOutcome
import com.artiuillab.tieryourlife.feature.community.data.remote.proxyRevision
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import retrofit2.HttpException
import java.io.IOException

internal fun Throwable.asPublishError(): PublishError = when {
    this is ExpectedUserMismatch -> PublishError.NotSignedIn
    this is RulesNotAccepted -> PublishError.RulesNotAccepted
    isAppUnverified() -> PublishError.NotVerified
    this is HttpException -> when (code()) {
        HTTP_FORBIDDEN -> if (proxyCode() == RULES_NOT_ACCEPTED) PublishError.RulesNotAccepted else banNotice()?.let { PublishError.Banned(it.untilMillis) }
            // Replacing a list another account published: this board's link is not this person's.
            ?: if (proxyCode() == NOT_YOURS) PublishError.NotYours else PublishError.NotSignedIn
        HTTP_NOT_FOUND -> PublishError.ListGone
        HTTP_CONFLICT -> when (proxyCode()) {
            PUBLICATION_CHANGED -> PublishError.ChangedElsewhere
            // With a revision it is our own list that moved on; without, the one it was copied from.
            "LIST_CHANGED" -> when {
                proxyOutcome() == BASE_UNKNOWN -> PublishError.BaseUnknown
                proxyRevision() != null -> PublishError.ChangedElsewhere
                else -> PublishError.SourceChanged
            }
            TOO_MANY_PENDING_TOPICS -> PublishError.TooManyPendingTopics
            RANK_INSTEAD -> PublishError.RankInstead
            TOO_MANY_LISTS -> publicationQuotaRefusal()
            else -> PublishError.TooManyLists
        }
        HTTP_BAD_REQUEST -> when {
            proxyCode() == TOPIC_UNAVAILABLE -> PublishError.TopicUnavailable
            proxyCode() == TOO_MANY_TIERS -> PublishError.TooManyTiers
            proxyDetail() == CATEGORY -> PublishError.SectionUnavailable
            else -> PublishError.Unknown
        }
        HTTP_TOO_LARGE -> tooLarge()
        HTTP_TOO_MANY_REQUESTS -> when {
            isWebPicturesToday() -> PublishError.WebPicturesToday
            isPicturesCheckedToday() -> PublishError.PicturesCheckedToday
            else -> PublishError.Unknown
        }
        HTTP_UNPROCESSABLE -> if (isPictureUnchecked()) PublishError.PictureUnchecked else PublishError.PictureRefused
        else -> PublishError.Unknown
    }

    this is IOException -> PublishError.Offline
    else -> PublishError.Unknown
}

/**
 * "existing" writes nothing: the list out there is the board as an earlier,
 * unanswered publish sent it, so this board goes over it before the board
 * may call itself published.
 */
internal suspend fun sendOut(
    publishedId: String?,
    request: PublishListRequestDto,
    publish: suspend (PublishListRequestDto) -> PublishedIdDto,
    republish: suspend (String, PublishListRequestDto) -> PublishedIdDto,
): PublishedIdDto {
    val first = if (publishedId == null) publish(request) else republish(publishedId, request)
    return if (first.existing) republish(first.id, request) else first
}

/** A 413 names its limit in words: the cards, the person's photographs, pictures from other sites, or the weight. */
private fun Throwable.tooLarge(): PublishError {
    val said = proxyError().orEmpty()
    return when {
        isTooManyWebPictures() -> PublishError.TooManyWebPictures
        said.contains(OWN_PHOTOGRAPHS, ignoreCase = true) -> PublishError.TooManyPhotos
        said.equals(TOO_MANY_ITEMS, ignoreCase = true) -> PublishError.TooManyCards
        said.equals(TOO_MUCH_TEXT, ignoreCase = true) -> PublishError.TooMuchText
        else -> PublishError.TooLarge
    }
}

internal fun Throwable.isCursorGone(): Boolean =
    this is HttpException && code() == HTTP_CONFLICT && proxyCode() == CURSOR_GONE

/**
 * The topic the answer names when it is not the board's: the list's own, a
 * moderator's move perhaps, which the board learns. A name the board sent
 * as new is the topic it became, and a ranking has no topic of its own.
 */
internal fun TierList.topicToLearn(answer: PublishedIdDto): String? =
    answer.topicId?.takeIf { !answer.ranking && it != topicId && newTopicName == null }

private const val BASE_UNKNOWN = "baseUnknown"
private const val TOO_MANY_PENDING_TOPICS = "TOO_MANY_PENDING_TOPICS"
private const val TOO_MANY_LISTS = "TOO_MANY_LISTS"
private const val RANK_INSTEAD = "RANK_INSTEAD"
private const val PUBLICATION_CHANGED = "PUBLICATION_CHANGED"
private const val CURSOR_GONE = "CURSOR_GONE"
private const val NOT_YOURS = "NOT_YOURS"
private const val RULES_NOT_ACCEPTED = "RULES_NOT_ACCEPTED"
private const val CATEGORY = "category"
private const val TOPIC_UNAVAILABLE = "TOPIC_UNAVAILABLE"
private const val TOO_MANY_TIERS = "TOO_MANY_TIERS"
private const val TOO_MANY_ITEMS = "Too many items"
private const val TOO_MUCH_TEXT = "Too much text on the cards"
private const val OWN_PHOTOGRAPHS = "own photographs"
private const val HTTP_BAD_REQUEST = 400
private const val HTTP_FORBIDDEN = 403
private const val HTTP_NOT_FOUND = 404
private const val HTTP_TOO_LARGE = 413
private const val HTTP_UNPROCESSABLE = 422
private const val HTTP_TOO_MANY_REQUESTS = 429
