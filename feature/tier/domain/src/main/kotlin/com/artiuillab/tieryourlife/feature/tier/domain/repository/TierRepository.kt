package com.artiuillab.tieryourlife.feature.tier.domain.repository

import com.artiuillab.tieryourlife.feature.tier.domain.model.BoardFull
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft
import com.artiuillab.tieryourlife.feature.tier.domain.model.RankingChoice
import com.artiuillab.tieryourlife.feature.tier.domain.model.RemovedTierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItemSource
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListDisplayMode
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListSummary
import com.artiuillab.tieryourlife.feature.tier.domain.model.TrashEntry
import com.artiuillab.tieryourlife.feature.tier.domain.model.summary

interface TierRepository {

    suspend fun getTierListById(id: Long): TierList?

    suspend fun getTierListByUid(uid: String): TierList? = getAllTierLists().firstOrNull { it.uid == uid }

    suspend fun getAllTierLists(): List<TierList>

    /**
     * Looks up again how the list a copy was taken from says its words in the reader's language. Whether the copy
     * reads differently now: what is saved never changes by it.
     */
    suspend fun refreshWords(id: Long): Boolean = false

    /** Copies whose words in the reader's language were never found, for [refreshWords]; one that failed lately is left out. */
    suspend fun copiesWithoutWords(): List<Long> = emptyList()

    /**
     * This account's boards taken from the published list [publishedId]:
     * what [getAllTierLists] holds of it, read without every other board.
     */
    suspend fun getCopiesOf(publishedId: String): List<TierList> = getAllTierLists().filter { it.takenFrom == publishedId }

    /**
     * Every board as a list of boards shows it, without its cards: what a
     * screen of boards reads, where [getAllTierLists] would read every card.
     */
    suspend fun getTierListSummaries(): List<TierListSummary> = getAllTierLists().map { it.summary() }

    /** [captions] label the five default tiers, best first. */
    suspend fun createTierList(title: String, captions: List<String>): Long

    /**
     * A board from New list, as [createTierList] but a draft: no list of
     * boards shows it and it is not sent to the account until [keepDraft],
     * so one left untouched leaves nothing behind.
     */
    suspend fun createDraft(title: String, captions: List<String>): Long = createTierList(title, captions)

    suspend fun keepDraft(id: Long) {}

    /** Removes the board if it is still a draft; a kept one stays. */
    suspend fun discardDraft(id: Long) {}

    /**
     * Builds a board from somebody else's published list, keeping the ranking
     * it was handed: each of [tiers] arrives with the cards ranked into it,
     * and [items] are the ones left in the pool.
     */
    suspend fun createFromTemplate(
        title: String,
        authorName: String,
        tiers: List<Tier>,
        items: List<TierItem>,
        /** The published list the cards came from, when they did. */
        takenFrom: String? = null,
    ): Long

    /** Production stores the complete copy and metadata in one Room transaction. */
    suspend fun createRankingCopy(board: TierList, sourceId: String, sourceVersion: Long, choice: RankingChoice? = null): Long {
        val id = createFromTemplate(board.title, board.authorName.orEmpty(), board.tiers.filterNot { it.isPool }, board.tiers.filter { it.isPool }.flatMap { it.items }, sourceId)
        setRankingOrigin(id, sourceVersion)
        if (choice != null) setRankingChoice(id, choice)
        return id
    }

    /** Gallery permissions belong to this visit. Materialize photos for the duration of an explicit save or upload. */
    suspend fun <T> withReaderPictures(board: TierList, keepWebCopies: Boolean, action: suspend (TierList) -> T): T = action(board)

    /** Commit an explicit Community save against the copy seen on opening the page. */
    suspend fun saveReaderVersion(previous: TierList?, board: TierList, source: String, version: Long, choice: RankingChoice?): Long {
        check(previous == null) { "Updating an existing reader copy is unsupported" }
        return createRankingCopy(board, source, version, choice)
    }

    suspend fun setRankingChoice(id: Long, choice: RankingChoice) = Unit

    /** The published list's revision, kept for its next Update; only on a board that is out as a list. */
    suspend fun setPublishedRevision(id: Long, revision: Long?) = Unit

    suspend fun setRankingOrigin(id: Long, sourceVersion: Long) = Unit

    suspend fun setPublished(id: Long, publishedId: String?, fingerprint: String?)

    /** The published list this board is out as a ranking of, or null once it is not. */
    suspend fun setRankingOf(id: Long, listId: String?)

    /**
     * Two questions, because a board published before this was recorded can
     * be sent again but nobody knows whether it needs to be; "we do not know"
     * must not mean "do not offer".
     */
    suspend fun publishedStanding(): PublishedStanding

    /** [publishedStanding]'s knownBehind for one board already read, without reading the others. */
    suspend fun isKnownBehind(board: TierList): Boolean =
        board.publishedId?.let { it in publishedStanding().knownBehind } ?: false

    /** The board this published copy came from, if this phone still has it. */
    suspend fun boardPublishedAs(publishedId: String): TierList?

    suspend fun setCategory(id: Long, category: String?)

    /** Whether the list goes out with no name or face. */
    suspend fun setAnonymous(id: Long, anonymous: Boolean)

    /** Starred at [at], or unstarred when it is null. */
    suspend fun setFavouritedAt(id: Long, at: Long?)

    /** No pictures leave the cover to the cards, one is the cover itself, two to six make a collage. */
    suspend fun setCover(id: Long, pictures: List<String>)

