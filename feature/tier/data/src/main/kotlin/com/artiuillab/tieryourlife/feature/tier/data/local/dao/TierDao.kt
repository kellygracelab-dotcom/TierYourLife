package com.artiuillab.tieryourlife.feature.tier.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierItemEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierListEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.relation.TierListWithTiers
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import com.artiuillab.tieryourlife.feature.tier.domain.model.DefaultTierColors
import com.artiuillab.tieryourlife.feature.tier.domain.model.PictureAttribution
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import java.util.UUID

/** What [TierDao.addItemToPool] answers for a board with no room left; no row id is ever this. */
internal const val NO_ROOM = -1L

@Dao
interface TierDao {

    /** [NO_ROOM] when the board already holds [TierList.MAX_CARDS] cards. */
    @Transaction
    suspend fun addItemToPool(tierListId: Long, title: String, imageUrl: String?, source: String = "MANUAL"): Long {
        if (roomOn(tierListId) <= 0) return NO_ROOM
        val poolTier = getAllTiersByTierListId(tierListId).first { it.isPool }

        shiftTierPositionsFrom(poolTier.id, 0)
        return insertTierItem(
            tierItem = TierItemEntity(
                tierId = poolTier.id,
                position = 0,
                title = title,
                imageUrl = imageUrl,
                source = source,
            ),
        )
    }

    /** IDs of the cards actually inserted by this transaction, in display order. */
    @Transaction
    suspend fun addItemsToPool(tierListId: Long, items: List<NewPoolItem>): List<Long> {
        if (getTierListById(tierListId) == null) return emptyList()
        val poolTier = getAllTiersByTierListId(tierListId).first { it.isPool }
        val fitting = items.take(roomOn(tierListId).coerceAtLeast(0))

        if (fitting.isEmpty()) return emptyList()
        shiftTierPositionsFrom(poolTier.id, 0, fitting.size)
        return fitting.mapIndexed { index, item ->
            insertTierItem(
                TierItemEntity(
                    tierId = poolTier.id,
                    position = index,
                    title = item.title,
                    imageUrl = item.imageUrl,
                    source = sourceOf(item),
                    credit = item.credit,
                    attribution = item.attribution,
                ),
            )
        }
    }

    /** Cards the board can still take: a larger one from before keeps all of its own, and takes none. */
    suspend fun roomOn(tierListId: Long): Int = TierList.MAX_CARDS - countLiveCards(tierListId)

    @Query("SELECT COUNT(*) FROM tier_items WHERE deletedAt IS NULL AND tierId IN (SELECT id FROM tiers WHERE tierListId = :tierListId)")
    suspend fun countLiveCards(tierListId: Long): Int

    @Transaction
    suspend fun createTierListFromTemplate(
        title: String,
        authorName: String,
        tiers: List<NewTemplateTier>,
        items: List<NewPoolItem>,
        takenFrom: String?,
        owner: String?,
        metadata: TierListEntity? = null,
        reuseRankingCopy: Boolean = false,
        requireNew: Boolean = false,
    ): Long {
        if (reuseRankingCopy && takenFrom != null) {
            activeCopyId(takenFrom, owner)?.let {
                check(!requireNew) { "Another reader visit saved this list" }
                return it
            }
        }
        val tierListId = insertTierList(
            metadata?.copy(id = 0, title = title, authorName = authorName, takenFrom = takenFrom, ownerUid = owner)
                ?: TierListEntity(title = title, authorName = authorName, takenFrom = takenFrom, ownerUid = owner),
        )

        tiers.forEachIndexed { index, tier ->
            val tierId = insertTier(
                TierEntity(
                    tierListId = tierListId,
                    position = index,
                    label = tier.label,
                    caption = tier.caption,
                    colorLight = tier.colorLight,
                    colorDark = tier.colorDark,
                ),
            )
            tier.items.forEachIndexed { position, item -> insertTierItem(templateItem(tierId, position, item)) }
        }

        val poolTierId = insertTier(
            TierEntity(
                tierListId = tierListId,
                position = tiers.size,
                label = "Unranked",
                colorLight = DefaultTierColors.POOL_LIGHT,
                colorDark = DefaultTierColors.POOL_DARK,
                isPool = true,
            ),
        )

        items.forEachIndexed { index, item -> insertTierItem(templateItem(poolTierId, index, item)) }

        return tierListId
    }

    @Transaction
    suspend fun reviseReaderCopy(previous: TierList, board: TierList, owner: String?, version: Long) =
        reconcileReaderCopy(previous, board, owner, version)

