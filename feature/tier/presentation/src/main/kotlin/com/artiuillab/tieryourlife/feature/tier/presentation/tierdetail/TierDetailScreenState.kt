package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateReview
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.UpdateDone
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListSummary

/** Everything the board screen draws, as one value. */
data class TierDetailScreenState(
    val board: TierDetailUiState = TierDetailUiState.Loading,
    /**
     * For the column beside this board on a wide window, read only once the
     * window has room for it. Read here: the list screen is not on the stack
     * when this one is.
     */
    val allLists: List<TierListSummary> = emptyList(),
    val signedIn: Boolean = false,
    /** The signed-in person's name, for what their published lists say about them. */
    val ownName: String? = null,
    val publish: PublishState = PublishState(),
    /** Made by New list with nothing done on it yet: Back leaves nothing behind. */
    val untouchedDraft: Boolean = false,
    val addedPoolCard: Long? = null,
    /** How many times the person changed the board on this screen, by hand or by a game. */
    val changes: Int = 0,
)

data class PublishState(
    val publishing: Boolean = false,
    val error: PublishError? = null,
    /**
     * Only ever said with proof: a board published before what was sent was
     * recorded reads as false, and the row offers to send it again anyway.
     */
    val publishedIsBehind: Boolean = false,
    /**
     * Whether every card of the board [publishedIsBehind] speaks of was placed. Kept with it: going by the board
     * as shown, a card put back in its place lit Update up for a moment before Share (Danylo, 01.01.2027).
     */
    val updateFilled: Boolean? = null,
    /** What the switch reads while the request is in flight; waiting for the server read as a tap that missed. */
    val publicPending: Boolean? = null,
    /** Set when the switch was turned on and the list has no category yet. */
    val categoryWanted: Boolean = false,
    /** Out, but waiting for approval before the feed: its link opens all the same. */
    val awaitingApproval: Boolean = false,
    /** What staff make of the author's last Update; others see the approved list meanwhile. */
    val updateReview: UpdateReview? = null,
    /** A publish on its way failed for want of a connection, and goes once one is back. */
    val waitingForConnection: Boolean = false,
    /** What the last Update came to, said on the button for a moment (Designer 14.12). */
    val done: UpdateDone? = null,
    /** The list was changed somewhere else since this board's base: a dot on Update. */
    val changedElsewhere: Boolean = false,
)
