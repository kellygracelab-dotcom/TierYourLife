package com.artiuillab.tieryourlife.feature.tier.data.sync

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.tier.data.local.dao.BoardSyncDao
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierItemEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierListEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.image.TierImageStore
import com.artiuillab.tieryourlife.feature.tier.data.local.relation.TierListWithTiers
import com.artiuillab.tieryourlife.feature.tier.data.local.relation.TierWithItems
import com.artiuillab.tieryourlife.feature.tier.data.mapper.toDomain
import com.artiuillab.tieryourlife.feature.tier.domain.sync.PublishFingerprint
import timber.log.Timber

/** Which of the account's published boards have moved on from their lists, for those this phone cannot tell by itself. */
internal class PublishedBehind(
    private val dao: BoardSyncDao,
    private val images: TierImageStore,
    private val community: CommunityRepository,
) {

    /**
     * A board taken from the account never saw what was sent, so nothing said
     * it had moved on: 176 cards on the board against 149 in the list, and no
     * Update. Its cards are counted against the list's, and when the counts
     * agree the list itself is read once: a card moved, renamed or given
     * another picture is as behind as one added. From then on the fingerprint
     * tells, as on a board published here. A fingerprint from before rows
     * counted is asked about the same way, once, while it still holds.
     */
    suspend fun mark(account: String, boards: List<TierListEntity>, published: List<PublishedListSummary>) {
        val lists = published.associateBy { it.id }
        boards
            .filter { board -> board.deletedAt == null && board.publishedFingerprint.let { it == null || PublishFingerprint.isLegacy(it) } }
            .forEach { board ->
                val list = board.publishedId?.let(lists::get) ?: return@forEach
                runSuspendCatching { comparePublished(account, board, list) }
                    .onFailure { failure -> Timber.w(failure, "Could not compare a board with its list") }
            }
    }

    private suspend fun comparePublished(account: String, board: TierListEntity, list: PublishedListSummary) {
        val tiers = dao.tiersOf(board.id)
        val items = dao.itemsOf(board.id).filter { it.deletedAt == null }
        val ranked = tiers.filterNot { it.isPool }
        val inTier = items.groupBy { it.tierId }
        val domain = TierListWithTiers(board, tiers.map { tier -> TierWithItems(tier, inTier[tier.id].orEmpty()) }).toDomain()
        val was = board.publishedFingerprint
        // An old fingerprint that no longer holds already reads as behind; the list need not be asked.
        if (was != null && !PublishFingerprint.holds(was, domain, images::pictureIdOf)) return
        val counts = ranked.map { inTier[it.id].orEmpty().size } + tiers.filter { it.isPool }.sumOf { inTier[it.id].orEmpty().size }
        val countsDiffer = cardsDifferFromPublished(counts, list.tierCounts, list.itemCount)
        val behind = countsDiffer ||
            !sameAsPublished(board.title, ranked.map { it.listed() }, cardsOf(tiers, inTier), community.open(list.id).getOrElse { return })
        val fingerprint = if (behind) {
            Timber.i("A board from the account has moved on from its list")
            PublishFingerprint.UNKNOWN
        } else {
            PublishFingerprint.of(domain, images::pictureIdOf)
        }
        dao.settlePublishedFingerprint(account, board.uid, list.id, was, fingerprint)
    }

    private fun TierEntity.listed() = ListedTier(label, caption, colorLight, colorDark)

    /** In the order publishing sends them: tier by tier, the pool where it sits. */
    private fun cardsOf(tiers: List<TierEntity>, inTier: Map<Long, List<TierItemEntity>>): List<ListedCard> {
        val ranked = tiers.filterNot { it.isPool }
        return tiers.flatMap { tier ->
            val where = ranked.indexOfFirst { it.id == tier.id }.takeIf { it >= 0 }
            inTier[tier.id].orEmpty().map { ListedCard(where, it.title, images.pictureIdOf(it.imageUrl) ?: it.imageUrl) }
        }
    }
}