    private suspend fun templateItem(tierId: Long, position: Int, item: NewPoolItem) = TierItemEntity(
        tierId = tierId,
        uid = freeUid(item.uid),
        position = position,
        title = item.title,
        imageUrl = item.imageUrl,
        source = sourceOf(item),
        credit = item.credit,
        sourceIndex = item.sourceIndex,
        attribution = item.attribution,
        focusX = item.focus?.x,
        focusY = item.focus?.y,
        focusZoom = item.focus?.zoom,
    )

    /** The card's own lasting name; another when it has none, or a board already has a card by it. */
    suspend fun freeUid(uid: String): String =
        if (uid.isEmpty() || countItemsNamed(uid) > 0) UUID.randomUUID().toString() else uid

    @Query("SELECT COUNT(*) FROM tier_items WHERE uid = :uid")
    suspend fun countItemsNamed(uid: String): Int

    private fun sourceOf(item: NewPoolItem) =
        if (PictureAttribution.isTmdb(item.imageUrl, item.attribution)) "TMDB" else "MANUAL"

    // `IS`, not `=`: null is an owner too, the boards made without an account.
    @Query("SELECT COUNT(*) FROM tier_lists WHERE publishedId IS NOT NULL AND deletedAt IS NULL AND ownerUid IS :owner")
    suspend fun countPublishedLists(owner: String?): Int

    @Query("SELECT COUNT(*) FROM tier_lists WHERE deletedAt IS NULL AND ownerUid IS :owner")
    suspend fun countBoards(owner: String?): Int

    @Query(
        """
        SELECT DISTINCT i.imageUrl FROM tier_items i
            JOIN tiers t ON i.tierId = t.id
            JOIN tier_lists l ON t.tierListId = l.id
        WHERE (i.imageUrl LIKE 'https://%' OR i.source != 'MANUAL' OR i.credit IS NOT NULL OR i.attribution IS NOT NULL)
            AND i.imageUrl IS NOT NULL
            AND i.deletedAt IS NULL
            AND l.deletedAt IS NULL
            AND l.ownerUid IS :owner
        LIMIT :limit
        """,
    )
    /**
     * Pictures a face may be made from: catalogue art and generated pictures,
     * where they live or, since 13.11.2026, as the copy kept with us, which
     * still carries its credit. Gallery photographs carry none and are excluded
     * on purpose -- a face is public, and a personal photograph should not
     * first become public there.
     */
    suspend fun cardImageUrls(owner: String?, limit: Int): List<String>

    // Both together, always: an id without the fingerprint that goes with it
    // would claim the published copy is behind the moment anybody looked.
    // The revision is the list's: another id, or none, and it no longer says anything.
    @Query(
        "UPDATE tier_lists SET publishedId = :publishedId, publishedFingerprint = :fingerprint, " +
            "publishedRevision = CASE WHEN publishedId IS :publishedId THEN publishedRevision ELSE NULL END WHERE id = :id",
    )
    suspend fun setPublished(id: Long, publishedId: String?, fingerprint: String?)

    @Query("UPDATE tier_lists SET publishedRevision = :revision WHERE id = :id AND publishedId IS NOT NULL")
    suspend fun setPublishedRevision(id: Long, revision: Long?)

    @Query("UPDATE tier_lists SET rankingOf = :listId WHERE id = :id")
    suspend fun setRankingOf(id: Long, listId: String?)

    @Query("UPDATE tier_lists SET rankingChoice = CASE WHEN :choice = 'offered' AND rankingChoice IN ('private', 'ranking') THEN rankingChoice ELSE :choice END WHERE id = :id AND ownerUid IS :owner AND deletedAt IS NULL")
    suspend fun setRankingChoice(id: Long, owner: String?, choice: String)

    @Query("UPDATE tier_lists SET originVersion = :sourceVersion WHERE id = :id AND ownerUid IS :owner AND deletedAt IS NULL")
    suspend fun updateRankingOrigin(id: Long, owner: String?, sourceVersion: Long)

    @Query("UPDATE tier_items SET sourceIndex = NULL WHERE tierId IN (SELECT id FROM tiers WHERE tierListId = :id)")
    suspend fun clearSourceIndices(id: Long)

    @Transaction
    suspend fun setRankingOrigin(id: Long, owner: String?, sourceVersion: Long) {
        val board = getTierListWithTiers(id, owner)?.tierList ?: return
        if (board.originVersion != null && board.originVersion != sourceVersion) clearSourceIndices(id)
        updateRankingOrigin(id, owner, sourceVersion)
    }

