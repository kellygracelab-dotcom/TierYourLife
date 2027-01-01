package com.artiuillab.tieryourlife.feature.tier.data.words

import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.model.inWords
import com.artiuillab.tieryourlife.feature.community.domain.model.isPrivateCopy
import com.artiuillab.tieryourlife.feature.community.domain.model.shownBy
import com.artiuillab.tieryourlife.feature.community.domain.model.translationLocale
import com.artiuillab.tieryourlife.feature.community.domain.model.wordsFor
import com.artiuillab.tieryourlife.feature.community.domain.model.wordsTag
import com.artiuillab.tieryourlife.feature.community.domain.repository.OriginalLists
import com.artiuillab.tieryourlife.feature.tier.data.repository.RoomTierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.model.RankingChoice
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListSummary
import com.artiuillab.tieryourlife.feature.tier.domain.model.TrashEntry
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes

/** A list that is gone, or a phone with no network, is not asked about at every look at one's lists. */
private val ASKED_AGAIN_AFTER = 10.minutes

/**
 * The boards as the reader's language says them: a copy of somebody's list in that list's words, everywhere a board is
 * read. A word only shown goes back to the one saved whenever it is written, so sync, which reads the database, never
 * sees a change in a copy opened in another language.
 */
class WordedTierRepository internal constructor(
    private val boards: TierRepository,
    private val words: FileCopyWords,
    private val originals: OriginalLists,
    private val languageTag: () -> String,
    private val unspoken: () -> String? = { null },
    private val now: () -> Long = System::currentTimeMillis,
) : TierRepository by boards {

    @Inject
    constructor(boards: RoomTierRepository, words: FileCopyWords, originals: OriginalLists, language: ReaderLanguage) :
        this(boards, words, originals, language::tag, language::unspoken)

    private val shown = ShownWords()

    /** When a copy's words were last looked for in vain, by its uid and the language. */
    private val notFoundAt = ConcurrentHashMap<Pair<String, String>, Long>()

    override suspend fun refreshWords(id: Long): Boolean {
        val board = boards.getTierListById(id)?.takeIf { it.isPrivateCopy } ?: return false
        val source = requireNotNull(board.takenFrom)
        val known = words.of(board.uid, locale()) != null
        val list = originals.now(source) ?: originals.lastSeen(source)?.takeUnless { known }
        if (list == null) {
            notFoundAt[board.uid to locale()] = now()
            return false
        }
        return words.keep(board.uid, locale(), withContext(Dispatchers.Default) { list.wordsFor(board, tagFor(list)) })
    }

    override suspend fun copiesWithoutWords(): List<Long> = boards.getTierListSummaries()
        .filter { it.takenFrom != null && it.publishedId == null && words.of(it.uid, locale()) == null && !askedLately(it.uid) }
        .map { it.id }

    private fun askedLately(uid: String): Boolean =
        notFoundAt[uid to locale()]?.let { now() - it < ASKED_AGAIN_AFTER.inWholeMilliseconds } == true

    override suspend fun getTierListById(id: Long): TierList? = boards.getTierListById(id)?.let { worded(it) }

    override suspend fun getTierListByUid(uid: String): TierList? = boards.getTierListByUid(uid)?.let { worded(it) }

    override suspend fun getAllTierLists(): List<TierList> = boards.getAllTierLists().map { worded(it) }

    /** Asked by the list's own page, which has just been read: its words are at hand. */
    override suspend fun getCopiesOf(publishedId: String): List<TierList> {
        val copies = boards.getCopiesOf(publishedId).ifEmpty { return emptyList() }
        keepLastSeen(publishedId, copies)
        return copies.map { worded(it) }
    }

    private suspend fun keepLastSeen(publishedId: String, copies: List<TierList>) {
        val list = originals.lastSeen(publishedId) ?: return
        copies.filter { it.isPrivateCopy }.forEach { words.keep(it.uid, locale(), list.wordsFor(it, tagFor(list))) }
    }

    override suspend fun getTierListSummaries(): List<TierListSummary> = boards.getTierListSummaries().map { board ->
        board.copy(title = wordedTitle(board.id, board.uid, board.title, board.publishedId))
    }

    override suspend fun getTrashEntries(): List<TrashEntry> = boards.getTrashEntries().map { entry ->
        when (entry) {
            is TrashEntry.DeletedList -> entry.copy(title = wordedTitle(entry.id, entry.uid, entry.title, entry.publishedId))
        }
    }

    override suspend fun renameTierList(id: Long, title: String) = boards.renameTierList(id, shown.savedTitle(id, title))

    override suspend fun renameItem(itemId: Long, title: String) = boards.renameItem(itemId, shown.savedCard(itemId, title))

    override suspend fun renameTier(id: Long, label: String, caption: String?) =
        boards.renameTier(id, shown.savedLabel(id, label), shown.savedCaption(id, caption))

    override suspend fun editTier(id: Long, label: String, caption: String?, colorLight: String, colorDark: String) =
        boards.editTier(id, shown.savedLabel(id, label), shown.savedCaption(id, caption), colorLight, colorDark)

    /** Undo knows the tier as it was shown, and gives it a new row, whose words are found again. */
    override suspend fun restoreTier(
        tierListId: Long,
        label: String,
        caption: String?,
        colorLight: String,
        colorDark: String,
        position: Int,
        itemIds: List<Long>,
    ) {
        val there = boards.getTierListById(tierListId)?.tiers.orEmpty().mapTo(mutableSetOf()) { it.id }
        val saved = shown.savedRow(tierListId, there, label, caption)
        boards.restoreTier(tierListId, saved.first, saved.second, colorLight, colorDark, position, itemIds)
        if (saved != label to caption) boards.getTierListById(tierListId)?.let { board -> board.takenFrom?.let { keepLastSeen(it, listOf(board)) } }
    }

    override suspend fun saveReaderVersion(previous: TierList?, board: TierList, source: String, version: Long, choice: RankingChoice?): Long {
        if (previous == null) return boards.saveReaderVersion(null, board, source, version, choice)
        val page = shown.asSavedOver(board, previous, byName = previous.originVersion != version)
        return boards.saveReaderVersion(shown.asSaved(previous), page, source, version, choice)
    }

    /** A copy that goes out as a list of its own went in the words shown, and they are its own from then on. */
    override suspend fun setPublished(id: Long, publishedId: String?, fingerprint: String?) {
        if (publishedId != null) keepShownWords(id)
        boards.setPublished(id, publishedId, fingerprint)
    }

    private suspend fun keepShownWords(id: Long) {
        val saved = boards.getTierListById(id) ?: return
        val said = worded(saved)
        if (said.title != saved.title) boards.renameTierList(id, said.title)
        saved.tiers.zip(said.tiers).forEach { (tier, now) ->
            if (tier.label != now.label || tier.caption != now.caption) boards.renameTier(tier.id, now.label, now.caption)
            tier.items.zip(now.items).forEach { (card, name) -> if (card.title != name.title) boards.renameItem(card.id, name.title) }
        }
        shown.forget(saved)
    }

    private suspend fun worded(board: TierList): TierList {
        if (!board.isPrivateCopy) return board.also(shown::forget)
        val said = board.inWords(words.of(board.uid, locale()) ?: return board)
        shown.note(board, said)
        return said
    }

    private suspend fun wordedTitle(id: Long, uid: String, title: String, publishedId: String?): String {
        if (publishedId != null) return title
        return title.shownBy(words.of(uid, locale())?.title).also { shown.title(id, title, it) }
    }

    private fun tagFor(list: PublishedList): String = wordsTag(list.language, languageTag(), unspoken())

    /** What words are kept by: empty where a list is read as written; a reader of a language the app lacks has their own. */
    private fun locale(): String = listOfNotNull(translationLocale(languageTag()).orEmpty(), unspoken()).joinToString("/")
}
