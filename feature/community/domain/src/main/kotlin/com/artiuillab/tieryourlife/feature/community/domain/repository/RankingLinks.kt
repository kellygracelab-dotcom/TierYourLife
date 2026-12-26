package com.artiuillab.tieryourlife.feature.community.domain.repository

import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/**
 * The link to a reader's own placing of somebody's list, tieryourlife.com/r/{code}. One for each list and
 * person on this device: sharing again changes what it opens, not its address.
 */
interface RankingLinks {
    /** True while [share] has a link here to change, and [turnOff] one to take away. */
    suspend fun has(listId: String): Boolean

    /** [board]'s placing behind the link, whose address this answers with; refused with [RankingLinkRefused]. */
    suspend fun share(board: TierList, listId: String): Result<String>

    suspend fun turnOff(listId: String): Result<Unit>

    /** Screens drawn where nothing is shared. */
    data object None : RankingLinks {
        override suspend fun has(listId: String): Boolean = false
        override suspend fun share(board: TierList, listId: String): Result<String> = Result.failure(RankingLinkRefused(RankingLinkRefusal.Failed))
        override suspend fun turnOff(listId: String): Result<Unit> = Result.success(Unit)
    }
}

class RankingLinkRefused(val reason: RankingLinkRefusal) : Exception()

sealed interface RankingLinkRefusal {
    /** The author published the list again since this placing was begun. */
    data object ListChanged : RankingLinkRefusal

    /** Cards of one's own are checked and kept for an account only. */
    data object SignInForOwnCards : RankingLinkRefusal

    /** No more new links today, for the site or for this person. */
    data object Limit : RankingLinkRefusal

    /** What publishing would be refused for as well: a photograph, a ban, a list that is gone. */
    data class AsPublishing(val error: PublishError) : RankingLinkRefusal

    data object Failed : RankingLinkRefusal
}
