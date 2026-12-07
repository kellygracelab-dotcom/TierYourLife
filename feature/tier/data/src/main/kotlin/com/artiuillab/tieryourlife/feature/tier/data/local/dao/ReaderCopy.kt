package com.artiuillab.tieryourlife.feature.tier.data.local.dao

import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierItemEntity
import com.artiuillab.tieryourlife.feature.tier.data.mapper.toDomain
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/** Called inside the DAO transaction. Existing cards keep database and sync identities. */
internal suspend fun TierDao.reconcileReaderCopy(previous: TierList, board: TierList, owner: String?) {
    val actual = getTierListWithTiers(previous.id, owner)?.toDomain()
    check(actual != null && actual.uid == previous.uid && actual.tiers == previous.tiers && actual.originVersion == previous.originVersion)
    val rows = actual.tiers.associateBy { it.uid }
    val cards = actual.tiers.flatMap { it.items }
    val cardsByUid = cards.associateBy { it.uid }
    val cardsBySource = cards.filter { it.sourceIndex != null }.associateBy { it.sourceIndex }
    val pool = actual.tiers.single { it.isPool }
    val retained = mutableSetOf<Long>()
    val placed = mutableSetOf<Long>()
    board.tiers.forEachIndexed { index, row ->
        val existing = if (row.isPool) pool else rows[row.uid]?.takeIf { row.uid.isNotEmpty() && !it.isPool }
        val target = if (existing != null) {
            if (!row.isPool) editTier(existing.id, row.label, row.caption, row.colorLight, row.colorDark)
            updateTierPosition(existing.id, index)
            existing.id
        } else {
            insertTier(TierEntity(tierListId = actual.id, position = index, label = row.label, caption = row.caption, colorLight = row.colorLight, colorDark = row.colorDark))
        }
        check(retained.add(target))
        row.items.forEachIndexed { position, card ->
            val old = cardsByUid[card.uid]?.takeIf { card.uid.isNotEmpty() } ?: cardsBySource[card.sourceIndex]
            if (old != null) {
                check(placed.add(old.id))
                updateTierItemTierAndPosition(old.id, target, position)
            } else {
                insertTierItem(
                    TierItemEntity(
                        tierId = target, position = position, title = card.title, imageUrl = card.imageUrl, source = card.source.name,
                        credit = card.credit, attribution = card.attribution, sourceIndex = card.sourceIndex,
                        focusX = card.focus?.x, focusY = card.focus?.y, focusZoom = card.focus?.zoom,
                    ),
                )
            }
        }
    }
    // Cards unique to an earlier private copy stay available when saving from the author's arrangement.
    var next = board.tiers.single { it.isPool }.items.size
    cards.filterNot { it.id in placed }.forEach { updateTierItemTierAndPosition(it.id, pool.id, next++) }
    actual.tiers.filterNot { it.id in retained }.forEach { check(deleteTierToPool(it.id)) }
}
