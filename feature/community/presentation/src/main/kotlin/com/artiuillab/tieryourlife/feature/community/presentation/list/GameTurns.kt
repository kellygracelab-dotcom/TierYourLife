package com.artiuillab.tieryourlife.feature.community.presentation.list

import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

internal class GameTurns(private val state: MutableStateFlow<CommunityListUiState>, private val history: ReaderHistory) {
    private var result: TierList? = null

    fun put(board: TierList, undone: Boolean) {
        val current = state.value as? CommunityListUiState.Success ?: return
        if (undone) {
            if (current.gameStep == GameStep.Undo) turn()
        } else {
            val after = board.inWordsOf(current.shown, current.shown)
            if (history.apply(after, GameStep.Undo) != null) result = after
        }
    }

    fun turn() {
        val current = state.value as? CommunityListUiState.Success ?: return
        when (current.gameStep) {
            GameStep.Undo -> if (history.undo() && history.latest == null) {
                state.update { if (it is CommunityListUiState.Success) it.copy(gameStep = GameStep.Redo) else it }
            }
            GameStep.Redo -> result?.let { history.apply(it, GameStep.Undo) }
            null -> history.undo()
        }
    }

    fun forget() {
        result = null
    }
}
