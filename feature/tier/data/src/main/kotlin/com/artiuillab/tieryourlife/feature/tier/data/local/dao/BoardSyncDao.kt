package com.artiuillab.tieryourlife.feature.tier.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.BoardSyncEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.PictureSyncEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierItemEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierListEntity
import com.artiuillab.tieryourlife.feature.tier.data.sync.FreshUids
import com.artiuillab.tieryourlife.feature.tier.domain.sync.PublishFingerprint
import java.util.UUID

/** One tier and the cards in it, as they arrive from the account. */
data class IncomingTier(val tier: TierEntity, val items: List<TierItemEntity>)

/** An account's boards with all their tiers and cards, read together. */
data class Library(val boards: List<TierListEntity>, val tiers: List<TierEntity>, val items: List<TierItemEntity>)

/** The uids a write had to change, because another board here held them: as sent, to as kept. */
class Renamed {
    val tiers = mutableMapOf<String, String>()
    val items = mutableMapOf<String, String>()
}

/**
 * Sync's own queries, apart from [TierDao] in the one way that matters: they
 * include the trash. A backup that dropped it would throw away someone's undo
 * along with their phone.
 */
@Dao
interface BoardSyncDao {

    @Query("SELECT * FROM board_sync")
    suspend fun allSyncRecords(): List<BoardSyncEntity>

    @Query("SELECT * FROM board_sync WHERE account = :account")
    suspend fun syncRecordsOf(account: String): List<BoardSyncEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun remember(record: BoardSyncEntity)

    @Query("SELECT * FROM board_sync WHERE account = :account AND listUid = :listUid")
    suspend fun syncRecordOf(account: String, listUid: String): BoardSyncEntity?

    /**
     * Not a column the edited trigger watches: the star is not an edit. Only over the star [seenAt]
     * and [seenChangedAt] a run read: one put on or taken off here since is later than any answer
     * already on its way, and stays (Codex A11). False when it did.
     */
    @Query(
        "UPDATE tier_lists SET favouritedAt = :at, favouriteChangedAt = :changedAt " +
            "WHERE id = :id AND favouritedAt IS :seenAt AND favouriteChangedAt IS :seenChangedAt",
    )
    suspend fun replaceStar(id: Long, at: Long?, changedAt: Long?, seenAt: Long?, seenChangedAt: Long?): Int

    @Query("DELETE FROM board_sync WHERE account = :account AND listUid = :listUid")
    suspend fun forget(account: String, listUid: String)

    @Query("DELETE FROM board_sync WHERE account = '${BoardSyncEntity.UNCLAIMED}' AND listUid IN (:listUids)")
    suspend fun forgetUnclaimed(listUids: List<String>)

    /** [considered] are the unclaimed rows looked at; the ones not [claimed] among them go. */
    @Transaction
    suspend fun claim(considered: List<String>, claimed: List<BoardSyncEntity>) {
        forgetUnclaimed(considered)
        claimed.forEach { remember(it) }
    }

    @Query("DELETE FROM picture_sync WHERE account = :account")
    suspend fun forgetPicturesOf(account: String)