    @Transaction
    @Query("SELECT * FROM active_tier_lists WHERE uid = :uid AND ownerUid IS :owner")
    suspend fun getTierListWithTiersByUid(uid: String, owner: String?): TierListWithTiers?

    @Query("UPDATE tier_lists SET category = :category WHERE id = :id")
    suspend fun setCategory(id: Long, category: String?)

    @Query("UPDATE tier_lists SET anonymous = :anonymous WHERE id = :id")
    suspend fun setAnonymous(id: Long, anonymous: Boolean)

    // Not a column the edited trigger watches: playing a board is not editing it.
    @Query("UPDATE tier_lists SET play = :play WHERE id = :id")
    suspend fun setPlay(id: Long, play: String?)

    // A time, not a flag: several starred boards need an order among
    // themselves, and null already means "not starred".
    // With when it changed, so the account can tell this change from an older one elsewhere.
    @Query("UPDATE tier_lists SET favouritedAt = :at, favouriteChangedAt = :changedAt WHERE id = :id")
    suspend fun setFavouritedAt(id: Long, at: Long?, changedAt: Long)

    // Both columns in one statement: the edited-at trigger watches coverImageUrl,
    // so a new collage stamps the board even while the single cover stays null.
    // The focus belongs to the picture it was set on and stays only while it does.
    @Query(
        """
        UPDATE tier_lists SET coverImageUrl = :coverImageUrl, coverImageUrls = :coverImageUrls,
            coverFocusX = CASE WHEN coverImageUrl IS :coverImageUrl THEN coverFocusX END,
            coverFocusY = CASE WHEN coverImageUrl IS :coverImageUrl THEN coverFocusY END,
            coverFocusZoom = CASE WHEN coverImageUrl IS :coverImageUrl THEN coverFocusZoom END
        WHERE id = :id
        """,
    )
    suspend fun setCover(id: Long, coverImageUrl: String?, coverImageUrls: String?)

    // The cover is written as it is so the edited-at trigger, which watches it, stamps the board.
    @Query("UPDATE tier_lists SET coverImageUrl = coverImageUrl, coverFocusX = :x, coverFocusY = :y, coverFocusZoom = :zoom WHERE id = :id")
    suspend fun setCoverFocus(id: Long, x: Float?, y: Float?, zoom: Float?)

    @Query("UPDATE tier_lists SET topicId = :topicId, topicName = :topicName, newTopicName = :newTopicName WHERE id = :id")
    suspend fun setTopic(id: Long, topicId: String?, topicName: String?, newTopicName: String?)

    // The captions come from the caller: they are shown to the reader, so they
    // belong to a screen's resources and follow the language it is drawn in.
    @Transaction
    suspend fun createTierListWithDefaultTier(title: String, captions: List<String>, owner: String?, draft: Boolean = false): Long {
        val tierListId = insertTierList(TierListEntity(title = title, ownerUid = owner, draft = draft))

        val defaultTiers = listOf(
            TierEntity(
                tierListId = tierListId, position = 0, label = "S", caption = captions.getOrNull(0),
                colorLight = DefaultTierColors.S_LIGHT, colorDark = DefaultTierColors.S_DARK,
            ),
            TierEntity(
                tierListId = tierListId, position = 1, label = "A", caption = captions.getOrNull(1),
                colorLight = DefaultTierColors.A_LIGHT, colorDark = DefaultTierColors.A_DARK,
            ),
            TierEntity(
                tierListId = tierListId, position = 2, label = "B", caption = captions.getOrNull(2),
                colorLight = DefaultTierColors.B_LIGHT, colorDark = DefaultTierColors.B_DARK,
            ),
            TierEntity(
                tierListId = tierListId, position = 3, label = "C", caption = captions.getOrNull(3),
                colorLight = DefaultTierColors.C_LIGHT, colorDark = DefaultTierColors.C_DARK,
            ),
            TierEntity(
                tierListId = tierListId, position = 4, label = "D", caption = captions.getOrNull(4),
                colorLight = DefaultTierColors.D_LIGHT, colorDark = DefaultTierColors.D_DARK,
            ),
            TierEntity(
                tierListId = tierListId,
                position = 5,
                label = "Unranked",
                colorLight = DefaultTierColors.POOL_LIGHT,
                colorDark = DefaultTierColors.POOL_DARK,
                isPool = true,
            ),
        )

        defaultTiers.forEach { insertTier(it) }

        return tierListId
    }

    @Insert
    suspend fun insertTierList(tierList: TierListEntity): Long

    @Query("SELECT * FROM active_tier_lists WHERE id = :id")
    suspend fun getTierListById(id: Long): TierListEntity?

