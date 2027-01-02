package com.artiuillab.tieryourlife.feature.tier.data.sync

import com.artiuillab.tieryourlife.feature.tier.data.local.dao.IncomingTier
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierItemEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierListEntity
import com.artiuillab.tieryourlife.feature.tier.data.mapper.coverFocus
import com.artiuillab.tieryourlife.feature.tier.data.mapper.focus
import com.artiuillab.tieryourlife.feature.tier.data.mapper.toCoverImageUrls
import com.artiuillab.tieryourlife.feature.tier.data.mapper.toDomain
import com.artiuillab.tieryourlife.feature.tier.data.mapper.toStoredCoverImageUrls
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.CoverFocusDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeepBoardRequestDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptBoardDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptItemDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptOriginDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptTierDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.toDomain
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.toDto
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import com.artiuillab.tieryourlife.feature.tier.domain.model.RankingChoice
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import timber.log.Timber

internal const val MAX_SOURCE_CARDS = 2000

/** The game as it came down, to go back up as it came; text that no longer reads as JSON is not worth a refused board. */
internal fun keptPlay(stored: String?, json: Json): JsonElement? = stored?.let {
    runCatching { json.parseToJsonElement(it) }
        .onFailure { failure -> Timber.w(failure, "A kept game no longer reads") }
        .getOrNull()
}

private fun TierListEntity.publishedFromElsewhere(here: TierListEntity) =
    publishedId != null && publishedId == here.publishedId && publishedRevision != null && publishedRevision != here.publishedRevision

/**
 * What the account never holds stays as this phone had it: the topic, where a
 * copy came from, what was last published. Without this every pulled change
 * wiped them. The star the account does hold, and the later change of it wins.
 */
internal fun TierListEntity.keepingLocalFieldsOf(here: TierListEntity): TierListEntity {
    val star = laterStar(here.star, BoardStar(favouritedAt, favouriteChangedAt))
    return keepingLocalOnlyFieldsOf(here).copy(favouritedAt = star.at, favouriteChangedAt = star.changedAt)
}

private fun TierListEntity.keepingLocalOnlyFieldsOf(here: TierListEntity) = copy(
    // A base newer than ours came with the content another device published (QA 14.12, D-A3):
    // what was sent from here says nothing of it, so the list is asked once, as for a board new here.
    publishedFingerprint = here.publishedFingerprint.takeUnless { publishedFromElsewhere(here) },
    // The base belongs to the content it came with (Proxy 14.12): theirs, or none; ours could be newer than their content.
    publishedRevision = publishedRevision?.takeIf { publishedId != null },
    topicId = topicId ?: here.topicId,
    topicName = here.topicName.takeIf { (topicId ?: here.topicId) == here.topicId },
    newTopicName = here.newTopicName,
    takenFrom = takenFrom ?: here.takenFrom,
    originVersion = originVersion ?: here.originVersion,
    rankingChoice = rankingChoice ?: here.rankingChoice,
    rankingOf = here.rankingOf,
    arrivedFrom = here.arrivedFrom,
    ownerUid = here.ownerUid,
)

private val KeptBoardDto.keptFocus: CoverFocus?
    get() = coverFocus?.takeIf { coverPictureId != null || coverImageUrl != null }
        ?.let { CoverFocus(it.x, it.y, it.zoom).inRange() }

internal fun KeptBoardDto.toEntity(id: Long, uid: String, pathFor: (String) -> String) = TierListEntity(
    id = id,
    title = title,
    deletedAt = deletedAt,
    displayMode = displayMode,
    publishedId = publishedId,
    publishedRevision = publishedRevision?.takeIf { publishedId != null },
    topicId = topicId,
    authorName = authorName,
    category = category,
    // As a card's picture: the path it will live at once fetched.
    coverImageUrl = coverPictureId?.let(pathFor) ?: coverImageUrl,
    coverImageUrls = coverImageUrls.toStoredCoverImageUrls(),
    coverFocusX = keptFocus?.x,
    coverFocusY = keptFocus?.y,
    coverFocusZoom = keptFocus?.zoom,
    uid = uid,
    anonymous = anonymous,
    play = play?.toString(),
    takenFrom = origin?.listId ?: takenFrom,
    originVersion = origin?.version?.takeIf { it >= 0 },
    rankingChoice = RankingChoice.fromWire(rankingChoice)?.wireName,
    favouritedAt = favouritedAt,
    favouriteChangedAt = favouriteChangedAt,
)

/** Before every kept cover was read, a null could clear one this phone never saw; left out, the account keeps it. */
internal fun KeepBoardRequestDto.coverAsLearned(learned: Boolean) =
    if (learned || coverPictureId != JsonNull) this else copy(coverPictureId = null)

/** A card naming a tier that is not here is dropped, not guessed at; the account never stores one. */
internal fun KeptBoardDto.freshUids() = FreshUids(tiers.map { it.uid }, items.map { it.uid })