    @Query("SELECT pictureId FROM picture_sync WHERE account = :account")
    suspend fun sentPictureIds(account: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun rememberPicture(record: PictureSyncEntity)

    /** Trashed cards included: restoring one to a blank tile is not restoring it. */
    @Query(
        """
        SELECT DISTINCT i.imageUrl FROM tier_items i
            JOIN tiers t ON i.tierId = t.id
            JOIN tier_lists l ON t.tierListId = l.id
        WHERE i.imageUrl IS NOT NULL AND l.ownerUid = :owner
        """,
    )
    suspend fun imageUrlsOf(owner: String): List<String>

    @Query("UPDATE tier_items SET imageUrl = :imageUrl WHERE uid = :itemUid")
    suspend fun setItemImage(itemUid: String, imageUrl: String)

    /** A cover is one picture too, and a board in the trash keeps its own. */
    @Query("SELECT DISTINCT coverImageUrl FROM tier_lists WHERE coverImageUrl IS NOT NULL AND ownerUid = :owner")
    suspend fun coverUrlsOf(owner: String): List<String>

    /** Only onto a board with no cover of its own: one chosen here wins. */
    @Query("UPDATE tier_lists SET coverImageUrl = :path WHERE uid = :uid AND coverImageUrl IS NULL AND coverImageUrls IS NULL")
    suspend fun learnCover(uid: String, path: String)

    /** Written as it already was, so a screen showing the cover draws the file that has just arrived. */
    @Query("UPDATE tier_lists SET coverImageUrl = :path WHERE coverImageUrl = :path")
    suspend fun coverArrived(path: String)

    /** Every board on the phone, whoever's: only for questions about the phone as a whole. */
    @Query("SELECT * FROM tier_lists")
    suspend fun allBoards(): List<TierListEntity>

    /** One account's boards, trash included, but no draft. Another's are never sent, whoever is signed in. */
    @Query("SELECT * FROM tier_lists WHERE ownerUid = :owner AND draft = 0")
    suspend fun boardsOf(owner: String): List<TierListEntity>

    /** [boardsOf] with every tier and card, in three reads rather than two for each board (Codex AD32). */
    @Transaction
    suspend fun libraryOf(owner: String): Library = Library(boardsOf(owner), tiersOfBoardsOf(owner), itemsOfBoardsOf(owner))

    @Query("SELECT t.* FROM tiers t JOIN tier_lists l ON t.tierListId = l.id WHERE l.ownerUid = :owner AND l.draft = 0")
    suspend fun tiersOfBoardsOf(owner: String): List<TierEntity>

    @Query(
        """
        SELECT i.* FROM tier_items i
            JOIN tiers t ON i.tierId = t.id
            JOIN tier_lists l ON t.tierListId = l.id
        WHERE l.ownerUid = :owner AND l.draft = 0
        """,
    )
    suspend fun itemsOfBoardsOf(owner: String): List<TierItemEntity>

    /** Not touching editedAt: nothing about the board changed, and stamping it would make every phone re-send an identical board. */
    @Query("UPDATE tier_lists SET publishedId = NULL, publishedRevision = NULL WHERE publishedId IN (:goneIds) AND ownerUid = :owner")
    suspend fun forgetPublished(owner: String, goneIds: List<String>)

    /**
     * As [forgetPublished], leaves editedAt alone; only a board that claims
     * nothing takes the id. What the list holds is not known, so the board
     * shows as behind it until the next Update says otherwise.
     */
    @Query(
        "UPDATE tier_lists SET publishedId = :publishedId, publishedFingerprint = '${PublishFingerprint.UNKNOWN}' " +
            "WHERE uid = :uid AND ownerUid = :owner AND publishedId IS NULL AND rankingOf IS NULL AND deletedAt IS NULL",
    )
    suspend fun relinkPublished(owner: String, uid: String, publishedId: String)

    /**
     * A board that came from the account knows its list's id but not what was
     * sent, and one kept from before rows counted cannot tell every move.
     * Once compared with the list: its own fingerprint when the two match,
     * [PublishFingerprint.UNKNOWN] when not, which reads as behind until the
     * next Update. Only over the fingerprint it was compared with ([was]);
     * leaves editedAt alone, as [relinkPublished] does.
     */
    @Query(
        "UPDATE tier_lists SET publishedFingerprint = :fingerprint " +
            "WHERE uid = :uid AND ownerUid = :owner AND publishedId = :publishedId AND publishedFingerprint IS :was",
    )
    suspend fun settlePublishedFingerprint(owner: String, uid: String, publishedId: String, was: String?, fingerprint: String)

    @Query("UPDATE tier_lists SET title = :title WHERE uid = :uid")
    suspend fun renameBoard(uid: String, title: String)

    // The settle* writes change a text only if it is still what was read, so
    // an edit made in between is not undone.

    @Query("UPDATE tier_lists SET title = :now WHERE id = :id AND title = :was")
    suspend fun settleBoardTitle(id: Long, was: String, now: String)

    @Query("UPDATE tiers SET label = :now WHERE id = :id AND label = :was")
    suspend fun settleTierLabel(id: Long, was: String, now: String)

    @Query("UPDATE tiers SET caption = :now WHERE id = :id AND caption = :was")
    suspend fun settleTierCaption(id: Long, was: String, now: String?)

    @Query("UPDATE tier_items SET title = :now WHERE id = :id AND title = :was")
    suspend fun settleItemTitle(id: Long, was: String, now: String)

    @Query("UPDATE tier_items SET credit = :now WHERE id = :id AND credit = :was")
    suspend fun settleItemCredit(id: Long, was: String, now: String?)

    /**
     * Whatever [block] writes lands together or not at all: a board and the
     * record of agreeing on it, written apart, left a run killed in between
     * with a duplicate next time, or a trashed board deleted for good.
     */
    @Transaction
    suspend fun together(block: suspend () -> Unit) = block()

    @Query("SELECT * FROM tier_lists WHERE uid = :uid")
    suspend fun boardByUid(uid: String): TierListEntity?

    @Query("SELECT * FROM tiers WHERE tierListId = :boardId ORDER BY position ASC, uid ASC")
    suspend fun tiersOf(boardId: Long): List<TierEntity>

    @Query(
        """
        SELECT i.* FROM tier_items i
            JOIN tiers t ON i.tierId = t.id
        WHERE t.tierListId = :boardId
        ORDER BY i.position ASC, i.uid ASC
        """,
    )
    suspend fun itemsOf(boardId: Long): List<TierItemEntity>

    @Insert
    suspend fun insertBoard(board: TierListEntity): Long

    @Insert
    suspend fun insertTier(tier: TierEntity): Long

    @Insert
    suspend fun insertItem(item: TierItemEntity)

    @Update
    suspend fun updateBoard(board: TierListEntity)

    @Query("DELETE FROM tier_lists WHERE uid = :uid")
    suspend fun deleteBoardByUid(uid: String)

    @Query("UPDATE tier_lists SET deletedAt = :deletedAt WHERE uid = :uid")
    suspend fun trashBoard(uid: String, deletedAt: Long)

    /** A board arriving for the first time, under the uid the account keeps it as. */
    @Transaction
    suspend fun addBoard(board: TierListEntity, tiers: List<IncomingTier>) {
        val boardId = insertBoard(board.copy(id = 0))
        val renamed = Renamed()
        writeContents(boardId, tiers, renamed)
        settlePlay(boardId, board.play, renamed)
    }

    /** Together, so a run that dies between the two does not bring the same board down again as another copy. */
    @Transaction
    suspend fun addBoardRemembering(board: TierListEntity, tiers: List<IncomingTier>, record: BoardSyncEntity) {
        addBoard(board, tiers)
        remember(record)
    }

    /**
     * Replaces a board's contents, keeping its row and uid, and the row of
     * every tier and card that is still on it, matched by uid: a screen open
     * on the board holds those ids, and a Play session that applied its order
     * to ids written over found no cards and moved nothing.
     */
    @Transaction
    suspend fun replaceContents(board: TierListEntity, tiers: List<IncomingTier>) {
        updateBoard(board)
        val tiersHere = tiersOf(board.id).associateBy { it.uid }
        val itemsHere = itemsOf(board.id).associateBy { it.uid }
        val keptTiers = mutableSetOf<Long>()
        val keptItems = mutableSetOf<Long>()
        val renamed = Renamed()
        tiers.forEach { incoming ->
            val tierHere = tiersHere[incoming.tier.uid]
            val tierId = if (tierHere != null) {
                updateTier(incoming.tier.copy(id = tierHere.id, tierListId = board.id))
                tierHere.id
            } else {
                insertTierWithFreeUid(incoming.tier.copy(tierListId = board.id), renamed.tiers)
            }
            keptTiers += tierId
            incoming.items.forEach { item ->
                val itemHere = itemsHere[item.uid]
                if (itemHere != null) {
                    updateItem(item.copy(id = itemHere.id, tierId = tierId))
                    keptItems += itemHere.id
                } else {
                    insertItemWithFreeUid(item.copy(tierId = tierId), renamed.items)
                }
            }
        }
        // Cards first: one moved out of a tier that goes has already been rewritten above.
        deleteItems(itemsHere.values.map { it.id }.filterNot { it in keptItems })
        deleteTiers(tiersHere.values.map { it.id }.filterNot { it in keptTiers })
        settlePlay(board.id, board.play, renamed)
    }

    /**
     * The game names cards and tiers by uid, so one that had to take a new
     * uid here is renamed in it too; a game naming one the board lacks goes.
     */
    suspend fun settlePlay(boardId: Long, play: String?, renamed: Renamed) {
        if (play == null || (renamed.tiers.isEmpty() && renamed.items.isEmpty())) return
        val tiers = tiersOf(boardId).associate { it.uid to it.uid } + renamed.tiers
        val items = itemsOf(boardId).associate { it.uid to it.uid } + renamed.items
        setPlay(boardId, FreshUids(tiers, items).play(play))
    }

    @Query("UPDATE tier_lists SET play = :play WHERE id = :id")
    suspend fun setPlay(id: Long, play: String?)

    @Update
    suspend fun updateTier(tier: TierEntity)

    @Update
    suspend fun updateItem(item: TierItemEntity)

    @Query("DELETE FROM tier_items WHERE id IN (:ids)")
    suspend fun deleteItems(ids: List<Long>)

    @Query("DELETE FROM tiers WHERE id IN (:ids)")
    suspend fun deleteTiers(ids: List<Long>)

    /**
     * A uid another board here already holds is replaced: the account keeps
     * uids per board, so the same game started on the site and on the phone
     * arrives under the uid it already has here.
     */
    suspend fun writeContents(boardId: Long, tiers: List<IncomingTier>, renamed: Renamed = Renamed()) {
        tiers.forEach { incoming ->
            val tierId = insertTierWithFreeUid(incoming.tier.copy(tierListId = boardId), renamed.tiers)
            incoming.items.forEach { item -> insertItemWithFreeUid(item.copy(tierId = tierId), renamed.items) }
        }
    }

    suspend fun insertTierWithFreeUid(tier: TierEntity, renamed: MutableMap<String, String> = mutableMapOf()): Long {
        val uid = if (tierUidTaken(tier.uid)) UUID.randomUUID().toString() else tier.uid
        if (uid != tier.uid) renamed[tier.uid] = uid
        return insertTier(tier.copy(id = 0, uid = uid))
    }

    suspend fun insertItemWithFreeUid(item: TierItemEntity, renamed: MutableMap<String, String> = mutableMapOf()) {
        val uid = if (itemUidTaken(item.uid)) UUID.randomUUID().toString() else item.uid
        if (uid != item.uid) renamed[item.uid] = uid
        insertItem(item.copy(id = 0, uid = uid))
    }

    @Query("SELECT EXISTS(SELECT 1 FROM tiers WHERE uid = :uid)")
    suspend fun tierUidTaken(uid: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM tier_items WHERE uid = :uid)")
    suspend fun itemUidTaken(uid: String): Boolean
}
