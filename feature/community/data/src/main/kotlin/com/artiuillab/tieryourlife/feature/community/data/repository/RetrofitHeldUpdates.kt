package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.feature.community.data.remote.api.ApproveUpdateDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.EdgePictureDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.HeldUpdateDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.HeldUpdatesApi
import com.artiuillab.tieryourlife.feature.community.data.remote.api.HeldWhyDto
import com.artiuillab.tieryourlife.feature.community.data.remote.api.RefuseUpdateDto
import com.artiuillab.tieryourlife.feature.community.domain.model.EdgePicture
import com.artiuillab.tieryourlife.feature.community.domain.model.HeldUpdate
import com.artiuillab.tieryourlife.feature.community.domain.model.HeldVersions
import com.artiuillab.tieryourlife.feature.community.domain.model.HeldWhy
import com.artiuillab.tieryourlife.feature.community.domain.model.Likelihood
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateDecision
import com.artiuillab.tieryourlife.feature.community.domain.repository.HeldUpdates
import okhttp3.HttpUrl.Companion.toHttpUrl
import retrofit2.HttpException
import java.net.HttpURLConnection.HTTP_CONFLICT
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class RetrofitHeldUpdates @Inject constructor(private val api: HeldUpdatesApi) : HeldUpdates {

    override suspend fun queue(): Result<List<HeldUpdate>> = runSuspendCatching { api.queue().updates.map { it.toDomain() } }

    override suspend fun versions(id: String): Result<HeldVersions> = runSuspendCatching {
        api.versions(id).let { HeldVersions(it.before.toDomain(), it.after.toDomain()) }
    }

    override suspend fun approve(id: String, revision: Long): UpdateDecision = decided { api.approve(id, ApproveUpdateDto(revision)) }

    override suspend fun refuse(id: String, reason: String, revision: Long): UpdateDecision =
        decided { api.refuse(id, RefuseUpdateDto(reason.trim(), revision)) }

    private suspend fun decided(call: suspend () -> Unit): UpdateDecision {
        val answer = runSuspendCatching { call() }
        return when {
            answer.isSuccess -> UpdateDecision.Done
            (answer.exceptionOrNull() as? HttpException)?.code() == HTTP_CONFLICT -> UpdateDecision.Changed
            else -> UpdateDecision.Failed
        }
    }
}

internal fun HeldUpdateDto.toDomain() = HeldUpdate(
    id = id,
    revision = revision,
    submittedAt = submittedAt,
    why = (why ?: HeldWhyDto()).toDomain(id),
    before = before.toSummary(),
    after = after.toSummary(),
    publishedBy = publishedBy?.name?.takeIf { it.isNotBlank() },
)

private fun HeldWhyDto.toDomain(listId: String) = HeldWhy(
    wordsSexual = words?.sexual?.takeIf { it.isFinite() },
    pictures = pictures.filter { it.name.isNotBlank() }.map { it.toDomain(listId) },
)

private fun EdgePictureDto.toDomain(listId: String) =
    EdgePicture(name, originalOf(listId, name), likelihoodOf(adult), likelihoodOf(racy), likelihoodOf(violence))

/** The site's address for the picture as uploaded, as its pane reads it; the picture host serves it. */
internal fun originalOf(listId: String, name: String): String =
    "https://tieryourlife.com/img/original/published".toHttpUrl().newBuilder()
        .addPathSegment(listId)
        .addPathSegment(name)
        .build()
        .toString()

private fun likelihoodOf(word: String): Likelihood = when (word) {
    "VERY_UNLIKELY" -> Likelihood.VeryUnlikely
    "UNLIKELY" -> Likelihood.Unlikely
    "POSSIBLE" -> Likelihood.Possible
    "LIKELY" -> Likelihood.Likely
    "VERY_LIKELY" -> Likelihood.VeryLikely
    else -> Likelihood.Unknown
}
