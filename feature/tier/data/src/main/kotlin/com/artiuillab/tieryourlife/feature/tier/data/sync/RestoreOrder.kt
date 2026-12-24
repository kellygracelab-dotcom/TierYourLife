package com.artiuillab.tieryourlife.feature.tier.data.sync

import com.artiuillab.tieryourlife.feature.tier.data.local.dao.Library
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierItemEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierListEntity
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListSummary

/**
 * The account's own pictures, each once, in the order somebody will look for
 * them: what the tiles on Your lists are made of, from the top of the screen
 * down, then everything else, the trash included.
 */
internal fun picturesToRestore(library: Library, pictureIdOf: (String?) -> String?): List<String> {
    val tiers = library.tiers.sortedBy { it.position }.groupBy { it.tierListId }
    val items = library.items.sortedBy { it.position }.groupBy { it.tierId }
    val cards = library.boards.associate { board -> board.id to tiers[board.id].orEmpty().flatMap { items[it.id].orEmpty() } }
    val boards = library.boards.sortedWith(AS_ON_YOUR_LISTS)

    val tiles = boards.filter { it.deletedAt == null }.flatMap { board -> tileOf(board, cards.getValue(board.id)) }
    val rest = boards.flatMap { board -> listOf(board.coverImageUrl) + cards.getValue(board.id).map { it.imageUrl } }
    return (tiles + rest).mapNotNull(pictureIdOf).distinct()
}

/** The pictures its tile draws: the cover, or the first cards' under none. A chosen collage is web addresses. */
private fun tileOf(board: TierListEntity, cards: List<TierItemEntity>): List<String?> = when {
    board.coverImageUrl != null -> listOf(board.coverImageUrl)
    !board.coverImageUrls.isNullOrBlank() -> emptyList()
    else -> cards.filter { it.deletedAt == null }.mapNotNull { it.imageUrl }.take(TierListSummary.PREVIEW_IMAGES)
}

/** The starred on top, then the newest first, as the screen opens. */
private val AS_ON_YOUR_LISTS = compareByDescending<TierListEntity> { it.favouritedAt ?: 0L }
    .thenByDescending { it.editedAt ?: 0L }
    .thenByDescending { it.id }