    @Query("SELECT * FROM active_tier_lists WHERE ownerUid IS :owner AND draft = 0 ORDER BY id ASC")
    suspend fun getAllTierLists(owner: String?): List<TierListEntity>

    @Transaction
    @Query("SELECT * FROM active_tier_lists WHERE ownerUid IS :owner AND draft = 0 ORDER BY id ASC")
    suspend fun getAllTierListsWithTiers(owner: String?): List<TierListWithTiers>

    @Transaction
    @Query("SELECT * FROM active_tier_lists WHERE ownerUid IS :owner AND draft = 0 AND takenFrom = :publishedId ORDER BY id ASC")
    suspend fun getCopiesWithTiers(publishedId: String, owner: String?): List<TierListWithTiers>

    @Query("SELECT id FROM active_tier_lists WHERE ownerUid IS :owner AND draft = 0 AND takenFrom = :source ORDER BY editedAt DESC, id DESC LIMIT 1")
    suspend fun activeCopyId(source: String, owner: String?): Long?

    /** Only one New list is ever open; a draft left by a closed app is nothing anyone made. */
    @Query("DELETE FROM tier_lists WHERE draft = 1")
    suspend fun dropDrafts()

    /** A draft with something done on it becomes a board like any other. Not watched by the edited-at trigger. */
    @Query("UPDATE tier_lists SET draft = 0 WHERE id = :id")
    suspend fun keepDraft(id: Long)

    @Query("DELETE FROM tier_lists WHERE id = :id AND draft = 1")
    suspend fun discardDraft(id: Long): Int

    @Transaction
    suspend fun createDraft(title: String, captions: List<String>, owner: String?): Long {
        dropDrafts()
        return createTierListWithDefaultTier(title, captions, owner, draft = true)
    }

    @Query(
        """
        SELECT t.id, t.tierListId, t.position, t.colorLight, t.colorDark, t.isPool,
            (SELECT COUNT(*) FROM tier_items i WHERE i.tierId = t.id AND i.deletedAt IS NULL) AS cards
        FROM tiers t JOIN tier_lists l ON t.tierListId = l.id
        WHERE l.deletedAt IS NULL AND l.ownerUid IS :owner
        ORDER BY t.tierListId, t.position
        """,
    )
    suspend fun getTierCounts(owner: String?): List<TierCountRow>

    @Query(
        """
        SELECT i.imageUrl FROM tier_items i JOIN tiers t ON i.tierId = t.id
        WHERE t.tierListId = :tierListId AND i.deletedAt IS NULL AND i.imageUrl IS NOT NULL
        ORDER BY t.position, i.position
        LIMIT :limit
        """,
    )
    suspend fun getPreviewImages(tierListId: Long, limit: Int): List<String>

    @Query(
        """
        SELECT t.tierListId AS tierListId, i.imageUrl AS imageUrl, i.focusX AS focusX, i.focusY AS focusY, i.focusZoom AS focusZoom
        FROM tier_items i JOIN tiers t ON i.tierId = t.id JOIN tier_lists l ON t.tierListId = l.id
        WHERE l.ownerUid IS :owner AND i.deletedAt IS NULL AND i.imageUrl IS NOT NULL
            AND i.focusX IS NOT NULL AND i.focusY IS NOT NULL AND i.focusZoom IS NOT NULL
        """,
    )
    suspend fun getFocusedPictures(owner: String?): List<FocusedPictureRow>

    /** A board under a collage draws the collage, so its cards' pictures are not looked for. */
    @Transaction
    suspend fun getSummaryRows(owner: String?, previewLimit: Int): SummaryRows {
        val boards = getAllTierLists(owner)
        val previews = boards
            .filter { it.coverImageUrls.isNullOrBlank() }
            .associate { board -> board.id to getPreviewImages(board.id, previewLimit) }
        val focuses = getFocusedPictures(owner)
            .groupBy { it.tierListId }
            .mapValues { (_, rows) -> rows.associate { it.imageUrl to CoverFocus(it.focusX, it.focusY, it.focusZoom).inRange() } }
        return SummaryRows(boards = boards, tiers = getTierCounts(owner), previews = previews, focuses = focuses)
    }

    @Transaction
    @Query("SELECT * FROM active_tier_lists WHERE id = :id AND ownerUid IS :owner")
    suspend fun getTierListWithTiers(id: Long, owner: String?): TierListWithTiers?

