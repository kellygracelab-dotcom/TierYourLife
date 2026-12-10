package com.artiuillab.tieryourlife.feature.community.presentation.list

import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.flow.MutableStateFlow

/** Only this visit owns these immutable board snapshots. No editor operation writes a draft. */
internal class ReaderHistory(private val state: MutableStateFlow<CommunityListUiState>) {
    private data class Step(val id: Long, val board: TierList, val showing: Showing, val arranged: Boolean, val unsaved: Boolean)
    private val undo = ArrayDeque<Step>()
    private var sequence = -1L
    val latest: Long? get() = undo.lastOrNull()?.id

    fun apply(board: TierList, game: GameStep? = null): Long? {
        val current = state.value as? CommunityListUiState.Success ?: return null
        val baseline = if (current.peeking) current.mine else current.shown
        if (current.own || current.arriving || current.saving) return null
        if (board.tiers == baseline.tiers) return null
        val id = ++sequence
        undo.addLast(Step(id, current.mine, current.showing, current.arranged, current.unsaved))
        // What Rankings has, when this is the first change to it seen here.
        val rankingAt = current.rankingAt ?: current.mine.takeIf { current.rankingShown && !current.unsaved }
        state.value = current.copy(mine = board, arranged = true, showing = Showing.Mine, unsaved = true, gameStep = game, rankingAt = rankingAt)
        return id
    }

    fun undo(id: Long? = latest): Boolean {
        val step = undo.lastOrNull()?.takeIf { it.id == id } ?: return false
        val current = state.value as? CommunityListUiState.Success ?: return false
        if (current.arriving || current.saving) return false
        undo.removeLast()
        state.value = current.copy(mine = step.board, showing = step.showing, arranged = step.arranged, unsaved = step.unsaved, gameStep = null)
        return true
    }

    fun clear() = undo.clear()
}
