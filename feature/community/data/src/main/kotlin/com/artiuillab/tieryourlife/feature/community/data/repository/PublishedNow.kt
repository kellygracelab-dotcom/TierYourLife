package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.feature.community.data.remote.proxyPublished
import com.artiuillab.tieryourlife.feature.community.data.remote.proxyRevision
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedVersion
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/** The list an Update's `409 LIST_CHANGED` shows, as a board to compare with; null when it shows none. */
internal fun Throwable.publishedNow(me: String?): PublishedVersion? {
    val shown = proxyPublished() ?: return null
    val revision = shown.revision ?: proxyRevision() ?: return null
    return PublishedVersion(shown.toDomain(me).asBoard(revision), revision, waitingForReview = shown.updateUnderReview)
}

/** As its author left it: each card in its tier, the ones it does not place in the pool. */
internal fun PublishedList.asBoard(revision: Long): TierList {
    val where = arrangement
    val ranked = tiers.mapIndexed { index, tier -> tier.copy(items = items.filterIndexed { at, _ -> where.getOrNull(at) == index }) }
    val unranked = items.filterIndexed { at, _ -> where.getOrNull(at) == null }
    val pool = Tier(id = -1, label = "", colorLight = POOL, colorDark = POOL, items = unranked, isPool = true)
    return TierList(
        id = 0,
        title = summary.title,
        tiers = ranked + pool,
        publishedId = summary.id,
        publishedRevision = revision,
        coverImageUrl = summary.coverImageUrl,
        coverFocus = summary.coverFocus,
        topicId = summary.topicId,
        topicName = summary.topicName,
        anonymous = summary.anonymous,
    )
}

private const val POOL = "#DAD7E0"