    @Transaction
    @Query("SELECT * FROM active_tier_lists WHERE publishedId IS NOT NULL AND ownerUid IS :owner ORDER BY id ASC")
    suspend fun getPublishedTierListsWithTiers(owner: String?): List<TierListWithTiers>

    @Transaction
    @Query("SELECT * FROM active_tier_lists WHERE publishedId = :publishedId AND ownerUid IS :owner ORDER BY id ASC LIMIT 1")
    suspend fun getTierListWithTiersPublishedAs(publishedId: String, owner: String?): TierListWithTiers?

    @Query("DELETE FROM tier_lists WHERE id = :id")
    suspend fun deleteTierListById(id: Long): Int

    @Query("UPDATE tier_lists SET deletedAt = :deletedAt WHERE id IN (:ids)")
    suspend fun markTierListsDeleted(ids: List<Long>, deletedAt: Long)

    @Query("UPDATE tier_lists SET deletedAt = NULL WHERE id IN (:ids)")
    suspend fun restoreTierLists(ids: List<Long>)

    @Query("UPDATE tier_lists SET displayMode = :displayMode WHERE id = :id")
    suspend fun updateTierListDisplayMode(id: Long, displayMode: String)

    @Query("UPDATE tier_lists SET title = :title WHERE id = :id")
    suspend fun updateTierListTitle(id: Long, title: String)

    @Query(
        """
        SELECT l.id AS id, l.title AS title, l.deletedAt AS deletedAt, l.publishedId AS publishedId, l.rankingOf AS rankingOf,
            l.coverImageUrl AS coverImageUrl, l.coverImageUrls AS coverImageUrls, l.uid AS uid,
            (SELECT COUNT(*) FROM tier_items i
                JOIN tiers t ON i.tierId = t.id
                WHERE t.tierListId = l.id AND i.deletedAt IS NULL) AS itemCount
        FROM tier_lists l
        WHERE l.deletedAt IS NOT NULL AND l.ownerUid IS :owner
        ORDER BY l.deletedAt DESC
        """,
    )
    suspend fun getDeletedTierLists(owner: String?): List<DeletedTierListRow>

    /**
     * [owner] is whose trash it is: who is signed in, or null for nobody. Only
     * that account keeps its record of the boards going, so only it hears of
     * the delete: any other would have its copy taken out on its next sign-in.
     * Another owner's trash is not theirs to empty.
     */
    @Transaction
    suspend fun emptyTrash(owner: String?, keepingListIds: Set<Long> = emptySet()) {
        if (keepingListIds.isEmpty()) {
            forgetTrashedBoardsInOtherAccounts(owner)
            deleteAllTrashedTierLists(owner)
        } else {
            getDeletedTierLists(owner)
                .filterNot { it.id in keepingListIds }
                .forEach { deleteTierListPermanently(it.id, owner) }
        }
        // Cards an older phone or the web once trashed: the trash no longer shows them, so this is their way out.
        deleteAllTrashedTierItems(owner)
    }

    /** As [emptyTrash], for one board. */
    @Transaction
    suspend fun deleteTierListPermanently(id: Long, account: String?) {
        forgetBoardInOtherAccounts(id, account)
        deleteTierListById(id)
    }

    @Query(
        """
        DELETE FROM board_sync
        WHERE listUid IN (SELECT uid FROM tier_lists WHERE deletedAt IS NOT NULL AND ownerUid IS :owner)
            AND (:owner IS NULL OR account != :owner)
        """,
    )
    suspend fun forgetTrashedBoardsInOtherAccounts(owner: String?)

    @Query(
        """
        DELETE FROM board_sync
        WHERE listUid IN (SELECT uid FROM tier_lists WHERE id = :id)
            AND (:account IS NULL OR account != :account)
        """,
    )
    suspend fun forgetBoardInOtherAccounts(id: Long, account: String?)

    @Query("DELETE FROM tier_lists WHERE deletedAt IS NOT NULL AND ownerUid IS :owner")
    suspend fun deleteAllTrashedTierLists(owner: String?)

    @Query(
        """
        DELETE FROM tier_items
        WHERE deletedAt IS NOT NULL
            AND tierId IN (SELECT t.id FROM tiers t JOIN tier_lists l ON t.tierListId = l.id WHERE l.ownerUid IS :owner)
        """,
    )
    suspend fun deleteAllTrashedTierItems(owner: String?)

    @Insert
    suspend fun insertTier(tier: TierEntity): Long

    @Query("UPDATE tiers SET label = :label, caption = :caption, colorLight = :colorLight, colorDark = :colorDark WHERE id = :id")
    suspend fun editTier(id: Long, label: String, caption: String?, colorLight: String, colorDark: String)

