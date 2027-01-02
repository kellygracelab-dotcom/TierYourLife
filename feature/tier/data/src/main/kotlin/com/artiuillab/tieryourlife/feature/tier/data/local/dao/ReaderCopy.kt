package com.artiuillab.tieryourlife.feature.tier.data.local.dao

import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierItemEntity
import com.artiuillab.tieryourlife.feature.tier.data.mapper.toDomain
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.withoutNotes

/**
 * Called inside the DAO transaction. Existing cards keep database and sync identities. Saved over a copy of
 * another [version] of the list, whose cards were numbered otherwise, they are found by their names, and take
 * what the author changed.
 */
internal suspend fun TierDao.reconcileReaderCopy(previous: TierList, board: TierList, owner: String?, version: Long) {
    val actual = getTierListWithTiers(previous.id, owner)?.toDomain()
    check(actual != null && actual.uid == previous.uid && actual.tiers.withoutNotes() == previous.tiers.withoutNotes() && actual.originVersion == previous.originVersion)
    val renumbered = actual.originVersion != version
    if (renumbered) {
        clearSourceIndices(actual.id)
        updateRankingOrigin(actual.id, owner, version)
    }
    val cards = CopiedCards(actual, board, renumbered)
    val pool = actual.tiers.single { it.isPool }
    val retained = mutableSetOf<Long>()
    board.tiers.forEachIndexed { index, row ->
        val target = putRow(actual, row, index)
        check(retained.add(target))
        row.items.forEachIndexed { position, card -> putCard(cards.take(card), card, target, position, renumbered) }
    }
    // Cards unique to an earlier private copy stay available when saving from the author's arrangement.
    var next = board.tiers.single { it.isPool }.items.size
    cards.notTaken().forEach { updateTierItemTierAndPosition(it.id, pool.id, next++) }
    actual.tiers.filterNot { it.id in retained }.forEach { check(deleteTierToPool(it.id)) }
}

/** The cards of the copy as it was, each taken once by the card of the new board that it is. */
private class CopiedCards(copy: TierList, board: TierList, private val renumbered: Boolean) {
    private val cards = copy.tiers.flatMap { it.items }
    private val byUid = cards.associateBy { it.uid }
    private val bySource = cards.filter { it.sourceIndex != null }.associateBy { it.sourceIndex }
    private val named = board.tiers.flatMap { it.items }.mapTo(mutableSetOf()) { it.uid }
    private val taken = mutableSetOf<Long>()

    fun take(card: TierItem): TierItem? {
        val same = byUid[card.uid]?.takeIf { card.uid.isNotEmpty() }
        val old = same ?: if (renumbered) byName(card.title) else bySource[card.sourceIndex]
        if (old != null) check(taken.add(old.id))
        return old
    }

    private fun byName(title: String) = cards.firstOrNull { it.title == title && it.uid !in named && it.id !in taken }

    fun notTaken(): List<TierItem> = cards.filterNot { it.id in taken }
}

/** The tier [row] is on the copy, brought up to date or put in; its id. */
private suspend fun TierDao.putRow(copy: TierList, row: Tier, index: Int): Long {
    val existing = copy.tiers.firstOrNull { if (row.isPool) it.isPool else !it.isPool && row.uid.isNotEmpty() && it.uid == row.uid }
        ?: return insertTier(TierEntity(tierListId = copy.id, position = index, label = row.label, caption = row.caption, colorLight = row.colorLight, colorDark = row.colorDark))
    if (!row.isPool) editTier(existing.id, row.label, row.caption, row.colorLight, row.colorDark)
    updateTierPosition(existing.id, index)
    return existing.id
}

private suspend fun TierDao.putCard(old: TierItem?, card: TierItem, tierId: Long, position: Int, renumbered: Boolean) {
    if (old != null) {
        updateTierItemTierAndPosition(old.id, tierId, position)
        if (renumbered) updateFromList(old.id, card)
        return
    }
    insertTierItem(
        TierItemEntity(
            tierId = tierId, position = position, title = card.title, imageUrl = card.imageUrl, source = card.source.name,
            uid = freeUid(card.uid.takeIf { card.sourceIndex == null }.orEmpty()),
            credit = card.credit, attribution = card.attribution, sourceIndex = card.sourceIndex,
            focusX = card.focus?.x, focusY = card.focus?.y, focusZoom = card.focus?.zoom,
            note = card.note?.text, noteCreatedAt = card.note?.createdAt, noteChangedAt = card.note?.changedAt,
        ),
    )
}

private suspend fun TierDao.updateFromList(id: Long, card: TierItem) = updateTierItemContent(
    id = id, title = card.title, imageUrl = card.imageUrl, source = card.source.name, credit = card.credit, attribution = card.attribution,
    sourceIndex = card.sourceIndex, focusX = card.focus?.x, focusY = card.focus?.y, focusZoom = card.focus?.zoom,
)
