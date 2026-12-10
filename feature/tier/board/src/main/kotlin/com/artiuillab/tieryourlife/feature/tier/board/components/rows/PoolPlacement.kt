package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import com.artiuillab.tieryourlife.core.theme.ui.ReplacingSnackbar
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/** Available only while the tapped card belongs to a ranked tier. */
internal val LocalReturnToPool = compositionLocalOf<(() -> Unit)?> { null }

@Composable
internal fun Modifier.poolReturnTarget(returnCard: (() -> Unit)?): Modifier {
    if (returnCard == null) return this
    val current by rememberUpdatedState(returnCard)
    val label = stringResource(R.string.tier_detail_move_sheet_pool_title)
    return pointerInput(Unit) { detectTapGestures { current() } }
        .semantics {
            onClick(label) {
                current()
                true
            }
        }
}

/** The tray can fold after the last move. Undo stays reachable outside it. */
@Composable
internal fun poolMoves(
    list: TierList,
    poolId: Long?,
    snackbar: ReplacingSnackbar,
    move: (Long, Long, Int) -> Unit,
): (Long, Long, Int) -> Unit {
    val latest by rememberUpdatedState(list)
    val latestMove by rememberUpdatedState(move)
    val resources = LocalResources.current
    val undo = stringResource(R.string.tier_detail_snackbar_undo)
    return { id, to, index ->
        val from = list.where(id)
        move(id, to, index)
        val canUndo = when {
            from == null || from.fromTierId == to -> false
            to == poolId -> true
            else -> list.tiers.firstOrNull { it.id == poolId }?.items?.singleOrNull()?.id == id
        }
        if (from != null && canUndo) {
            val message = if (to == poolId) R.plurals.tier_detail_items_added_to_pool else R.plurals.board_cards_placed
            snackbar.show(resources.getQuantityString(message, 1, 1), undo) { result ->
                val atDestination = latest.id == list.id && latest.where(id)?.fromTierId == to
                if (result == SnackbarResult.ActionPerformed && atDestination && latest.tiers.any { it.id == from.fromTierId }) {
                    latestMove(id, from.fromTierId, from.fromIndex)
                }
            }
        }
    }
}