    @Query("UPDATE tiers SET label = :label, caption = :caption WHERE id = :id")
    suspend fun renameTier(id: Long, label: String, caption: String?)

    @Query("UPDATE tiers SET colorLight = :colorLight, colorDark = :colorDark WHERE id = :id")
    suspend fun updateTierColors(id: Long, colorLight: String, colorDark: String)

    @Query("UPDATE tiers SET position = :position WHERE id = :id")
    suspend fun updateTierPosition(id: Long, position: Int)

    @Transaction
    suspend fun reorderTiers(orderedTierIds: List<Long>) {
        val existingIds = orderedTierIds.filter { getTierById(it) != null }
        existingIds.forEachIndexed { index, tierId ->
            updateTierPosition(tierId, index)
        }
    }

    @Query("SELECT * FROM tiers WHERE id = :id")
    suspend fun getTierById(id: Long): TierEntity?

    @Query("SELECT * FROM tiers WHERE tierListId = :tierListId ORDER BY position ASC")
    suspend fun getAllTiersByTierListId(tierListId: Long): List<TierEntity>

    @Query("DELETE FROM tiers WHERE id = :id")
    suspend fun deleteTierById(id: Long): Int

    @Query("SELECT * FROM tier_items WHERE tierId = :tierId AND deletedAt IS NOT NULL")
    suspend fun getTrashedItemsByTierId(tierId: Long): List<TierItemEntity>

    @Query("UPDATE tier_items SET tierId = :toTierId, position = :position WHERE id = :id")
    suspend fun reassignTierItem(id: Long, toTierId: Long, position: Int)

    @Transaction
    suspend fun deleteTierToPool(tierId: Long): Boolean {
        val tier = getTierById(tierId) ?: return false
        if (tier.isPool) return false
        val pool = getAllTiersByTierListId(tier.tierListId).firstOrNull { it.isPool }
            ?: return false

        var nextPosition = (getAllTierItemsByTierId(pool.id).maxOfOrNull { it.position } ?: -1) + 1
        getAllTierItemsByTierId(tierId).forEach { item ->
            reassignTierItem(id = item.id, toTierId = pool.id, position = nextPosition++)
        }
        getTrashedItemsByTierId(tierId).forEach { item ->
            reassignTierItem(id = item.id, toTierId = pool.id, position = nextPosition++)
        }

        return deleteTierById(tierId) == 1
    }

    @Query("UPDATE tiers SET position = position + :by WHERE tierListId = :tierListId AND position >= :fromPosition")
    suspend fun shiftTiersFrom(tierListId: Long, fromPosition: Int, by: Int = 1)

    @Transaction
    suspend fun addTier(
        tierListId: Long,
        label: String,
        caption: String?,
        colorLight: String,
        colorDark: String,
    ): Long {
        val rankedCount = getAllTiersByTierListId(tierListId).count { !it.isPool }
        if (rankedCount >= TierList.MAX_RANKED_TIERS) return NO_ROW
        return insertRankedTier(tierListId, label, caption, colorLight, colorDark)
    }

    /** Last among the ranked tiers, above the pool, whatever the cap. */
    suspend fun insertRankedTier(
        tierListId: Long,
        label: String,
        caption: String?,
        colorLight: String,
        colorDark: String,
    ): Long {
        val rankedCount = getAllTiersByTierListId(tierListId).count { !it.isPool }
        shiftTiersFrom(tierListId, rankedCount)

        return insertTier(
            TierEntity(
                tierListId = tierListId,
                position = rankedCount,
                label = label,
                caption = caption,
                colorLight = colorLight,
                colorDark = colorDark,
            ),
        )
    }

    @Transaction
    suspend fun restoreTier(
        tierListId: Long,
        label: String,
        caption: String?,
        colorLight: String,
        colorDark: String,
        position: Int,
        itemIds: List<Long>,
    ): Long {
        if (getTierListById(tierListId) == null) return 0

        // Not held to the cap: an undo brings back what was there.
        val tierId = insertRankedTier(tierListId, label, caption, colorLight, colorDark)
        val rankedIds = getAllTiersByTierListId(tierListId)
            .filterNot { it.isPool }
            .map { it.id }
            .toMutableList()
        rankedIds.remove(tierId)
        rankedIds.add(position.coerceIn(0, rankedIds.size), tierId)
        reorderTiers(rankedIds)

        itemIds.forEachIndexed { index, itemId ->
            moveItem(itemId, tierId, index)
        }
        return tierId
    }

