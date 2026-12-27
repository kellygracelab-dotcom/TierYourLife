package com.artiuillab.tieryourlife.feature.community.presentation.list.components

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.PlacingVersion
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.model.readIn
import com.artiuillab.tieryourlife.feature.community.domain.model.says
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingDraft
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingDrafts
import com.artiuillab.tieryourlife.feature.community.domain.repository.UnsavedRanking
import com.artiuillab.tieryourlife.feature.community.domain.repository.UnsavedRankings
import com.artiuillab.tieryourlife.feature.community.presentation.list.CommunityListUiState
import com.artiuillab.tieryourlife.feature.community.presentation.list.Showing
import com.artiuillab.tieryourlife.feature.community.presentation.list.draftOf
import com.artiuillab.tieryourlife.feature.community.presentation.list.on
import com.artiuillab.tieryourlife.feature.tier.domain.lists.mainCopy
import com.artiuillab.tieryourlife.feature.tier.domain.model.RankingChoice
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Private progress and its account boundary, separate from the public Rankings controller. */
internal class PrivateRankingProgress(
    private val listId: String,
    private val state: MutableStateFlow<CommunityListUiState>,
    private val accounts: AccountRepository,
    private val drafts: RankingDrafts,
    unsavedRankings: UnsavedRankings,
    private val empty: (PublishedList) -> TierList,
    private val invalidateUndo: () -> Unit,
    private val tiers: TierRepository,
) {
    var source: PublishedList? = null
        private set
    private var owner = currentOwner()
    private var ready = true
    private var savedCopy: TierList? = null
    private var guestRankingAtSignIn: TierList? = null
    private val writes = Mutex()
    private val unsaved = UnsavedProgress(listId, unsavedRankings)
    var choice: RankingChoice? = null
        private set

    val isCurrentOwner: Boolean get() = owner == currentOwner()
    val ownerKey: String? get() = owner

    val version: PlacingVersion get() = versionOf(state.value as? CommunityListUiState.Success)

    /** Mine on the page with nothing unsaved is the copy itself; what is moved over it is a draft until it is saved. */
    fun versionOf(page: CommunityListUiState.Success?): PlacingVersion {
        val copy = savedCopy
        val shown = page != null && copy != null && page.savedId == copy.id && !page.unsaved
        return if (shown) PlacingVersion.Copy(requireNotNull(copy).uid) else PlacingVersion.Draft(page?.draftId.orEmpty(), besideCopy = copy != null)
    }

    /** The page as it opens with nothing unsaved. */
    val untouched: CommunityListUiState.Success? get() = unsaved.untouched

    suspend fun opened(
        answer: PublishedList,
        fresh: CommunityListUiState.Success,
        previous: CommunityListUiState.Success?,
        continuing: CommunityListUiState.Success?,
    ): CommunityListUiState.Success {
        val account = currentOwner()
        val before = source
        source = answer
        if (continuing != null) return continuing
        val record = if (fresh.own) null else drafts.read(listId, account)
        val copy = if (fresh.own) null else savedFor(record?.savedBoardUid, answer)
        val kept = if (fresh.own) null else unsaved.read(account)
        return if (account == currentOwner()) {
            owner = account
            savedCopy = copy
            choice = copy?.rankingChoice ?: record?.choice
            val personal = copy?.screenVersion(answer) ?: record?.on(answer, fresh.mine) ?: copy?.placedOn(answer)?.on(answer, fresh.mine)
            val plain = restored(fresh, personal, copy).copy(reader = account)
            if (fresh.own) plain else unsaved.opened(plain, unsavedHere(before, account) ?: kept, answer, account)
        } else {
            previous ?: fresh
        }
    }

    /** What is on the page and unsaved, which the author's newer version finds there; the store may be a move behind. */
    private fun unsavedHere(before: PublishedList?, account: String?): UnsavedRanking? {
        val page = (state.value as? CommunityListUiState.Success)?.takeIf { it.unsaved && it.reader == account } ?: return null
        return before?.takeIf { page.version == it.summary.updatedAtMillis }?.let { UnsavedRanking(page.version, it.items, page.mine.tiers, page.draftId) }
    }

    /** Called with each page shown, on the main thread, where the account and the page change together. */
    fun keepUnsaved(page: CommunityListUiState) {
        val list = source ?: return
        val work = (page as? CommunityListUiState.Success)?.takeIf { it.isReadersOwnWork(list) } ?: return
        if (ready && isCurrentOwner) unsaved.follow(work, list, owner)
    }

    private fun CommunityListUiState.Success.isReadersOwnWork(list: PublishedList): Boolean {
        val settled = !own && !arriving && !saving
        return settled && reader == owner && version == list.summary.updatedAtMillis
    }

    fun listGone() = unsaved.letGo(owner)

    private fun restored(fresh: CommunityListUiState.Success, personal: TierList?, copy: TierList?): CommunityListUiState.Success {
        val shown = if (personal == null) fresh else fresh.copy(
            mine = personal,
            showing = if (fresh.knowsTheirs && copy != null) fresh.showing else Showing.Mine,
            arranged = true,
        )
        return shown.copy(savedId = copy?.id, rankingShown = copy?.rankingOf == listId)
    }

    fun keepTrialForRankingSignIn() {
        val current = state.value as? CommunityListUiState.Success ?: return
        if (accounts.current() == Account.Guest && current.unsaved) guestRankingAtSignIn = current.mine
    }

    suspend fun ownerChanged(account: String?) {
        if (account == owner) {
            resumeOwner()
            return
        }
        ready = false
        val original = source
        val current = state.value as? CommunityListUiState.Success
        val guestProgress = current?.takeIf { owner == null && account != null && it.unsaved }?.mine
        if (current != null) markArriving(true)
        val record = drafts.read(listId, account)
        val copy = original?.let { savedFor(record?.savedBoardUid, it) }
        val kept = original?.let { keptOn(it, copy, record) } ?: record
        val waiting = unsaved.read(account)
        if (currentOwner() != account) return
        owner = account
        ready = true
        savedCopy = copy
        choice = kept?.choice
        val carried = guestProgress.takeIf { it == guestRankingAtSignIn || (kept == null && copy == null && waiting == null) }
        guestRankingAtSignIn = null
        // The same work goes on under the account, and a guest here later starts from the list.
        if (carried == null) invalidateUndo() else unsaved.letGo(owner = null)
        restoreOwner(original, kept, carried, copy, waiting)
    }

    private fun keptOn(original: PublishedList, copy: TierList?, record: RankingDraft?): RankingDraft? =
        copy?.draftOn(original, empty(original)) ?: record ?: copy?.placedOn(original)

    private fun resumeOwner() {
        if (!ready) markArriving(false)
        ready = true
    }

    private fun markArriving(arriving: Boolean) {
        state.update { if (it is CommunityListUiState.Success) it.copy(arriving = arriving) else it }
    }

    private fun restoreOwner(original: PublishedList?, kept: RankingDraft?, guestProgress: TierList?, copy: TierList?, waiting: UnsavedRanking?) {
        val answer = original ?: return
        val emptyBoard = empty(answer)
        val mine = copy?.screenVersion(answer) ?: kept?.on(answer, emptyBoard)
        state.update { now ->
            if (now !is CommunityListUiState.Success || now.version != answer.summary.updatedAtMillis) return@update now
            val plain = now.copy(
                reader = owner,
                mine = mine ?: emptyBoard,
                showing = Showing.Mine,
                arranged = mine != null,
                unsaved = false,
                pickedUp = false,
                draftId = "",
                gameStep = null,
                arriving = false,
                saving = false,
                chosenRanking = null,
                rankings = emptyList(),
                rankingsLoading = false,
                moreRankings = false,
                savedId = copy?.id,
                rankingShown = copy?.rankingOf == listId,
            )
            val page = unsaved.opened(plain, waiting.takeIf { guestProgress == null }, answer, owner)
            if (guestProgress == null) page else plain.copy(mine = guestProgress, arranged = true, unsaved = true, pickedUp = now.pickedUp, draftId = now.draftId)
        }
    }

    /**
     * A copy that came after the page did, from the account's boards (SPEC
     * list-flow Н2): Mine takes its places while nothing is arranged here.
     */
    suspend fun copyMayHaveArrived() {
        val answer = source ?: return
        val account = owner
        if (!waitingForMine(account) || drafts.read(listId, account) != null) return
        val copy = savedFor(null, answer) ?: return
        val mine = copy.screenVersion(answer) ?: (copy.draftOn(answer, empty(answer)) ?: copy.placedOn(answer))?.on(answer, empty(answer)) ?: return
        if (account != currentOwner()) return
        savedCopy = copy
        choice = choice ?: copy.rankingChoice
        state.update { now ->
            val still = now as? CommunityListUiState.Success
            if (still != null && still.unarranged() && still.version == answer.summary.updatedAtMillis) still.copy(mine = mine, arranged = true, savedId = copy.id) else now
        }
    }

    private fun waitingForMine(account: String?): Boolean =
        ready && account == currentOwner() && (state.value as? CommunityListUiState.Success)?.let { !it.own && it.unarranged() } == true

    private fun CommunityListUiState.Success.unarranged() = !arranged && !arriving

    suspend fun <T> withPublicBoard(send: suspend (TierList) -> T): Result<T> = runSuspendCatching {
        val current = checkNotNull(state.value as? CommunityListUiState.Success)
        val original = requireNotNull(source)
        val board = keeping(current.mine, original, current, "").copy(originVersion = original.summary.updatedAtMillis)
        tiers.withReaderPictures(board, keepWebCopies = false, action = send)
    }

    /** The page's Mine as a link takes it, or null while it is not this reader's to send. */
    fun placing(mine: TierList): TierList? {
        val list = source ?: return null
        val current = (state.value as? CommunityListUiState.Success)?.takeIf { it.isReadersOwnWork(list) } ?: return null
        // Neither kept nor changed here: what Mine shows then is the author's.
        val theirs = current.arranged || current.changes > 0
        return if (theirs && ready && isCurrentOwner) keeping(mine, list, current, "").copy(originVersion = current.version) else null
    }

    suspend fun publicVisibility(shown: Boolean) {
        state.update { if (it is CommunityListUiState.Success) it.copy(rankingShown = shown) else it }
        choice = RankingChoice.Ranking
        savedCopy?.takeIf { isCurrentOwner && (!shown || (state.value as? CommunityListUiState.Success)?.unsaved == false) }
            ?.let { tiers.setRankingOf(it.id, listId.takeIf { shown }) }
    }

    /**
     * One list, one copy: what the reader sees becomes theirs, [which] half of
     * it, and saving again changes that copy rather than adding another. A
     * copy of an older version of the list is left as it is. It takes the
     * list's cover from the community; a list without one leaves the cards to
     * make the collage. Never published by saving or dismissing the offer.
     */
    suspend fun saveCopy(which: Showing, languageTag: String, value: RankingChoice? = choice): Long = writes.withLock {
        val account = owner
        val current = checkNotNull(state.value as? CommunityListUiState.Success) { "The list left the screen" }
        val original = requireNotNull(source)
        check(ready && isCurrentOwner && !current.arriving)
        val mine = if (which == Showing.Theirs) current.theirs else current.mine
        val known = savedCopy
        val prepared = keeping(mine, original, current, languageTag)
        val id = tiers.saveReaderVersion(known, prepared, listId, original.summary.updatedAtMillis, value)
        check(account == currentOwner())
        if (value != null) tiers.setRankingChoice(id, value)
        if (current.rankingShown) tiers.setRankingOf(id, listId)
        savedCopy = tiers.getTierListById(id)
        choice = value
        val bound = savedCopy?.let { copy ->
            // Retain the on-screen ids, including newly picked photos, but bind them to their durable rows.
            mine.copy(
                tiers = mine.tiers.mapIndexed { index, row ->
                val stored = copy.tiers.getOrNull(index) ?: return@mapIndexed row
                row.copy(
                    uid = stored.uid,
                    items = row.items.mapIndexed { at, card ->
                    val kept = stored.items.getOrNull(at)
                    if (kept == null) card else card.copy(uid = kept.uid, imageUrl = kept.imageUrl, keepWebCopyOnSave = false)
                },
                )
            },
            )
        } ?: mine
        state.update { if (it is CommunityListUiState.Success && it.version == current.version) it.copy(mine = bound, showing = Showing.Mine, arranged = true) else it }
        drafts.keep(listId, draftOf(original, mine).copy(choice = choice, savedBoardUid = savedCopy?.uid, title = original.summary.title, section = original.summary.category), account)
        id
    }

    private fun keeping(board: TierList, original: PublishedList, current: CommunityListUiState.Success, languageTag: String): TierList {
        val indices = original.items.withIndex().associate { it.value.id to it.index }
        val translated = board.readIn(current.translations.wordsIn(languageTag))
        val sourceRows = original.tiers.withIndex().associate { it.value.id to it.index }
        val storedRows = savedCopy?.tiers?.filterNot { it.isPool }.orEmpty()
        return translated.copy(
            category = current.section,
            coverImageUrl = original.summary.coverImageUrl,
            coverFocus = original.summary.coverFocus,
            coverImageUrls = emptyList(),
            tiers = translated.tiers.map { tier ->
                val stored = sourceRows[tier.id]?.let(storedRows::getOrNull)
                tier.copy(uid = tier.uid.ifBlank { stored?.uid.orEmpty() }, items = tier.items.map { it.copy(sourceIndex = indices[it.id]) })
            },
        )
    }

    /**
     * This reader's copy of [source], whichever version of it and however it
     * was saved, here or on another device: the one the draft names, else the
     * main one. A copy saved without a choice went unrecognised before, and
     * the next Save made a second one (Danylo's Eurovision twice in My lists).
     */
    private suspend fun savedFor(uid: String?, source: PublishedList): TierList? {
        val copies = tiers.getCopiesOf(source.summary.id)
        return copies.firstOrNull { it.uid == uid } ?: copies.mainCopy() ?: copies.maxByOrNull { it.editedAt ?: 0 }
    }

    /**
     * Where a copy that is no longer exactly the list puts the list's cards
     * (SPEC list-flow Н2): renamed tiers, added cards or an older version of
     * the list. A card counts where it is still the list's card at that
     * place; the rest of the list waits in the pool. Null when the tiers no
     * longer match or none of its cards is placed.
     */
    private fun TierList.placedOn(source: PublishedList): RankingDraft? {
        val ranked = tiers.filterNot { it.isPool }
        val sameVersion = originVersion == source.summary.updatedAtMillis
        val seen = mutableSetOf<Int>()
        fun TierItem.at(): Int? = sourceIndex?.takeIf { it in source.items.indices && (sameVersion || source.says(source.items[it].title, title)) && seen.add(it) }
        val rows = ranked.map { tier -> tier.items.mapNotNull { it.at() } }
        if (ranked.size != source.tiers.size || seen.isEmpty()) return null
        return RankingDraft(
            version = source.summary.updatedAtMillis,
            rows = rows,
            pool = source.items.indices.filterNot { it in seen },
            choice = rankingChoice,
            savedBoardUid = uid,
        )
    }

    /** Where the copy's cards stand, as a draft of this version; null for a copy of another version, which is not mapped over. */
    private fun TierList.draftOn(source: PublishedList, empty: TierList): RankingDraft? = takeIf { it.isCopyOf(source, empty) }?.sourceDraft(source)

    private fun currentOwner() = (accounts.current() as? Account.SignedIn)?.recordKey
}
