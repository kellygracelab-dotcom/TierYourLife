package com.artiuillab.tieryourlife.feature.tier.data.repository

import com.artiuillab.tieryourlife.feature.tier.data.local.dao.NO_ROOM
import com.artiuillab.tieryourlife.feature.tier.data.local.dao.NewPoolItem
import com.artiuillab.tieryourlife.feature.tier.data.local.dao.NewTemplateTier
import com.artiuillab.tieryourlife.feature.tier.data.local.dao.TierDao
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierListEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.image.TierImageStore
import com.artiuillab.tieryourlife.feature.tier.data.mapper.TOPIC_TAKEN_OFF
import com.artiuillab.tieryourlife.feature.tier.data.mapper.toCoverImageUrls
import com.artiuillab.tieryourlife.feature.tier.data.mapper.toDomain
import com.artiuillab.tieryourlife.feature.tier.data.mapper.toEntity
import com.artiuillab.tieryourlife.feature.tier.data.mapper.toRemoved
import com.artiuillab.tieryourlife.feature.tier.data.mapper.toStoredCoverImageUrls
import com.artiuillab.tieryourlife.feature.tier.data.mapper.toSummaries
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
import com.artiuillab.tieryourlife.feature.tier.domain.repository.PublishedStanding
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.sync.PublishFingerprint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Every read is of one owner's boards and every new board is theirs: [owner]
 * is the signed-in account, or null for the boards made without one.
 */
