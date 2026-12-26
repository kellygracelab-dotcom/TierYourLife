package com.artiuillab.tieryourlife.feature.tier.board.share

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.LifecycleStartEffect
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinkUpkeep
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/**
 * While one's placing of [listId] is on screen, the link to it says what the person changes here. [board] is null
 * while it is not theirs to say; [changes] counts what they did on this screen, so what arrives from the account or
 * with a newer list is not taken for it.
 */
@Composable
fun KeepLinkCurrent(upkeep: RankingLinkUpkeep, listId: String?, board: TierList?, changes: Int, placing: (TierList) -> TierList? = { it }) {
    if (listId == null || board == null) return
    val watch = remember(upkeep, listId) { PlacingWatch(board, changes) }
    val latest by rememberUpdatedState(board)
    LaunchedEffect(watch) {
        if (upkeep.hasUnsent(listId)) placing(latest)?.let { upkeep.changed(it, listId) }
    }
    LaunchedEffect(watch, board, changes) {
        watch.renamed(board).forEach { (before, now) -> upkeep.renamed(listId, before, now) }
        if (watch.changedHere(board, changes)) placing(board)?.let { upkeep.changed(it, listId) }
    }
    LifecycleStartEffect(watch) {
        onStopOrDispose { upkeep.left(listId) }
    }
}

/** What was last seen of the placing, from the board the screen opened with. */
internal class PlacingWatch(opened: TierList, private var changes: Int) {
    private var stamp = opened.stamp()
    private var own = opened.own()

    /** Whether the person placed it otherwise: a change counted first may show only once the board is read again. */
    fun changedHere(board: TierList, changes: Int): Boolean {
        val now = board.stamp()
        if (now == stamp) return false
        val byHand = changes > this.changes
        stamp = now
        this.changes = changes
        return byHand
    }

    /** Cards the saving gave a lasting name: they had none, or an older copy of the list has a card by theirs. */
    fun renamed(board: TierList): List<Pair<TierItem, TierItem>> {
        val now = board.own()
        val named = now.values.mapNotNull { card -> own[card.id]?.takeIf { card.uid.isNotEmpty() && it.uid != card.uid }?.let { it to card } }
        own = now
        return named
    }

    private fun TierList.own() = tiers.flatMap { it.items }.filter { it.sourceIndex == null }.associateBy { it.id }

    private fun TierList.stamp() = tiers.map { tier -> listOf(tier.isPool, tier.label, tier.caption, tier.colorLight, tier.colorDark, tier.items.map { it.id }) }
}
