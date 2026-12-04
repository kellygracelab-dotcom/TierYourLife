package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf

/** A card inserted by Add and present in this board's current pool. The visible pool consumes it after scrolling. */
internal class AddedPoolCard(val id: Long, val index: Int, val shown: (Long) -> Unit)

internal val LocalAddedPoolCard = compositionLocalOf<AddedPoolCard?> { null }

@Composable
internal fun OpenPoolAfterAdd(open: () -> Unit) {
    val card = LocalAddedPoolCard.current ?: return
    LaunchedEffect(card.id) { open() }
}

@Composable
internal fun ScrollToAddedPoolCard(scroll: suspend (Int) -> Unit) {
    val card = LocalAddedPoolCard.current ?: return
    LaunchedEffect(card.id, card.index) {
        scroll(card.index)
        card.shown(card.id)
    }
}