    @Insert
    suspend fun insertTierItem(tierItem: TierItemEntity): Long

    @Query("SELECT * FROM active_tier_items WHERE tierId = :tierId ORDER BY position ASC")
    suspend fun getAllTierItemsByTierId(tierId: Long): List<TierItemEntity>

    @Query("SELECT * FROM active_tier_items WHERE id = :id")
    suspend fun getTierItemById(id: Long): TierItemEntity?

    @Query("DELETE FROM tier_items WHERE id = :id")
    suspend fun deleteTierItemById(id: Long): Int

    /** For good, closing the gap it leaves in its tier. */
    @Transaction
    suspend fun removeTierItem(item: TierItemEntity) {
        deleteTierItemById(item.id)
        compactTierPositionsAfter(item.tierId, item.position)
    }

    /** Where it was, or at the end of the pool where its tier has gone; nowhere where its board has. */
    @Transaction
    suspend fun putBackTierItem(item: TierItemEntity, tierListId: Long) {
        if (getTierListById(tierListId) == null) return
        val tier = getTierById(item.tierId)?.takeIf { it.tierListId == tierListId }
        val placed = if (tier != null) {
            shiftTierPositionsFrom(tier.id, item.position)
            item
        } else {
            val pool = getAllTiersByTierListId(tierListId).firstOrNull { it.isPool } ?: return
            val end = (getAllTierItemsByTierId(pool.id).maxOfOrNull { it.position } ?: -1) + 1
            item.copy(tierId = pool.id, position = end)
        }
        insertTierItem(placed.copy(deletedAt = null))
    }

    /** Someone's own picture in place of the one a search found: what named the old one says nothing of this. */
    @Query(
        "UPDATE tier_items SET imageUrl = :imageUrl, credit = NULL, attribution = NULL, " +
            "focusX = NULL, focusY = NULL, focusZoom = NULL WHERE id = :id",
    )
    suspend fun updateTierItemImage(id: Long, imageUrl: String?)

    @Query("UPDATE tier_items SET title = :title WHERE id = :id")
    suspend fun updateTierItemTitle(id: Long, title: String)

    @Query("UPDATE tier_items SET focusX = :x, focusY = :y, focusZoom = :zoom WHERE id = :id AND imageUrl IS NOT NULL")
    suspend fun setItemFocus(id: Long, x: Float?, y: Float?, zoom: Float?)

    @Query(
        "UPDATE tier_items SET imageUrl = :imageUrl, credit = :credit, attribution = :attribution, " +
            "focusX = :x, focusY = :y, focusZoom = :zoom WHERE id = :id AND imageUrl = :lost",
    )
    suspend fun replaceLostPicture(
        id: Long,
        lost: String,
        imageUrl: String,
        credit: String?,
        attribution: PictureAttribution?,
        x: Float?,
        y: Float?,
        zoom: Float?,
    )

    @Query("SELECT imageUrl FROM tier_items WHERE id = :id")
    suspend fun getTierItemImageById(id: Long): String?

    @Query("SELECT imageUrl FROM tier_items WHERE imageUrl IS NOT NULL")
    suspend fun getAllImageRefs(): List<String>

    /** A cover kept as a file of its own, such as a photo from the gallery, is a picture in use too. */
    @Query("SELECT coverImageUrl FROM tier_lists WHERE coverImageUrl IS NOT NULL")
    suspend fun getAllCoverRefs(): List<String>

    @Query("UPDATE tier_items SET position = :position WHERE id = :id")
    suspend fun updateTierItemPosition(id: Long, position: Int)

    @Query(
        "UPDATE tier_items SET title = :title, imageUrl = :imageUrl, source = :source, credit = :credit, attribution = :attribution, " +
            "sourceIndex = :sourceIndex, focusX = :focusX, focusY = :focusY, focusZoom = :focusZoom WHERE id = :id",
    )
    suspend fun updateTierItemContent(
        id: Long,
        title: String,
        imageUrl: String?,
        source: String,
        credit: String?,
        attribution: PictureAttribution?,
        sourceIndex: Int?,
        focusX: Float?,
        focusY: Float?,
        focusZoom: Float?,
    )

    @Query("UPDATE tier_items SET tierId = :tierId, position = :position WHERE id = :id")
    suspend fun updateTierItemTierAndPosition(id: Long, tierId: Long, position: Int)

    @Query("UPDATE tier_items SET position = position - 1 WHERE tierId = :tierId AND position > :afterPosition")
    suspend fun compactTierPositionsAfter(tierId: Long, afterPosition: Int)

