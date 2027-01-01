package com.artiuillab.tieryourlife.feature.tier.board

import com.artiuillab.tieryourlife.core.settings.OnceReviewMoments
import com.artiuillab.tieryourlife.core.settings.ReviewMoments
import com.artiuillab.tieryourlife.core.usage.Usage
import com.artiuillab.tieryourlife.core.usage.listFinished
import com.artiuillab.tieryourlife.feature.tier.domain.lists.allPlaced
import com.artiuillab.tieryourlife.feature.tier.domain.lists.cardCount
import com.artiuillab.tieryourlife.feature.tier.domain.lists.finishedFrom
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * One visit to a list ranked by hand, one's own or someone else's (Danylo, 01.01). Five cards or more placed
 * since the pool was last empty finish it on the spot. Fewer is a list still being put together, card by
 * card: it is finished when the person goes back from it with every card placed.
 */
class ListFinishing(
    private val moments: ReviewMoments,
    private val usage: Usage,
    private val scope: CoroutineScope,
    /** Counts towards the notifications card, once a visit. */
    private val countList: () -> Unit,
    private val shown: () -> TierList?,
) {
    /** Cards out of the pool since it was last empty. */
    private val placed = mutableSetOf<Long>()
    private var finished = false
    private var counted = false

    /** Told before the move is on screen: [seen] then finds nothing left to forget. */
    fun moved(itemId: Long, before: TierList, after: TierList) {
        if (before.allPlaced()) placed.clear()
        if (after.inPool(itemId)) placed -= itemId else if (before.inPool(itemId)) placed += itemId
        if (!after.finishedFrom(before)) return
        val atOnce = placed.size >= OnceReviewMoments.MIN_CARDS
        placed.clear()
        finished = true
        scope.launch {
            delay(ReviewMoments.FINISHED_PAUSE_MS)
            usage.listFinished(after.cardCount())
            if (atOnce) tell(after)
        }
    }

    /** The pool can also empty without a move: its last card deleted. */
    fun seen(list: TierList) {
        if (list.allPlaced()) placed.clear()
    }

    /** Back from the list, with the screen beneath it already in place. Never for an app closed over the list. */
    fun leftByBack() {
        val list = shown() ?: return
        if (finished && list.allPlaced()) tell(list)
        finished = false
    }

    /** The list was deleted or hidden: going back from that is no moment to ask. */
    fun forget() {
        finished = false
    }

    private fun tell(list: TierList) {
        if (list.cardCount() < OnceReviewMoments.MIN_CARDS) return
        moments.listFinished(list.cardCount())
        if (!counted) countList()
        counted = true
    }

    private fun TierList.inPool(itemId: Long) = tiers.any { tier -> tier.isPool && tier.items.any { it.id == itemId } }
}
