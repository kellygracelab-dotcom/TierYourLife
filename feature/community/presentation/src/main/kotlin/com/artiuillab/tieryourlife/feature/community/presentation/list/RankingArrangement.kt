package com.artiuillab.tieryourlife.feature.community.presentation.list

import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.model.Ranking
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/**
 * The author's cards where [ranking] put them, under the words it gave the
 * tiers: in its order within each tier when it kept one, in the list's order
 * when it kept only which tier. Cards the reader added come after the list's
 * own, where they put them too.
 */
internal fun placedBy(answer: PublishedList, ranking: Ranking): TierList {
    val firstAdded = (answer.items.maxOfOrNull { it.id } ?: -1L) + 1
    val cards = answer.items + ranking.addedCards.mapIndexed { k, card -> card.copy(id = firstAdded + k) }
    val rankedRows = ranking.allRows.ifEmpty { ranking.rows }
    val tierCount = if (ranking.tierLabels.isNotEmpty() && rankedRows.size == ranking.tierLabels.size) rankedRows.size else answer.tiers.size
    val rows = rowsPlaced(tierCount, cards, rankedRows) ?: (0 until tierCount).map { index ->
        answer.items.filterIndexed { at, _ -> ranking.arrangement.getOrNull(at) == index }
    }
    val placed = rows.flatten().mapTo(mutableSetOf()) { it.id }
    val nextId = maxOf(0L, answer.tiers.maxOfOrNull { it.id } ?: 0L) + 1
    val ranked = (0 until tierCount).map { index ->
        val tier = answer.tiers.getOrNull(index) ?: pool(emptyList()).copy(id = nextId + index, isPool = false)
        tier.copy(label = ranking.tierLabels.getOrNull(index) ?: tier.label, items = rows.getOrNull(index).orEmpty())
    }
    return TierList(id = 0, title = answer.summary.title, tiers = ranked + pool(cards.filterNot { it.id in placed }), authorName = ranking.authorName)
}

/** Each tier's cards from [rows], each card once; null when there are none to go by. */
private fun rowsPlaced(tierCount: Int, cards: List<TierItem>, rows: List<List<Int>>): List<List<TierItem>>? {
    if (rows.isEmpty()) return null
    val seen = mutableSetOf<Int>()
    return (0 until tierCount).map { index ->
        rows.getOrNull(index).orEmpty().filter { seen.add(it) }.mapNotNull(cards::getOrNull)
    }
}

/**
 * The other way round: where [board] put each of the list's cards, in the
 * list's own item order, as its tier's position in the list or null. Cards and
 * tiers are matched by id, which a drag and a game's result both keep.
 */
internal fun arrangementOf(answer: PublishedList, board: TierList): List<Int?> {
    val position = answer.tiers.withIndex().associate { (index, tier) -> tier.id to index }
    val tierOf = board.tiers.filterNot { it.isPool }.flatMap { tier -> tier.items.map { it.id to tier.id } }.toMap()
    return answer.items.map { item -> tierOf[item.id]?.let(position::get) }
}

/** [board]'s tiers in the list's order, each its cards left to right as positions among the list's items. */
internal fun rowsOf(answer: PublishedList, board: TierList): List<List<Int>> {
    val at = answer.items.withIndex().associate { (index, item) -> item.id to index }
    val tiers = board.tiers.associateBy { it.id }
    return answer.tiers.map { tier -> tiers[tier.id]?.items.orEmpty().mapNotNull { at[it.id] } }
}

/** What [board] calls each of the list's tiers, in the list's order. */
internal fun tierLabelsOf(answer: PublishedList, board: TierList): List<String> {
    val labels = board.tiers.associate { it.id to it.label }
    return answer.tiers.map { labels[it.id] ?: it.label }
}
