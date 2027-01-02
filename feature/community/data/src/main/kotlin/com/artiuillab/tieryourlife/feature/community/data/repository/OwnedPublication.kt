package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.core.network.ExpectedUser
import com.artiuillab.tieryourlife.core.network.ExpectedUserMismatch
import com.artiuillab.tieryourlife.feature.community.data.remote.api.CommunityApi
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedIdDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.ShowRankingRequestDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.ShownRankingDto
import com.artiuillab.tieryourlife.feature.community.domain.model.NotesToSend
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.sync.OwnPictures
import com.artiuillab.tieryourlife.feature.tier.domain.sync.PublishFingerprint

/** The server's answer, and whether the copy it kept holds every own picture of the board. */
internal class OwnedAnswer(val answer: PublishedIdDto, val everyPictureSent: Boolean) {
    /** What the board records as sent: a photo that did not go up is missing from the copy, so the board stays behind and Update sends it again. */
    fun fingerprintOf(recorded: TierList, pictureIdOf: (String?) -> String?): String =
        if (everyPictureSent) PublishFingerprint.of(recorded, pictureIdOf) else PublishFingerprint.UNKNOWN
}

/** Check before private uploads, then bind every public POST (including the existing-board retry) locally. */
internal suspend fun ownedPublication(
    list: TierList,
    expectedOwnerUid: String,
    currentOwner: () -> String?,
    pictures: OwnPictures,
    api: CommunityApi,
    updateKey: String? = null,
    notes: NotesToSend? = null,
): OwnedAnswer {
    requirePublicationOwner(expectedOwnerUid, currentOwner())
    val uploaded = list.uploadedPublicationRequest(pictures)
    requirePublicationOwner(expectedOwnerUid, currentOwner())
    val actor = ExpectedUser(expectedOwnerUid)
    val request = uploaded.request.copy(updateKey = updateKey?.takeIf { list.publishedId != null }, notes = notes?.toDto(list))
    val answer = sendOut(list.publishedId, request, { api.publishOwned(it, actor) }, { id, body -> api.republishOwned(id, body, actor) })
    return OwnedAnswer(answer, uploaded.everyPictureSent)
}

internal fun requirePublicationOwner(expectedOwnerUid: String, currentOwnerUid: String?) {
    if (expectedOwnerUid.isBlank() || expectedOwnerUid != currentOwnerUid) throw ExpectedUserMismatch()
}

/** A nullable actor preserves legacy callers; explicit Show actions bind the account before token selection. */
internal suspend fun rankingForOwner(
    listId: String,
    request: ShowRankingRequestDto,
    expectedOwnerUid: String?,
    currentOwner: () -> String?,
    api: CommunityApi,
): ShownRankingDto {
    if (expectedOwnerUid == null) return api.showMyRanking(listId, request)
    requirePublicationOwner(expectedOwnerUid, currentOwner())
    return api.showMyRankingOwned(listId, request, ExpectedUser(expectedOwnerUid))
}
