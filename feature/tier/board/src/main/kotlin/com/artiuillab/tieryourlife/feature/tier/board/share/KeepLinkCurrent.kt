package com.artiuillab.tieryourlife.feature.tier.board.share

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.LifecycleStartEffect
import com.artiuillab.tieryourlife.feature.community.domain.model.PlacingVersion
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinkUpkeep
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/**
 * One's own [board] on screen, and which version of the placing it is. [changes] counts what the person did on this
 * screen, so what arrives from the account or with a newer list is not taken for it; [saved] is the draft that last
 * became the copy here.
 */
data class PlacingOnScreen(val board: TierList, val from: PlacingVersion, val changes: Int, val saved: SavedDraft? = null)

/** [time] tells one saving on a screen from the next. */
data class SavedDraft(val id: String, val time: Int)

/** While [shown], one's placing of [listId], is on screen, the link that follows it says what the person changes here. */
@Composable
fun KeepLinkCurrent(upkeep: RankingLinkUpkeep, listId: String?, shown: PlacingOnScreen?, placing: (TierList) -> TierList? = { it }) {
    if (listId == null || shown == null) return
    val watch = remember(upkeep, listId) { PlacingWatch(shown.board, shown.changes, shown.saved) }
    val latest by rememberUpdatedState(shown)
    LaunchedEffect(watch) {
        val opened = latest
        if (upkeep.hasUnsent(listId, opened.from)) placing(opened.board)?.let { upkeep.changed(it, listId, opened.from) }
    }
    LaunchedEffect(watch, shown) {
        watch.renamed(shown.board).forEach { (before, now) -> upkeep.renamed(listId, before, now) }
        val changed = watch.changedHere(shown.board, shown.changes)
        val copy = shown.from as? PlacingVersion.Copy
        val saved = copy?.let { watch.savedHere(shown.saved) }
        when {
            saved != null -> placing(shown.board)?.let { upkeep.saved(it, listId, PlacingVersion.Draft(saved.id), copy.uid) }
            changed -> placing(shown.board)?.let { upkeep.changed(it, listId, shown.from) }
        }
    }
    LifecycleStartEffect(watch) {
        onStopOrDispose { upkeep.left(listId) }
    }
}

/** What was last seen of the placing, from the board the screen opened with. */
internal class PlacingWatch(opened: TierList, private var changes: Int, private var saved: SavedDraft? = null) {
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

    fun savedHere(now: SavedDraft?): SavedDraft? = now?.takeIf { it != saved }.also { saved = now }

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
