package com.artiuillab.tieryourlife.feature.community.domain.repository

import com.artiuillab.tieryourlife.feature.community.domain.model.PlacingVersion
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/**
 * The link to a reader's own placing of somebody's list, tieryourlife.com/r/{code}. One for each list and
 * person on this device: sharing again changes what it opens, not its address. It remembers which version of the
 * placing it was last shared from: another one's changes reach it by the next press alone.
 */
interface RankingLinks {
    /** True while [share] has a link here to change, and [turnOff] one to take away. */
    suspend fun has(listId: String): Boolean

    /** [board]'s placing behind the link, whose address this answers with; refused with [RankingLinkRefused]. */
    suspend fun share(board: TierList, listId: String, from: PlacingVersion): Result<String>

    /** What the link was last shared from; null without a link, or with one from before this was kept. */
    suspend fun sharedFrom(listId: String): PlacingVersion?

    suspend fun turnOff(listId: String): Result<Unit>

    /**
     * A link already there says [board]'s placing, with no press: none is made, and no card of one's own goes that
     * did not go with a press, since the person was told of those alone. Nothing placed changes nothing, and neither
     * does a version the link does not follow.
     */
    suspend fun refresh(board: TierList, listId: String, from: PlacingVersion): Result<Unit>

    /** Changed here and not said by the link yet; nothing where no link follows [from]. */
    suspend fun noteUnsent(listId: String, from: PlacingVersion)

    suspend fun hasUnsent(listId: String, from: PlacingVersion): Boolean

    suspend fun follows(listId: String, version: PlacingVersion): Boolean

    /** [draft] is the copy [uid] now: a link that followed the one follows the other. */
    suspend fun saved(listId: String, draft: PlacingVersion.Draft, uid: String)

    /** The account's link [code], made on another device, is changed on this one from the copy [uid] on. */
    suspend fun adopt(listId: String, code: String, uid: String)

    /** The card of one's own that went as [before] is called [now], saved to a board since. */
    suspend fun renamed(listId: String, before: TierItem, now: TierItem)

    /** Screens drawn where nothing is shared. */
    data object None : RankingLinks {
        override suspend fun has(listId: String): Boolean = false
        override suspend fun share(board: TierList, listId: String, from: PlacingVersion): Result<String> =
            Result.failure(RankingLinkRefused(RankingLinkRefusal.Failed))
        override suspend fun sharedFrom(listId: String): PlacingVersion? = null
        override suspend fun turnOff(listId: String): Result<Unit> = Result.success(Unit)
        override suspend fun refresh(board: TierList, listId: String, from: PlacingVersion): Result<Unit> = Result.success(Unit)
        override suspend fun noteUnsent(listId: String, from: PlacingVersion) = Unit
        override suspend fun hasUnsent(listId: String, from: PlacingVersion): Boolean = false
        override suspend fun follows(listId: String, version: PlacingVersion): Boolean = false
        override suspend fun saved(listId: String, draft: PlacingVersion.Draft, uid: String) = Unit
        override suspend fun adopt(listId: String, code: String, uid: String) = Unit
        override suspend fun renamed(listId: String, before: TierItem, now: TierItem) = Unit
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
