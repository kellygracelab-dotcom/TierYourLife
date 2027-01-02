package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artiuillab.tieryourlife.feature.tier.board.components.note.Thoughts
import com.artiuillab.tieryourlife.feature.tier.board.components.note.ThoughtsAskSheet

/** What the board's screens are given of [board], with its question over them while there is one. */
@Composable
internal fun boardThoughts(board: BoardThoughts): Thoughts {
    val state by board.state.collectAsStateWithLifecycle()
    state.ask?.let { ThoughtsAskSheet(it, board) }
    return Thoughts(state, board)
}

/** The words alone can give Update something to send. */
internal fun Thoughts.behindOr(boardIsBehind: Boolean): Boolean = boardIsBehind || state.behind
