package com.artiuillab.tieryourlife.feature.community.domain.repository

import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Keeps the link to one's own placing saying what the board says (Coordinator, 26.12.2026): a friend it was sent to
 * earlier would see an older one. Nothing is said to the person when that does not go; it goes with the next change or
 * the next opening. The website does the same (useLinkUpkeep.ts).
 */
interface RankingLinkUpkeep {
    /** The person changed [board], their placing of [listId]. It goes once they pause. */
    fun changed(board: TierList, listId: String)

    /** The screen is left: whatever waits goes now. */
    fun left(listId: String)

    suspend fun hasUnsent(listId: String): Boolean

    fun renamed(listId: String, before: TierItem, now: TierItem)

    /** The lists whose link has just been brought up to date. */
    val said: Flow<String> get() = emptyFlow()

    data object None : RankingLinkUpkeep {
        override fun changed(board: TierList, listId: String) = Unit
        override fun left(listId: String) = Unit
        override suspend fun hasUnsent(listId: String): Boolean = false
        override fun renamed(listId: String, before: TierItem, now: TierItem) = Unit
    }
}
