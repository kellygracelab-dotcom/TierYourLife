package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.core.settings.ReviewMoments
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.core.theme.messages.UserMessages
import com.artiuillab.tieryourlife.core.theme.messages.guard
import com.artiuillab.tieryourlife.core.usage.Usage
import com.artiuillab.tieryourlife.core.usage.UsageFeature
import com.artiuillab.tieryourlife.core.usage.UsageStep
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.Topic
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.repository.PublishCarrier
import com.artiuillab.tieryourlife.feature.community.domain.repository.PublishedNotes
import com.artiuillab.tieryourlife.feature.push.domain.PushAsks
import com.artiuillab.tieryourlife.feature.tier.board.ListFinishing
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.domain.lists.BoardOrder
import com.artiuillab.tieryourlife.feature.tier.domain.lists.withItemMoved
import com.artiuillab.tieryourlife.feature.tier.domain.model.BoardFull
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardNote
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListDisplayMode
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListSummary
import com.artiuillab.tieryourlife.feature.tier.domain.model.withNote
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.repository.UploadAllowance
import com.artiuillab.tieryourlife.feature.tier.domain.repository.fits
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BoardSync
import com.artiuillab.tieryourlife.feature.tier.presentation.navigation.tierDetailRoute
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components.CopiedPictures
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class TierDetailViewModel @Inject constructor(
    private val repository: TierRepository,
    private val community: CommunityRepository,
    private val accountRepository: AccountRepository,
    private val savedStateHandle: SavedStateHandle,
    private val boardSync: BoardSync,
    reviewMoments: ReviewMoments,
    private val uploads: UploadAllowance,
    private val usage: Usage,
    private val preferences: AppPreferences,
    publishCarrier: PublishCarrier?,
    pushAsks: PushAsks,
    internal val words: OwnCardWords,
    publishedNotes: PublishedNotes,
) : ViewModel() {

    private val tierListId = savedStateHandle.tierDetailRoute().tierListId

    private val _screen = MutableStateFlow(TierDetailScreenState(untouchedDraft = savedStateHandle.tierDetailRoute().fresh))

    val screen: StateFlow<TierDetailScreenState> = _screen.asStateFlow()

    // Views onto one value, so a write is seen at once and the screen gets one frame per change.
    private var board: TierDetailUiState
        get() = _screen.value.board
        set(value) {
            _screen.update { it.copy(board = value) }
            (value as? TierDetailUiState.Success)?.list?.let {
                draft.shown(it)
                finishing.seen(it)
            }
        }
    private var allLists: List<TierListSummary>
        get() = _screen.value.allLists
        set(value) = _screen.update { it.copy(allLists = value) }
    private val messages = UserMessages()
    val userMessages: Flow<UserMessage> = messages.flow

    private val draft = NewListDraft(tierListId, repository, usage, viewModelScope, _screen, ::shownList)
    internal val finishing = ListFinishing(reviewMoments, usage, viewModelScope, pushAsks::listFinished, ::shownList)
    private val removedCards = RemovedCards(repository, viewModelScope, messages) { reloadTierList() }

    private val publishing = BoardPublishing(
        tierListId, repository, community, accountRepository, preferences, usage, viewModelScope, _screen, messages, publishCarrier,
        shown = ::shownList,
        edit = { change -> (board as? TierDetailUiState.Success)?.let { board = it.copy(list = change(it.list)) } },
        reload = { reloadTierList() },
        notes = publishedNotes,
        typed = words::typed,
    )
    internal val thoughts get() = publishing.thoughts
    private val publication get() = publishing.publication
    private val sheet get() = publishing.sheet
    internal val publicationState = publishing.publication.state
    internal val publishSheet = publishing.sheet.state

    private fun shownList() = (board as? TierDetailUiState.Success)?.list

    fun confirmPublication() = publication.confirmPreview()
    fun dismissPublication() = publication.dismissPreview()
    fun dismissPublicationError() = publication.dismissError()
    fun updateOverElsewhere() = publication.updateOverElsewhere()

    /** The published list beside the board, after the server said it changed elsewhere. */
    val comparison get() = publication.comparison.window
    fun replacePublished() = publication.comparison.replace()
    fun keepEditing() = publishing.keepEditing()
    fun dismissRankingOffer() = publication.dismissOffer()

    /** Show in Rankings from the sheet: the offer it opened with, or the board as it is now. */
    fun showInRankings() = if (publicationState.value.offer != null) publication.shareOffer() else publishing.shareRanking()

    fun recheckOriginal() = publication.recheckOriginal()

    private val copiedPictures = CopiedPictures(
        repository, community, viewModelScope,
        current = ::shownList,
        reload = ::reloadTierList,
    )

    /** A card whose picture would not load; on a copy, its original may show another by now. */
    fun pictureLost(card: TierItem) = copiedPictures.lost(card)

    fun openPublishSheet() = sheet.open()

    fun leavePublishSheetForCover() = sheet.stepAside(away = true)

    fun backToPublishSheet() = sheet.stepAside(away = false)
    fun chooseSection(section: String) = sheet.chooseSection(section)
    fun chooseTopic(topic: Topic?) = sheet.chooseTopic(topic)
    fun proposeTopic(name: String) = sheet.proposeTopic(name)
    fun showThoughtsFromSheet(show: Boolean) = sheet.showThoughts(show)
    fun publishFromSheet() = sheet.publish()
    fun publishFromSheetAfterSignIn() = sheet.publishAfterSignIn()
    fun signedInForSheet() = sheet.signedIn()

    fun nameFromSheet(title: String) = sheet.name(title)

    private var syncing: Job? = null

    /** Back on the board: what the website did meanwhile comes in, as on the boards screen (QA 15.12, N1). */
    fun screenResumed() {
        syncHere()
        thoughts.refresh()
    }

    private var readIn: String? = null

    /** On opening, and again once the app speaks another language: a copy says its list's words in the reader's. */
    fun readIn(languageTag: String) {
        val turned = readIn.let { it != null && it != languageTag }
        readIn = languageTag
        viewModelScope.launch {
            val found = runSuspendCatching { repository.refreshWords(tierListId) }.onFailure { Timber.w(it, "Finding a copy's words failed") }.getOrDefault(false)
            if (found || turned) reloadTierList()
        }
    }

    private fun syncHere() {
        if (syncing?.isActive == true) return
        syncing = viewModelScope.launch { runSuspendCatching { boardSync.sync() } }
    }

    fun closePublishSheet() = publishing.closeSheet()

    init {
        words.onMarked = ::wordsMarked
        viewModelScope.launch { words.findAny() }
        publishing.start()
        // What the website or another phone did since shows on the board that is open, not the next time it opens.
        viewModelScope.launch {
            boardSync.finished.collect { report ->
                if (report.carried > 0) reloadTierList() else publishing.readStanding(shownList())
            }
        }
        syncHere()
        viewModelScope.launch {
            var observed: Account? = null
            accountRepository.account.collectLatest { account ->
                val changedOwner = observed != null &&
                    (
                    (observed as? Account.SignedIn)?.recordKey != (account as? Account.SignedIn)?.recordKey || observed == Account.Unknown
                    )
                observed = account
                _screen.update { it.copy(signedIn = account is Account.SignedIn, ownName = (account as? Account.SignedIn)?.authorName) }
                if (changedOwner) {
                    _screen.update { it.copy(addedPoolCard = null) }
                    publication.accountChanged()
                    board = TierDetailUiState.Loading
                    thoughts.seen()
                    reloadTierList()
                }
            }
        }
        loadTierList()
    }

    /** Offered where somebody stands after changing the board. The same act as publishing, over the same id, so the link keeps working. */
    fun updatePublished() = setPublic(true)

    /** From the publish buttons, which say beforehand what will happen: no panel to confirm. */
    fun setPublic(public: Boolean) = publishing.setPublic(public)

    /** Finishes the publish that asked for it: a tap becoming two is smaller than a tap that only refuses. */
    fun setCategory(category: String) = publishing.setCategory(category)
    fun categoryNotChosen() = publishing.categoryNotChosen()

    private var boardsBesideWanted = false

    fun loadTierList() {
        viewModelScope.launch { reloadTierList() }
        if (boardsBesideWanted) loadBoardsBeside()
    }

    /** After a read that failed: the spinner, then the board or what stopped it. */
    fun retryRead() {
        if (board != TierDetailUiState.ReadFailed) return
        board = TierDetailUiState.Loading
        viewModelScope.launch { reloadTierList() }
    }

    /** A game's result, or its undo, went through the repository: the board reads itself again. */
    fun arrangedByGame() {
        changedHere()
        viewModelScope.launch { reloadTierList(byGame = true) }
    }

    /** A phone never shows the column, so it never reads it. */
    fun wantBoardsBeside() {
        if (boardsBesideWanted) return
        boardsBesideWanted = true
        loadBoardsBeside()
    }

    private fun loadBoardsBeside() {
        viewModelScope.launch {
            runSuspendCatching { repository.getTierListSummaries() }
                .onSuccess { lists -> allLists = BoardOrder.asOnHome(lists) }
                .onFailure { Timber.w(it, "Reading the lists beside this board failed") }
        }
    }

    fun addItemToPool(title: String, imageUrl: String?) {
        mutate("Adding item to pool") {
            withinTheBoard {
                revealAdded(repository.addItemToPool(tierListId, title, imageUrl))
                usage.step(UsageStep.FirstCard)
            }
        }
    }

    fun addItemsToPool(items: List<PoolItemDraft>) {
        val photos = items.count { it.galleryUri != null }
        mutate("Adding items to pool") {
            withinTheBoard {
                val ids = try {
                    repository.addItemsToPool(tierListId, items)
                } catch (full: BoardFull) {
                    countPhotos(items.take(full.added))
                    throw full
                }
                countPhotos(items.take(ids.size))
                ids.firstOrNull()?.let {
                    revealAdded(it)
                    usage.step(UsageStep.FirstCard)
                }
            }
        }
        if (photos > 0) sayWhenTheyWait(photos)
    }

    private fun countPhotos(items: List<PoolItemDraft>) = items.forEach { if (it.galleryUri != null) usage.count(UsageFeature.PictureOwn) }

    /** A full board is said as it is, with what to do: not the plain "That did not work". */
    private suspend fun withinTheBoard(add: suspend () -> Unit) {
        try {
            add()
        } catch (full: BoardFull) {
            full.firstAddedId?.let(::revealAdded)
            messages.send(UserMessage.BoardFull(most = TierList.MAX_CARDS, someWentIn = full.added > 0))
        }
    }

    /** Kept here either way; past today's limit for the account they go up tomorrow, which is said once for the choice. */
    private fun sayWhenTheyWait(count: Int) {
        if (accountRepository.current() !is Account.SignedIn) return
        viewModelScope.launch {
            if (!uploads.ask(count).fits(count)) messages.send(UserMessage.UploadsToday)
        }
    }

    private fun revealAdded(id: Long) = _screen.update { it.copy(addedPoolCard = id) }

    fun poolCardShown(id: Long) = _screen.update {
        if (it.addedPoolCard == id) it.copy(addedPoolCard = null) else it
    }

    fun moveItem(itemId: Long, toTierId: Long, toPosition: Int) {
        val current = board
        if (current is TierDetailUiState.Success) {
            val moved = current.list.withItemMoved(itemId, toTierId, toPosition)
            finishing.moved(itemId, current.list, moved)
            board = current.copy(list = moved)
        }
        mutate("Moving an item") {
            repository.moveItem(itemId, toTierId, toPosition)
        }
    }

    fun returnAllToPool() {
        val current = board as? TierDetailUiState.Success ?: return
        if (current.list.tiers.none { !it.isPool && it.items.isNotEmpty() }) return
        mutate("Returning all cards to the pool") { repository.returnAllToPool(tierListId) }
    }

    /**
     * Into the trash from List settings, as Delete does in Your lists: a list out in
     * the community comes down first, or stays here, out, and says so. One out under
     * another account is that account's to take down. [onGone] once it is in the trash.
     */
    fun deleteList(onGone: () -> Unit) {
        if (board !is TierDetailUiState.Success) return
        publishing.delete {
            finishing.forget()
            onGone()
        }
    }

    fun reorderTiers(orderedTierIds: List<Long>) {
        val current = board
        if (current is TierDetailUiState.Success) {
            val orderedSet = orderedTierIds.toSet()
            val byId = current.list.tiers.associateBy { it.id }
            val queue = ArrayDeque(orderedTierIds.mapNotNull { byId[it] })
            val reorderedTiers = current.list.tiers.map { tier ->
                if (tier.id in orderedSet) queue.removeFirst() else tier
            }
            board = current.copy(list = current.list.copy(tiers = reorderedTiers))
        }
        mutate("Reordering tiers") {
            repository.reorderTiers(orderedTierIds)
        }
    }

    fun deleteTierToPool(tierId: Long, onDeleted: () -> Unit) {
        mutate("Deleting a tier") {
            check(repository.deleteTierToPool(tierId))
            onDeleted()
        }
    }

    fun restoreTier(
        label: String,
        caption: String?,
        colorLight: String,
        colorDark: String,
        position: Int,
        itemIds: List<Long>,
    ) {
        mutate("Restoring a tier") {
            repository.restoreTier(tierListId, label, caption, colorLight, colorDark, position, itemIds)
        }
    }

    /** Gone for good; what it was is kept until the snackbar's Undo is used or let go. */
    fun deleteItem(itemId: Long) {
        changedHere()
        removedCards.delete(itemId)
    }

    fun restoreItem(itemId: Long) {
        changedHere()
        removedCards.restore(itemId)
    }

    fun forgetDeletedItem(itemId: Long) = removedCards.forget(itemId)

    fun addTier(label: String, caption: String?, colorLight: String, colorDark: String) {
        mutate("Adding a tier") {
            repository.addTier(tierListId, label, caption, colorLight, colorDark)
        }
    }

    fun editTier(id: Long, label: String, caption: String?, colorLight: String, colorDark: String) {
        mutate("Editing a tier") {
            repository.editTier(id, label, caption, colorLight, colorDark)
        }
    }

    fun setDisplayMode(displayMode: TierListDisplayMode) {
        mutate("Changing the display mode") {
            repository.setTierListDisplayMode(tierListId, displayMode)
        }
    }

    /** Back from the board: a New list left as it came is removed first, so no empty list stays behind or reaches the account. */
    fun leave(then: () -> Unit) = draft.leave(then)

    fun renameTierList(title: String) {
        mutate("Renaming the list") {
            repository.renameTierList(tierListId, title)
        }
    }

    fun renameItem(itemId: Long, title: String) {
        mutate("Renaming a card") {
            repository.renameItem(itemId, title)
        }
    }

    fun removeAddedItems(itemIds: List<Long>) {
        mutate("Removing added items") {
            itemIds.forEach { itemId -> repository.deleteTierItemPermanently(itemId) }
        }
    }

    /** Only the mark: what the words say is the page's to hold, and the board need not be drawn again for each letter. */
    private fun wordsMarked(itemId: Long, note: CardNote?) {
        val current = board as? TierDetailUiState.Success ?: return
        val item = current.list.tiers.firstNotNullOfOrNull { tier -> tier.items.firstOrNull { it.id == itemId } } ?: return
        if ((item.note == null) != (note == null)) board = current.copy(list = current.list.withNote(itemId, note))
        thoughts.seen()
    }

    private fun changedHere() = _screen.update { it.copy(changes = it.changes + 1) }

    private var changesInFlight = 0

    /** Read back once the last of a burst lands: a read between two moves would put the second card back for a frame. */
    private fun mutate(operation: String, block: suspend () -> Unit) {
        changedHere()
        changesInFlight++
        viewModelScope.launch {
            try {
                messages.guard(operation) { block() }
            } finally {
                changesInFlight--
            }
            if (changesInFlight == 0) reloadTierList()
        }
    }

    /** Read again if words were kept meanwhile: the read may be from before them. */
    private suspend fun readWithWords(): TierList? {
        while (true) {
            val kept = words.kept
            val list = repository.getTierListById(tierListId)
            if (kept == words.kept) return list?.let(words::over)
        }
    }

    private var loadRevision = 0

    private suspend fun reloadTierList(byGame: Boolean = false) {
        val revision = ++loadRevision
        val owner = (accountRepository.current() as? Account.SignedIn)?.recordKey
        val hasVisibleList = board is TierDetailUiState.Success
        runSuspendCatching {
            val list = readWithWords()
            if (changesInFlight > 0 || revision != loadRevision || owner != (accountRepository.current() as? Account.SignedIn)?.recordKey) return
            board = if (list != null) {
                publishing.read(list)
                TierDetailUiState.Success(list)
            } else {
                TierDetailUiState.NotFound
            }
            if (list != null) publishing.shown(list, owner, byGame)
        }.onFailure { e ->
            if (revision != loadRevision || owner != (accountRepository.current() as? Account.SignedIn)?.recordKey) return
            Timber.w(e, "Loading the tier list failed")
            if (hasVisibleList) {
                messages.send(UserMessage.ActionFailed)
            } else {
                board = TierDetailUiState.ReadFailed
            }
        }
    }
}
