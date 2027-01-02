package com.artiuillab.tieryourlife.feature.tier.data.mapper

import com.artiuillab.tieryourlife.feature.tier.data.local.dao.SummaryRows
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierItemEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierListEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.relation.TierListWithTiers
import com.artiuillab.tieryourlife.feature.tier.data.local.relation.TierWithItems
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardNote
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import com.artiuillab.tieryourlife.feature.tier.domain.model.RankingChoice
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItemSource
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListDisplayMode
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListSummary
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierSummary

/**
 * Kept in the topic id's column, which no server id is ever empty in: the
 * author took the topic off and the server has not been told yet.
 */
internal const val TOPIC_TAKEN_OFF = ""

internal fun TierListEntity.toDomain(): TierList = TierList(
    id = id,
    title = title,
    tiers = emptyList(),
    displayMode = displayMode.toDisplayMode(),
    publishedId = publishedId,
    publishedFingerprint = publishedFingerprint,
    publishedRevision = publishedRevision,
    authorName = authorName,
    category = category,
    anonymous = anonymous,
    coverImageUrl = coverImageUrl,
    coverImageUrls = coverImageUrls.toCoverImageUrls(),
    coverFocus = coverFocus(),
    topicId = topicId.takeUnless { it == TOPIC_TAKEN_OFF },
    topicTakenOff = topicId == TOPIC_TAKEN_OFF,
    topicName = topicName,
    newTopicName = newTopicName,
    takenFrom = takenFrom,
    originVersion = originVersion,
    rankingChoice = RankingChoice.fromWire(rankingChoice),
    rankingOf = rankingOf,
    arrivedFrom = arrivedFrom,
    editedAt = editedAt,
    favouritedAt = favouritedAt,
    play = play,
    uid = uid,
)

internal fun TierListWithTiers.toDomain(): TierList = TierList(
    id = tierList.id,
    title = tierList.title,
    tiers = tiers
        .sortedBy { it.tier.position }
        .map { it.toDomain() },
    displayMode = tierList.displayMode.toDisplayMode(),
    publishedId = tierList.publishedId,
    publishedFingerprint = tierList.publishedFingerprint,
    publishedRevision = tierList.publishedRevision,
    authorName = tierList.authorName,
    category = tierList.category,
    anonymous = tierList.anonymous,
    coverImageUrl = tierList.coverImageUrl,
    coverImageUrls = tierList.coverImageUrls.toCoverImageUrls(),
    coverFocus = tierList.coverFocus(),
    topicId = tierList.topicId.takeUnless { it == TOPIC_TAKEN_OFF },
    topicTakenOff = tierList.topicId == TOPIC_TAKEN_OFF,
    topicName = tierList.topicName,
    newTopicName = tierList.newTopicName,
    takenFrom = tierList.takenFrom,
    originVersion = tierList.originVersion,
    rankingChoice = RankingChoice.fromWire(tierList.rankingChoice),
    rankingOf = tierList.rankingOf,
    arrivedFrom = tierList.arrivedFrom,
    editedAt = tierList.editedAt,
    favouritedAt = tierList.favouritedAt,
    play = tierList.play,
    uid = tierList.uid,
)

internal fun SummaryRows.toSummaries(): List<TierListSummary> {
    val tiersByBoard = tiers.groupBy { it.tierListId }
    return boards.map { board ->
        TierListSummary(
            id = board.id,
            title = board.title,
            tiers = tiersByBoard[board.id].orEmpty()
                .sortedBy { it.position }
                .map { TierSummary(it.id, it.colorLight, it.colorDark, it.isPool, it.cards) },
            previewImages = previews[board.id].orEmpty(),
            publishedId = board.publishedId,
            rankingOf = board.rankingOf,
            category = board.category,
            authorName = board.authorName,
            coverImageUrl = board.coverImageUrl,
            coverImageUrls = board.coverImageUrls.toCoverImageUrls(),
            coverFocus = board.coverFocus(),
            pictureFocus = focuses[board.id].orEmpty(),
            arrivedFrom = board.arrivedFrom,
            editedAt = board.editedAt,
            favouritedAt = board.favouritedAt,
            uid = board.uid,
            takenFrom = board.takenFrom,
            hasIgdbGames = board.id in withIgdb,
        )
    }
}

private fun String.toDisplayMode(): TierListDisplayMode =
    TierListDisplayMode.entries.firstOrNull { it.name == this } ?: TierListDisplayMode.WRAP

private fun TierWithItems.toDomain(): Tier = Tier(
    id = tier.id,
    label = tier.label,
    colorLight = tier.colorLight,
    colorDark = tier.colorDark,
    items = items
        .sortedBy { it.position }
        .map { it.toDomain() },
    isPool = tier.isPool,
    caption = tier.caption,
    uid = tier.uid,
)

private fun TierItemEntity.toDomain(): TierItem = TierItem(
    id = id,
    title = title,
    imageUrl = imageUrl,
    source = source.toTierItemSource(),
    uid = uid,
    credit = credit,
    attribution = attribution,
    sourceIndex = sourceIndex,
    focus = focus(),
    note = cardNote(),
)

/** The person's own words, where there are any. */
internal fun TierItemEntity.cardNote(): CardNote? =
    note?.let { text -> CardNote(text, createdAt = noteCreatedAt ?: noteChangedAt ?: 0, changedAt = noteChangedAt ?: 0) }

/** A card's focus as kept: none without a picture or with a column missing. */
internal fun TierItemEntity.focus(): CoverFocus? {
    if (imageUrl == null) return null
    val x = focusX ?: return null
    val y = focusY ?: return null
    val zoom = focusZoom ?: return null
    return CoverFocus(x, y, zoom).inRange()
}

internal fun String.toTierItemSource(): TierItemSource =
    TierItemSource.entries.firstOrNull { it.name == this } ?: TierItemSource.MANUAL

private const val SMALLEST_COLLAGE = 2

/** One address per line: no URL has a line break in it, and a line needs no parser. */
internal fun List<String>.toStoredCoverImageUrls(): String? =
    takeIf { it.size >= SMALLEST_COLLAGE }?.joinToString("\n")

internal fun String?.toCoverImageUrls(): List<String> = this?.lines()?.filter { it.isNotBlank() }.orEmpty()

/** Only a single cover has a part to show; a stored focus beside a collage or no cover means nothing. */
internal fun TierListEntity.coverFocus(): CoverFocus? {
    if (coverImageUrl == null) return null
    val x = coverFocusX ?: return null
    val y = coverFocusY ?: return null
    val zoom = coverFocusZoom ?: return null
    return CoverFocus(x, y, zoom).inRange()
}