    @Query("UPDATE tier_items SET position = position + :count WHERE tierId = :tierId AND position >= :fromPosition")
    suspend fun shiftTierPositionsFrom(tierId: Long, fromPosition: Int, count: Int = 1)

    @Transaction
    suspend fun moveItem(itemId: Long, toTierId: Long, toPosition: Int) {
        val item = getTierItemById(itemId) ?: return
        val targetTier = getTierById(toTierId) ?: return
        if (getTierListById(targetTier.tierListId) == null) return

        val fromTierId = item.tierId

        if (fromTierId == toTierId) {
            val siblings = getAllTierItemsByTierId(fromTierId).filterNot { it.id == itemId }
            val clampedPosition = toPosition.coerceIn(0, siblings.size)
            val reordered = siblings.toMutableList().apply { add(clampedPosition, item) }
            reordered.forEachIndexed { index, tierItem ->
                if (tierItem.position != index) {
                    updateTierItemPosition(tierItem.id, index)
                }
            }
        } else {
            compactTierPositionsAfter(fromTierId, item.position)

            val targetSiblings = getAllTierItemsByTierId(toTierId)
            val clampedPosition = toPosition.coerceIn(0, targetSiblings.size)
            shiftTierPositionsFrom(toTierId, clampedPosition)

            updateTierItemTierAndPosition(itemId, toTierId, clampedPosition)
        }
    }

    /** Owner checked in the same transaction as the bulk move. Trashed cards are untouched. */
    @Transaction
    suspend fun arrangeBoard(id: Long, owner: String?, expected: Map<Long, List<Long>>, target: Map<Long, List<Long>>): Boolean {
        if (!com.artiuillab.tieryourlife.feature.tier.domain.lists.sameLayoutCards(expected, target)) return false
        if (getTierListWithTiers(id, owner) == null) return false
        val current = getAllTiersByTierListId(id).associate { tier -> tier.id to getAllTierItemsByTierId(tier.id) }
        if (current.mapValues { (_, items) -> items.map { it.id } } != expected) return false
        val byId = current.values.flatten().associateBy { it.id }
        target.forEach { (tier, cards) ->
            cards.forEachIndexed { position, id ->
                val item = byId.getValue(id)
                if (item.tierId != tier || item.position != position) updateTierItemTierAndPosition(id, tier, position)
            }
        }
        return true
    }

    /** [rows] are the board's ranked tiers top to bottom, new ones with no id yet; the ids of the new, or none when nothing was changed. */
    @Transaction
    suspend fun addTiers(id: Long, owner: String?, rows: List<TierEntity>): List<Long> {
        if (rows.size > TierList.MAX_RANKED_TIERS || getTierListWithTiers(id, owner) == null) return emptyList()
        val ranked = getAllTiersByTierListId(id).filterNot { it.isPool }
        if (ranked.map { it.id } != rows.map { it.id }.filter { it > 0 }) return emptyList()
        shiftTiersFrom(id, ranked.size, by = rows.size - ranked.size)
        return rows.mapIndexedNotNull { position, row ->
            if (row.id > 0) updateTierPosition(row.id, position)
            if (row.id > 0) null else insertTier(row.copy(position = position))
        }
    }

    /** A card in the trash counts too: it goes back to its tier when it is restored. */
    @Transaction
    suspend fun removeEmptyTiers(id: Long, owner: String?, tierIds: List<Long>): Boolean {
        if (getTierListWithTiers(id, owner) == null) return false
        val gone = getAllTiersByTierListId(id).filter { !it.isPool && it.id in tierIds }
        if (gone.isEmpty() || gone.any { getAllTierItemsByTierId(it.id).isNotEmpty() || getTrashedItemsByTierId(it.id).isNotEmpty() }) return false
        gone.forEach { deleteTierById(it.id) }
        return true
    }

    /** Owner checked in the same transaction as the bulk move. Trashed cards are untouched. */
    @Transaction
    suspend fun returnAllToPool(id: Long, owner: String?) {
        if (getTierListWithTiers(id, owner) == null) return
        val tiers = getAllTiersByTierListId(id)
        val pool = tiers.firstOrNull { it.isPool } ?: return
        val cards = (tiers.filter { it.isPool } + tiers.filterNot { it.isPool }).flatMap { getAllTierItemsByTierId(it.id) }
        cards.forEachIndexed { index, item ->
            if (item.tierId != pool.id || item.position != index) updateTierItemTierAndPosition(item.id, pool.id, index)
        }
    }

    companion object {
        /** What [addTier] answers on a board with no room for another tier. */
        const val NO_ROW = -1L
    }
}