    /** Which part of the single cover shows; null for the centre. A new cover starts from the centre again. */
    suspend fun setCoverFocus(id: Long, focus: CoverFocus?)

    /** A known topic by id and name, a new one by name alone, or none; a known one leaves no draft behind. */
    suspend fun setTopic(id: Long, topicId: String?, topicName: String?, newTopicName: String?)

    /** No topic, said out loud: the next publish takes the list's topic off. Any [setTopic] after it forgets that. */
    suspend fun takeTopicOff(id: Long) = setTopic(id, null, null, null)

    /** The board's saved game as the shared JSON, or none once it is over; it travels with the board on the next sync. */
    suspend fun setPlay(id: Long, play: String?)

    suspend fun setTierListDisplayMode(id: Long, displayMode: TierListDisplayMode)

    suspend fun renameTierList(id: Long, title: String)

    /** Prepends one new card. Throws [BoardFull] when the board already holds [TierList.MAX_CARDS] cards. */
    suspend fun addItemToPool(
        tierListId: Long,
        title: String,
        imageUrl: String?,
        source: TierItemSource = TierItemSource.MANUAL,
    ): Long

    /** Prepends the fitting prefix as one block in selection order. [BoardFull] reports a partial insertion. */
    suspend fun addItemsToPool(tierListId: Long, items: List<PoolItemDraft>): List<Long>

    suspend fun attachImageToItem(itemId: Long, sourceUri: String)

    /** Which part of a card's picture shows; null for the picture's default. Changes nothing on a card without one. */
    suspend fun setItemFocus(itemId: Long, focus: CoverFocus?) = Unit

    suspend fun renameItem(itemId: Long, title: String) = Unit

    /**
     * A copied card's picture as its original shows it now: [picture]'s address, credit, attribution
     * and focus. Only while the card still shows [lost], so a picture chosen meanwhile stays.
     */
    suspend fun replaceLostPicture(itemId: Long, lost: String, picture: TierItem) = Unit

    /**
     * A picture from the gallery copied into the app's own, where it outlives
     * the picker's permission and publishes as this person's photo. Answers
     * where it is kept.
     */
    suspend fun keepPicture(sourceUri: String): String = sourceUri

    suspend fun moveItem(itemId: Long, toTierId: Long, toPosition: Int)

    /** Atomically compare and replace only the layout. False means nothing was changed. */
    suspend fun arrangeBoard(id: Long, expected: Map<Long, List<Long>>, target: Map<Long, List<Long>>): Boolean = false

    /**
     * The board's ranked tiers as [rows] stand, top to bottom, in one step: those
     * whose id is not positive are added empty. The ids of the added, or none
     * when the board's own tiers are no longer those in [rows] and nothing was changed.
     */
    suspend fun addTiers(id: Long, rows: List<Tier>): List<Long> = emptyList()

    /** Takes the tiers of [tierIds] off the board in one step, or none of them when one holds a card. */
    suspend fun removeEmptyTiers(id: Long, tierIds: List<Long>): Boolean = false

    /** One editor action, retaining the pool's order and then the ranked tiers' reading order. */
    suspend fun returnAllToPool(id: Long) {
        val board = getTierListById(id) ?: return
        val pool = board.tiers.firstOrNull { it.isPool } ?: return
        var position = pool.items.size
        board.tiers.filterNot { it.isPool }.flatMap { it.items }.forEach { moveItem(it.id, pool.id, position++) }
    }

    suspend fun addTier(
        tierListId: Long,
        label: String,
        caption: String?,
        colorLight: String,
        colorDark: String,
    ): Long

    suspend fun editTier(id: Long, label: String, caption: String?, colorLight: String, colorDark: String) {
        renameTier(id, label, caption)
        updateTierColors(id, colorLight, colorDark)
    }

    suspend fun renameTier(id: Long, label: String, caption: String?)

    suspend fun updateTierColors(id: Long, colorLight: String, colorDark: String)

    suspend fun deleteTierToPool(id: Long): Boolean

    suspend fun restoreTier(
        tierListId: Long,
        label: String,
        caption: String?,
        colorLight: String,
        colorDark: String,
        position: Int,
        itemIds: List<Long>,
    )

    suspend fun reorderTiers(orderedTierIds: List<Long>)

    suspend fun deleteTierLists(ids: List<Long>)

    suspend fun restoreTierLists(ids: List<Long>)

    /**
     * For good: only lists go to the trash. Its picture stays until
     * [forgetRemovedTierItem], for Undo. Null where there was no such card.
     */
    suspend fun deleteTierItem(id: Long): RemovedTierItem?

    /** Undo: back in its tier at its place, or at the end of the pool where that tier has gone. */
    suspend fun restoreTierItem(removed: RemovedTierItem)

    /** Undo can no longer be asked for: its picture on this phone goes too, unless another card shows it. */
    suspend fun forgetRemovedTierItem(removed: RemovedTierItem)

    suspend fun deleteTierListPermanently(id: Long)

    suspend fun deleteTierItemPermanently(id: Long)

    /** [keepingListIds] stay in the trash; everything else in it goes. */
    suspend fun emptyTrash(keepingListIds: Set<Long> = emptySet())

    suspend fun getTrashEntries(): List<TrashEntry>
}

/**
 * [canUpdate] is every published copy this phone still has the board for.
 * [knownBehind] is the subset we can prove has been left behind.
 */
data class PublishedStanding(
    val canUpdate: Set<String> = emptySet(),
    val knownBehind: Set<String> = emptySet(),
)