internal fun KeptBoardDto.tiers(
    pathFor: (String) -> String,
    renamed: FreshUids? = null,
): List<IncomingTier> {
    val itemsByTierUid = items.groupBy { it.tierUid }
    return tiers.sortedBy { it.position }.mapIndexed { index, tier ->
        IncomingTier(
            tier = TierEntity(
                id = index.toLong(),
                tierListId = 0,
                position = tier.position,
                label = tier.label,
                colorLight = tier.colorLight,
                colorDark = tier.colorDark,
                isPool = tier.isPool,
                caption = tier.caption,
                uid = renamed?.tiers?.get(tier.uid) ?: tier.uid,
            ),
            items = itemsByTierUid[tier.uid].orEmpty().sortedBy { it.position }.map { item ->
                val imageUrl = item.pictureId?.let(pathFor) ?: item.imageUrl
                val note = item.keptNote()
                val focus = item.pictureFocus?.takeIf { imageUrl != null }?.let { CoverFocus(it.x, it.y, it.zoom).inRange() }
                TierItemEntity(
                    tierId = index.toLong(),
                    position = item.position,
                    // The stand-in a card with a picture went up under before the account took nameless ones.
                    title = item.title.takeUnless { it == KeptText.UNTITLED_CARD && KeptText.isKeptPicture(item.pictureId, item.imageUrl) }.orEmpty(),
                    // Written as the path it will live at once fetched; until
                    // then the tile shows the title, like any card without one.
                    imageUrl = imageUrl,
                    source = item.source,
                    deletedAt = item.deletedAt,
                    uid = renamed?.items?.get(item.uid) ?: item.uid,
                    credit = item.credit,
                    sourceIndex = item.sourceIndex?.takeIf { it in 0 until MAX_SOURCE_CARDS },
                    attribution = item.attribution?.toDomain(),
                    focusX = focus?.x,
                    focusY = focus?.y,
                    focusZoom = focus?.zoom,
                    catalogueId = item.catalogueId,
                    note = note?.text,
                    noteCreatedAt = note?.createdAt,
                    noteChangedAt = note?.updatedAt,
                )
            },
        )
    }
}

/** What goes up for [board]: everything the account keeps of it, its pictures named by their ids. */
@Suppress("LongParameterList")
internal fun keepRequest(
board: TierListEntity,
tiers: List<TierEntity>,
items: List<TierItemEntity>,
fingerprint: String,
basedOn: Int?,
deviceName: String?,
json: Json,
pictureIdOf: (String?) -> String?,
): KeepBoardRequestDto {
    val uidByTierId = tiers.associate { it.id to it.uid }
    val coverPictureId = pictureIdOf(board.coverImageUrl)
    val star = board.star
    return KeepBoardRequestDto(
        basedOn = basedOn,
        deviceName = deviceName,
        fingerprint = fingerprint,
        title = board.title,
        displayMode = board.displayMode,
        category = board.category,
        coverImageUrl = board.coverImageUrl.takeIf { coverPictureId == null },
        coverImageUrls = board.coverImageUrls.toCoverImageUrls(),
        coverPictureId = coverPictureId?.let { JsonPrimitive(it) } ?: JsonNull,
        coverFocus = board.coverFocus()?.let { CoverFocusDto(it.x, it.y, it.zoom) },
        authorName = board.authorName,
        publishedId = board.publishedId,
        publishedRevision = board.publishedRevision?.takeIf { board.publishedId != null },
        topicId = board.topicId,
        takenFrom = board.takenFrom,
        origin = board.takenFrom?.let { listId -> board.originVersion?.let { KeptOriginDto(listId, it) } },
        rankingChoice = RankingChoice.fromWire(board.rankingChoice)?.wireName,
        deletedAt = board.deletedAt,
        anonymous = true.takeIf { board.anonymous },
        play = keptPlay(board.play, json) ?: JsonNull,
        favouritedAt = star.changedAt?.let { star.at?.let(::JsonPrimitive) ?: JsonNull },
        favouriteChangedAt = star.changedAt,
        tiers = tiers.map { tier ->
            KeptTierDto(
                uid = tier.uid,
                position = tier.position,
                label = tier.label,
                caption = tier.caption,
                colorLight = tier.colorLight,
                colorDark = tier.colorDark,
                isPool = tier.isPool,
            )
        },
        items = items.mapNotNull { item ->
            val tierUid = uidByTierId[item.tierId] ?: return@mapNotNull null
            KeptItemDto(
                uid = item.uid,
                pictureId = pictureIdOf(item.imageUrl),
                tierUid = tierUid,
                position = item.position,
                title = keptCardTitle(item, pictureIdOf),
                imageUrl = item.imageUrl,
                source = item.source,
                deletedAt = item.deletedAt,
                credit = item.credit,
                sourceIndex = item.sourceIndex?.takeIf { it in 0 until MAX_SOURCE_CARDS },
                attribution = item.attribution?.toDto(),
                pictureFocus = item.focus()?.let { CoverFocusDto(it.x, it.y, it.zoom) },
                catalogueId = item.catalogueId,
                note = item.noteToSend(),
            )
        },
    )
}

/** A card's title as the account keeps it: a picture card may have none. */
internal fun keptCardTitle(item: TierItemEntity, pictureIdOf: (String?) -> String?): String =
    KeptText.cardTitle(item.title, KeptText.isKeptPicture(pictureIdOf(item.imageUrl), item.imageUrl))
