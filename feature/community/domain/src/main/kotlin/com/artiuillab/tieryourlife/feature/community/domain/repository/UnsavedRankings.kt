package com.artiuillab.tieryourlife.feature.community.domain.repository

import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.pictureKey

/**
 * Someone else's list as this reader left it without saving: their tiers whole, and the list's cards as they were
 * then. [draftId] tells it from one thrown away before it.
 */
data class UnsavedRanking(val version: Long, val cards: List<TierItem>, val tiers: List<Tier>, val draftId: String = "")

/**
 * What a reader did with someone else's list and has not saved. It stays on this device, each account's
 * apart from the others' and from a guest's, and never goes to the account.
 */
interface UnsavedRankings {
    /** As last handed to [keep], written yet or not. */
    suspend fun read(listId: String, owner: String?): UnsavedRanking?

    /** Written after the screen that asked is gone too; null lets it go. */
    fun keep(listId: String, owner: String?, ranking: UnsavedRanking?)

    /** Tests that do not exercise persistence can leave it out. */
    data object None : UnsavedRankings {
        override suspend fun read(listId: String, owner: String?): UnsavedRanking? = null
        override fun keep(listId: String, owner: String?, ranking: UnsavedRanking?) = Unit
    }
}

/**
 * The reader's tiers on the list as it is now. The author's card is found again by its name and picture, then
 * by the name alone, then by the picture alone, and stays where the reader put it. One gone from the list
 * goes, a new one waits at the end of the pool, and cards and tiers of the reader's own stay.
 */
fun UnsavedRanking.tiersOn(list: PublishedList): List<Tier> {
    val sameList = version == list.summary.updatedAtMillis && cards.map { it.id to it.title } == list.items.map { it.id to it.title }
    if (sameList) return tiers
    val now = sameCards(cards, list.items)
    val lowest = minOf(-1L, tiers.minOf { it.id })
    val known = list.tiers.mapTo(mutableSetOf()) { it.id }
    val kept = tiers.mapIndexed { index, tier ->
        tier.copy(
            id = if (tier.id < 0 || tier.id in known) tier.id else lowest - 1 - index,
            items = tier.items.mapNotNull { card -> if (card.id < 0) card else now[card.id]?.let { card.asIn(it, cards) } },
        )
    }
    val here = kept.flatMap { it.items }.mapTo(mutableSetOf()) { it.id }
    val new = list.items.filterNot { it.id in here }
    return kept.map { if (it.isPool) it.copy(items = it.items + new) else it }
}

/** The list's card as it is now; a copy of its picture kept here stays while the author's picture does. */
private fun TierItem.asIn(now: TierItem, before: List<TierItem>): TierItem {
    val samePicture = before.any { it.id == id && pictureKey(it.imageUrl) == pictureKey(now.imageUrl) }
    return if (samePicture) now.copy(uid = uid, imageUrl = imageUrl) else now.copy(uid = uid)
}

/** Which card of [now] each of [before] is, by id; every card once, so two of one name stay two. */
private fun sameCards(before: List<TierItem>, now: List<TierItem>): Map<Long, TierItem> {
    val found = mutableMapOf<Long, TierItem>()
    val free = now.toMutableList()
    val ways = listOf<(TierItem) -> Any?>(
        { it.title to pictureKey(it.imageUrl) },
        { card -> card.title.takeIf { it.isNotBlank() } },
        { pictureKey(it.imageUrl) },
    )
    ways.forEach { way ->
        before.filterNot { it.id in found }.forEach { card ->
            val key = way(card) ?: return@forEach
            val same = free.firstOrNull { way(it) == key } ?: return@forEach
            free.remove(same)
            found[card.id] = same
        }
    }
    return found
}
