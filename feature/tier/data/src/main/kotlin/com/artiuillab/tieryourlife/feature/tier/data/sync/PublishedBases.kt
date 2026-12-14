package com.artiuillab.tieryourlife.feature.tier.data.sync

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.BoardSyncEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierListEntity
import timber.log.Timber

/**
 * An Update's base in the account's copy of a board (Proxy 14.12): the
 * published list's revision the board was last sent at or found the same
 * as, which another phone edits from. It is in no fingerprint: it moves when
 * the list is published, not when the board is edited.
 */
internal class PublishedBases(private val preferences: AppPreferences) {

    /** The board's base, when it has one worth keeping. */
    fun of(board: TierListEntity): Long? = board.publishedRevision?.takeIf { board.publishedId != null && board.deletedAt == null }

    /** What the account holds now: the base a write carried. One that said none leaves the account's as it was. */
    fun sent(account: String, board: TierListEntity) {
        of(board)?.let { preferences.setSentBase(account, board.uid, it) }
    }

    /** A board that came from the account brought its base with it. */
    fun arrived(account: String, uid: String, base: Long?) {
        base?.let { preferences.setSentBase(account, uid, it) }
    }

    /** Boards the account keeps whose base there is not this one's. */
    fun behind(account: String, boards: List<TierListEntity>, kept: Set<String>): List<TierListEntity> =
        boards.filter { board -> board.uid in kept && of(board).let { it != null && it != preferences.sentBase(account, board.uid) } }

    /**
     * Boards whose base is newer than the account's and that are otherwise as
     * the account has them go up alone; a board with an edit of its own takes
     * its base up with that edit. Answers how many were refused.
     */
    suspend fun settle(
        account: String,
        boards: List<TierListEntity>,
        records: List<BoardSyncEntity>,
        fingerprintOf: suspend (TierListEntity) -> String,
        carryOn: suspend () -> Boolean,
        send: suspend (TierListEntity, BoardSyncEntity) -> Unit,
    ): Int {
        val agreed = records.associateBy { it.listUid }
        var refused = 0
        for (board in behind(account, boards, agreed.keys)) {
            if (!carryOn()) break
            val record = agreed.getValue(board.uid)
            if (fingerprintOf(board) == record.fingerprint) {
                runSuspendCatching { send(board, record) }.onFailure { failure ->
                    refused++
                    Timber.w(failure, "Board sync: the base of %s did not go through", board.uid)
                }
            }
        }
        return refused
    }
}

/**
 * Two contents made one: the lower base (Proxy 14.12). An older base only
 * costs a comparison; one newer than the content could put the board over a
 * version nobody saw. A side that knows none makes the board know none.
 */
internal fun lowerBase(ours: TierListEntity, theirs: TierListEntity): Long? {
    val bases = listOf(ours.publishedRevision, theirs.publishedRevision)
    return if (ours.publishedId == null || ours.publishedId != theirs.publishedId || null in bases) null else bases.filterNotNull().min()
}