class RoomTierRepository internal constructor(
    private val dao: TierDao,
    private val imageStore: TierImageStore,
    private val owner: suspend () -> String? = { null },
    private val nowMillis: () -> Long,
) : TierRepository {

    @Inject constructor(dao: TierDao, imageStore: TierImageStore, ownership: BoardOwnership) :
        this(dao, imageStore, ownership::current, System::currentTimeMillis)

    // Mapped off the main thread: a library is every card of every board, and the callers are view models.
    override suspend fun getTierListById(id: Long): TierList? {
        val row = dao.getTierListWithTiers(id, owner()) ?: return null
        return withContext(Dispatchers.Default) { row.toDomain() }
    }

    override suspend fun getTierListByUid(uid: String): TierList? =
        dao.getTierListWithTiersByUid(uid, owner())?.let { withContext(Dispatchers.Default) { it.toDomain() } }

    override suspend fun setRankingChoice(id: Long, choice: RankingChoice) {
        dao.setRankingChoice(id, owner(), choice.wireName)
    }

    override suspend fun setRankingOrigin(id: Long, sourceVersion: Long) {
        require(sourceVersion >= 0)
        dao.setRankingOrigin(id, owner(), sourceVersion)
    }

    override suspend fun createRankingCopy(board: TierList, sourceId: String, sourceVersion: Long, choice: RankingChoice?): Long {
        return insertRankingCopy(board, sourceId, sourceVersion, choice, requireNew = false, account = owner())
    }

    override suspend fun saveReaderVersion(previous: TierList?, board: TierList, source: String, version: Long, choice: RankingChoice?): Long {
        val account = owner()
        return withReaderPictures(board, keepWebCopies = true) { prepared ->
            check(account == owner())
            if (previous == null) {
                insertRankingCopy(prepared, source, version, choice, requireNew = true, account = account)
            } else {
                check(previous.takenFrom == source)
                dao.reviseReaderCopy(previous, prepared, account, version)
                previous.id
            }
        }
    }

    override suspend fun <T> withReaderPictures(board: TierList, keepWebCopies: Boolean, action: suspend (TierList) -> T): T {
        val copies = mutableSetOf<String>()
        try {
            val prepared = withContext(Dispatchers.IO) {
                board.copy(
                    tiers = board.tiers.map { row ->
                        row.copy(
                            items = row.items.map { item ->
                            val uri = item.imageUrl
                            val local = when {
                                uri == null -> null
                                uri.startsWith("content://") || uri.startsWith("file://") -> imageStore.copyToInternalStorage(uri)
                                keepWebCopies && item.keepWebCopyOnSave -> imageStore.downloadToInternalStorage(uri)
                                else -> null
                            }
                            if (local != null) copies += local
                            item.copy(imageUrl = local ?: uri, keepWebCopyOnSave = false)
                        },
                        )
                    },
                )
            }
            return action(prepared)
        } finally {
            if (copies.isNotEmpty()) withContext(NonCancellable + Dispatchers.IO) {
                val used = picturesInUse().toSet()
                copies.filterNot(used::contains).forEach(imageStore::deleteCopy)
            }
        }
    }

    private suspend fun insertRankingCopy(
        board: TierList, sourceId: String, sourceVersion: Long, choice: RankingChoice?, requireNew: Boolean, account: String?,
    ): Long {
        require(sourceId.isNotBlank() && sourceVersion >= 0)
        return dao.createTierListFromTemplate(
            title = board.title,
            authorName = board.authorName.orEmpty(),
            takenFrom = sourceId,
            owner = account,
            reuseRankingCopy = true,
            requireNew = requireNew,
            metadata = TierListEntity(
                title = board.title, category = board.category, displayMode = board.displayMode.name,
                anonymous = board.anonymous, coverImageUrl = board.coverImageUrl,
                coverImageUrls = board.coverImageUrls.toStoredCoverImageUrls(),
                coverFocusX = board.coverFocus?.x, coverFocusY = board.coverFocus?.y, coverFocusZoom = board.coverFocus?.zoom,
                topicId = board.topicId, topicName = board.topicName,
                originVersion = sourceVersion, rankingChoice = choice?.wireName,
            ),
            tiers = board.tiers.filterNot { it.isPool }.map { tier ->
                NewTemplateTier(
                    tier.label, tier.caption, tier.colorLight, tier.colorDark,
                    tier.items.map { it.asNew() },
                )
            },
            items = board.tiers.filter { it.isPool }.flatMap { it.items }.map { it.asNew() },
        )
    }

    override suspend fun getAllTierLists(): List<TierList> {
        val rows = dao.getAllTierListsWithTiers(owner())
        return withContext(Dispatchers.Default) { rows.map { it.toDomain() } }
    }

    override suspend fun getCopiesOf(publishedId: String): List<TierList> {
        val rows = dao.getCopiesWithTiers(publishedId, owner())
        return withContext(Dispatchers.Default) { rows.map { it.toDomain() } }
    }

    override suspend fun getTierListSummaries(): List<TierListSummary> {
        val rows = dao.getSummaryRows(owner(), TierListSummary.PREVIEW_IMAGES)
        return withContext(Dispatchers.Default) { rows.toSummaries() }
    }

    override suspend fun createTierList(title: String, captions: List<String>): Long {
        return dao.createTierListWithDefaultTier(title = title, captions = captions, owner = owner())
    }

    override suspend fun createDraft(title: String, captions: List<String>): Long = dao.createDraft(title, captions, owner())

    override suspend fun keepDraft(id: Long) = dao.keepDraft(id)

    override suspend fun discardDraft(id: Long) {
        if (dao.discardDraft(id) > 0) imageStore.deleteOrphans(picturesInUse())
    }

    override suspend fun createFromTemplate(
        title: String,
        authorName: String,
        tiers: List<Tier>,
        items: List<TierItem>,
        takenFrom: String?,
    ): Long = dao.createTierListFromTemplate(
        title = title,
        authorName = authorName,
        takenFrom = takenFrom,
        owner = owner(),
        tiers = tiers.map { tier ->
            NewTemplateTier(
                label = tier.label,
                caption = tier.caption,
                colorLight = tier.colorLight,
                colorDark = tier.colorDark,
                items = tier.items.map { NewPoolItem(it.title, it.imageUrl, it.credit, it.sourceIndex, it.attribution, it.focus, note = it.note) },
            )
        },
        items = items.map { NewPoolItem(it.title, it.imageUrl, it.credit, it.sourceIndex, it.attribution, it.focus, note = it.note) },
    )

    override suspend fun setPublished(id: Long, publishedId: String?, fingerprint: String?) {
        dao.setPublished(id, publishedId, fingerprint)
    }

    override suspend fun setPublishedRevision(id: Long, revision: Long?) {
        dao.setPublishedRevision(id, revision)
    }

    override suspend fun setRankingOf(id: Long, listId: String?) {
        dao.setRankingOf(id, listId)
    }

    override suspend fun publishedStanding(): PublishedStanding {
        val rows = dao.getPublishedTierListsWithTiers(owner())
        return withContext(Dispatchers.Default) { standingOf(rows.map { it.toDomain() }) }
    }

    private fun standingOf(published: List<TierList>): PublishedStanding {
        return PublishedStanding(
            canUpdate = published.mapNotNull { it.publishedId }.toSet(),
            knownBehind = published.filter(::isBehind).mapNotNull { board -> board.publishedId }.toSet(),
        )
    }

    private fun isBehind(board: TierList): Boolean =
        board.publishedFingerprint?.let { !PublishFingerprint.holds(it, board, imageStore::pictureIdOf) } ?: false

    override suspend fun isKnownBehind(board: TierList): Boolean =
        board.publishedId != null && withContext(Dispatchers.Default) { isBehind(board) }

    override suspend fun boardPublishedAs(publishedId: String): TierList? {
        val row = dao.getTierListWithTiersPublishedAs(publishedId, owner()) ?: return null
        return withContext(Dispatchers.Default) { row.toDomain() }
    }

    override suspend fun setFavouritedAt(id: Long, at: Long?) {
        dao.setFavouritedAt(id, at, changedAt = at ?: System.currentTimeMillis())
    }

    override suspend fun setCategory(id: Long, category: String?) {
        dao.setCategory(id, category)
    }

    override suspend fun setAnonymous(id: Long, anonymous: Boolean) {
        dao.setAnonymous(id, anonymous)
    }

    override suspend fun setPlay(id: Long, play: String?) {
        dao.setPlay(id, play)
    }

    override suspend fun setCover(id: Long, pictures: List<String>) {
        dao.setCover(id, coverImageUrl = pictures.singleOrNull(), coverImageUrls = pictures.toStoredCoverImageUrls())
    }

    override suspend fun setCoverFocus(id: Long, focus: CoverFocus?) {
        val kept = focus?.inRange()
        dao.setCoverFocus(id, kept?.x, kept?.y, kept?.zoom)
    }

    override suspend fun setTopic(id: Long, topicId: String?, topicName: String?, newTopicName: String?) {
        dao.setTopic(
            id,
            topicId = topicId?.takeUnless { it == TOPIC_TAKEN_OFF },
            topicName = topicName,
            newTopicName = newTopicName?.trim()?.takeIf { it.isNotEmpty() },
        )
    }

    override suspend fun takeTopicOff(id: Long) {
        dao.setTopic(id, topicId = TOPIC_TAKEN_OFF, topicName = null, newTopicName = null)
    }

    override suspend fun setTierListDisplayMode(id: Long, displayMode: TierListDisplayMode) {
        dao.updateTierListDisplayMode(id, displayMode.name)
    }

    override suspend fun renameTierList(id: Long, title: String) {
        dao.updateTierListTitle(id, title)
    }

    override suspend fun addItemToPool(
        tierListId: Long,
        title: String,
        imageUrl: String?,
        source: TierItemSource,
    ): Long {
        val id = dao.addItemToPool(tierListId, title, imageUrl, source.name)
        if (id == NO_ROOM) throw BoardFull(added = 0)
        return id
    }

    override suspend fun addItemsToPool(tierListId: Long, items: List<PoolItemDraft>): List<Long> {
        val fitting = items.take(dao.roomOn(tierListId).coerceAtLeast(0))
        val copies = mutableSetOf<String>()
        try {
            val kept = withContext(Dispatchers.IO) {
                fitting.map { draft ->
                    val uri = draft.galleryUri
                    val url = draft.imageUrl
                    val copy = when {
                        uri != null -> imageStore.copyToInternalStorage(uri)
                        draft.keepCopy && url != null -> imageStore.downloadToInternalStorage(url)
                        else -> null
                    }
                    if (copy != null) copies += copy
                    NewPoolItem(
                        title = draft.title,
                        imageUrl = copy ?: url,
                        credit = draft.credit,
                        attribution = draft.attribution,
                        catalogueId = draft.attribution?.id,
                    )
                }
            }
            val added = dao.addItemsToPool(tierListId, kept)
            for (index in added.indices) kept[index].imageUrl?.let(copies::remove)
            if (added.size < items.size) throw BoardFull(added.size, added.firstOrNull())
            return added
        } finally {
            // A competing add may have taken the last place while photos were being copied.
            // If cancellation raced the commit, Room is the authority on which files to keep.
            if (copies.isNotEmpty()) withContext(NonCancellable + Dispatchers.IO) {
                val referenced = picturesInUse().toSet()
                copies.filterNot(referenced::contains).forEach(imageStore::deleteCopy)
            }
        }
    }

    override suspend fun keepPicture(sourceUri: String): String = withContext(Dispatchers.IO) {
        imageStore.copyToInternalStorage(sourceUri)
    }

    override suspend fun attachImageToItem(itemId: Long, sourceUri: String) {
        val copyPath = imageStore.copyToInternalStorage(sourceUri)
        val previousImage = dao.getTierItemImageById(itemId)
        dao.updateTierItemImage(itemId, copyPath)
        if (previousImage != null) letGoOfPicture(previousImage)
    }

    override suspend fun renameItem(itemId: Long, title: String) {
        dao.updateTierItemTitle(itemId, title)
    }

    override suspend fun setItemFocus(itemId: Long, focus: CoverFocus?) {
        val kept = focus?.inRange()
        dao.setItemFocus(itemId, kept?.x, kept?.y, kept?.zoom)
    }

    override suspend fun replaceLostPicture(itemId: Long, lost: String, picture: TierItem) {
        val address = picture.imageUrl ?: return
        val focus = picture.focus?.inRange()
        dao.replaceLostPicture(itemId, lost, address, picture.credit, picture.attribution, focus?.x, focus?.y, focus?.zoom)
    }

    override suspend fun moveItem(itemId: Long, toTierId: Long, toPosition: Int) {
        dao.moveItem(itemId, toTierId, toPosition)
    }

    override suspend fun returnAllToPool(id: Long) {
        dao.returnAllToPool(id, owner())
    }

    override suspend fun arrangeBoard(id: Long, expected: Map<Long, List<Long>>, target: Map<Long, List<Long>>): Boolean =
        dao.arrangeBoard(id, owner(), expected, target)

    override suspend fun addTiers(id: Long, rows: List<Tier>): List<Long> =
        dao.addTiers(
            id,
            owner(),
            rows.map { row ->
                TierEntity(
                    id = row.id.coerceAtLeast(0),
                    tierListId = id,
                    position = 0,
                    label = row.label,
                    colorLight = row.colorLight,
                    colorDark = row.colorDark,
                    caption = row.caption,
                )
            },
        )

    override suspend fun removeEmptyTiers(id: Long, tierIds: List<Long>): Boolean = dao.removeEmptyTiers(id, owner(), tierIds)

    override suspend fun addTier(
        tierListId: Long,
        label: String,
        caption: String?,
        colorLight: String,
        colorDark: String,
    ): Long {
        return dao.addTier(tierListId, label, caption, colorLight, colorDark)
    }

    override suspend fun editTier(id: Long, label: String, caption: String?, colorLight: String, colorDark: String) =
        dao.editTier(id, label, caption, colorLight, colorDark)

    override suspend fun renameTier(id: Long, label: String, caption: String?) {
        dao.renameTier(id, label, caption)
    }

    override suspend fun updateTierColors(id: Long, colorLight: String, colorDark: String) {
        dao.updateTierColors(id, colorLight, colorDark)
    }

    override suspend fun deleteTierToPool(id: Long): Boolean = dao.deleteTierToPool(id)

    override suspend fun restoreTier(
        tierListId: Long,
        label: String,
        caption: String?,
        colorLight: String,
        colorDark: String,
        position: Int,
        itemIds: List<Long>,
    ) {
        dao.restoreTier(tierListId, label, caption, colorLight, colorDark, position, itemIds)
    }

    override suspend fun reorderTiers(orderedTierIds: List<Long>) {
        dao.reorderTiers(orderedTierIds)
    }

    override suspend fun deleteTierLists(ids: List<Long>) {
        dao.markTierListsDeleted(ids, nowMillis())
    }

    override suspend fun restoreTierLists(ids: List<Long>) {
        dao.restoreTierLists(ids)
    }

    override suspend fun deleteTierItem(id: Long): RemovedTierItem? {
        val item = dao.getTierItemById(id) ?: return null
        val tier = dao.getTierById(item.tierId) ?: return null
        dao.removeTierItem(item)
        val coverBefore = takePictureOffCover(tier.tierListId, item.imageUrl)
        return item.toRemoved(tier.tierListId).copy(coverBefore = coverBefore)
    }

    override suspend fun restoreTierItem(removed: RemovedTierItem) {
        dao.putBackTierItem(removed.toEntity(), removed.tierListId)
        val coverBefore = removed.coverBefore ?: return
        val board = dao.getTierListById(removed.tierListId) ?: return
        if (board.coverPictures() == coverBefore - removed.imageUrl) setCover(removed.tierListId, coverBefore)
    }

    override suspend fun forgetRemovedTierItem(removed: RemovedTierItem) {
        removed.imageUrl?.let { letGoOfPicture(it) }
    }

    override suspend fun deleteTierListPermanently(id: Long) {
        dao.deleteTierListPermanently(id, owner())
        imageStore.deleteOrphans(picturesInUse())
    }

    override suspend fun deleteTierItemPermanently(id: Long) {
        val tierListId = dao.getTierItemById(id)?.let { dao.getTierById(it.tierId) }?.tierListId
        val imagePath = dao.getTierItemImageById(id)
        dao.deleteTierItemById(id)
        if (tierListId != null) takePictureOffCover(tierListId, imagePath)
        if (imagePath != null) {
            letGoOfPicture(imagePath)
        }
    }

    override suspend fun emptyTrash(keepingListIds: Set<Long>) {
        dao.emptyTrash(owner(), keepingListIds)
        imageStore.deleteOrphans(picturesInUse())
    }

    // A card with a deletedAt from an older phone or the web stays hidden and unlisted until the trash is emptied.
    override suspend fun getTrashEntries(): List<TrashEntry> =
        dao.getDeletedTierLists(owner()).map { row ->
            val left = row.coverImageUrl == null && row.coverImageUrls.isNullOrBlank()
            row.toDomain(cardPictures = if (left) dao.getPreviewImages(row.id, TRASH_PICTURES) else emptyList())
        }

    /**
     * A card's picture leaves the cover with the last card on the board showing it, so it is not
     * published after the card is gone. The cover as it was comes back, for Undo; null where it stayed.
     */
    private suspend fun takePictureOffCover(tierListId: Long, picture: String?): List<String>? {
        picture ?: return null
        val board = dao.getTierListById(tierListId) ?: return null
        val cover = board.coverPictures()
        if (picture !in cover) return null
        val stillShown = dao.getAllTiersByTierListId(tierListId).any { tier ->
            dao.getAllTierItemsByTierId(tier.id).any { it.imageUrl == picture }
        }
        if (stillShown) return null
        setCover(tierListId, cover - picture)
        return cover
    }

    private fun TierListEntity.coverPictures(): List<String> =
        coverImageUrls.toCoverImageUrls().ifEmpty { listOfNotNull(coverImageUrl) }

    /** A board copied from another shares its pictures: the file goes only with the last card showing it. */
    private suspend fun letGoOfPicture(path: String) {
        if (path !in picturesInUse()) imageStore.deleteCopy(path)
    }

    private suspend fun picturesInUse(): List<String> = dao.getAllImageRefs() + dao.getAllCoverRefs()
}

/** As many card pictures as a small cover shows. */
private const val TRASH_PICTURES = 4

/** Its lasting name goes along only when it is the reader's own card. */
private fun TierItem.asNew() =
    NewPoolItem(title, imageUrl, credit, sourceIndex, attribution, focus, uid.takeIf { sourceIndex == null }.orEmpty(), note)
