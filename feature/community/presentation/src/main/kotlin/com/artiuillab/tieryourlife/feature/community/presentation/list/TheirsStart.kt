package com.artiuillab.tieryourlife.feature.community.presentation.list

import com.artiuillab.tieryourlife.feature.tier.domain.lists.returningAllToPool
import com.artiuillab.tieryourlife.feature.tier.domain.lists.withItemMoved
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * The reader's own version put in place in one step, each with Undo and none
 * asked about first, as on the web: a move on their placing before there is a
 * version, their placing again from the menu, and every card back in the pool.
 */
internal class TheirsStart(
    private val state: MutableStateFlow<CommunityListUiState>,
    private val scope: CoroutineScope,
    private val tell: suspend (ListNotice) -> Unit,
    private val history: ReaderHistory,
    private val untouched: () -> CommunityListUiState.Success?,
) {
    private var noticeId: Long? = null

    /**
     * A move while their placing is on screen and the reader has no version
     * yet: theirs, a chosen reader's included, becomes Mine with that one move
     * made. The board stays as it was under the finger.
     */
    fun move(current: CommunityListUiState.Success, itemId: Long, toTierId: Long, toPosition: Int) {
        // Cards another reader added stay in their version: Mine on this page holds the list's cards only.
        if (itemId !in current.listCards() || current.peeking) return
        replace(current, { name, id -> ListNotice.StartedFromTheirs(name, replaced = false, undoId = id) }) {
            it.theirsCards().withItemMoved(itemId, toTierId, toPosition)
        }
    }

    /** "Back to Olena's ranking": Mine becomes the placing the left half holds. */
    fun backToTheirs() {
        val current = (state.value as? CommunityListUiState.Success)?.takeIf { it.twoHalves && !it.arriving } ?: return
        replace(current, { name, id -> ListNotice.StartedFromTheirs(name, replaced = true, undoId = id) }) { it.theirsCards() }
    }

    /** "Start from scratch": every card of Mine back in the pool. */
    fun startFromScratch() {
        val current = (state.value as? CommunityListUiState.Success)?.takeIf { !it.own && !it.arriving && it.minePlaced } ?: return
        replace(current, { _, id -> ListNotice.StartedFromScratch(id) }) { it.mine.returningAllToPool() }
    }

    /** "Start over", beside what was picked up from an earlier visit: the page as it opens without it. */
    fun startOver() {
        told(untouched()?.let(history::startOver) ?: return, ListNotice::StartedOver)
    }

    /** Mine as it was before, and the page as it showed it. */
    fun undo() {
        noticeId?.let(::undo)
    }

    fun undo(id: Long) {
        if (history.undo(id)) forget(id)
    }

    fun forget() {
        noticeId?.let { forget(it) }
    }

    fun forget(id: Long) {
        if (id != noticeId) return
        noticeId = null
        scope.launch { tell(ListNotice.TheirsUndoDismissed(id)) }
    }

    private fun replace(
        current: CommunityListUiState.Success,
        notice: (name: String?, undoId: Long) -> ListNotice,
        newMine: (CommunityListUiState.Success) -> TierList,
    ) {
        told(history.apply(newMine(current), anew = true) ?: return) { id -> notice(current.theirsName, id) }
    }

    private fun told(id: Long, notice: (Long) -> ListNotice) {
        forget()
        noticeId = id
        scope.launch { tell(notice(id)) }
    }

    /** Their placing in Mine's frame, without the cards another reader added. */
    private fun CommunityListUiState.Success.theirsCards(): TierList {
        val listCards = listCards()
        return mine.copy(tiers = theirs.tiers.map { tier -> tier.copy(items = tier.items.filter { it.id in listCards }) })
    }

    private fun CommunityListUiState.Success.listCards(): Set<Long> = list.tiers.flatMap { it.items }.mapTo(mutableSetOf()) { it.id }
}
