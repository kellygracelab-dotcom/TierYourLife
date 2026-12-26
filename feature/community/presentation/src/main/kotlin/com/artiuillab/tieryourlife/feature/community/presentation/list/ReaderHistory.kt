package com.artiuillab.tieryourlife.feature.community.presentation.list

import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Only this visit owns these immutable board snapshots.
 * A step lands on the page as it is when written: what arrived meanwhile, such as whether the author is followed, stays.
 */
internal class ReaderHistory(private val state: MutableStateFlow<CommunityListUiState>) {
    private data class Step(val id: Long, val board: TierList, val showing: Showing, val arranged: Boolean, val unsaved: Boolean, val pickedUp: Boolean)
    private val undo = ArrayDeque<Step>()
    private var sequence = -1L
    val latest: Long? get() = undo.lastOrNull()?.id

    fun apply(board: TierList, game: GameStep? = null): Long? {
        while (true) {
            val current = state.value as? CommunityListUiState.Success ?: return null
            val baseline = if (current.peeking) current.mine else current.shown
            if (current.own || current.arriving || current.saving) return null
            if (board.tiers == baseline.tiers) return null
            // What Rankings has, when this is the first change to it seen here.
            val rankingAt = current.rankingAt ?: current.mine.takeIf { current.rankingShown && !current.unsaved }
            val next = current.copy(
                mine = board, arranged = true, showing = Showing.Mine, unsaved = true, pickedUp = false, gameStep = game,
                rankingAt = rankingAt, changes = current.changes + 1,
            )
            if (state.compareAndSet(current, next)) return remember(current)
        }
    }

    /** The page back to [untouched], as it opens with nothing unsaved. */
    fun startOver(untouched: CommunityListUiState.Success): Long? {
        while (true) {
            val current = state.value as? CommunityListUiState.Success ?: return null
            if (!current.pickedUp || current.arriving || current.saving) return null
            val next = current.copy(
                mine = untouched.mine, showing = untouched.showing, arranged = untouched.arranged, unsaved = false, pickedUp = false, gameStep = null,
                changes = current.changes + 1,
            )
            if (state.compareAndSet(current, next)) return remember(current)
        }
    }

    private fun remember(page: CommunityListUiState.Success): Long {
        val id = ++sequence
        undo.addLast(Step(id, page.mine, page.showing, page.arranged, page.unsaved, page.pickedUp))
        return id
    }

    fun undo(id: Long? = latest): Boolean {
        val step = undo.lastOrNull()?.takeIf { it.id == id } ?: return false
        while (true) {
            val current = state.value as? CommunityListUiState.Success ?: return false
            if (current.arriving || current.saving) return false
            val next = current.copy(
                mine = step.board, showing = step.showing, arranged = step.arranged, unsaved = step.unsaved, pickedUp = step.pickedUp, gameStep = null,
                changes = current.changes + 1,
            )
            if (state.compareAndSet(current, next)) {
                undo.removeLast()
                return true
            }
        }
    }

    fun clear() = undo.clear()
}
