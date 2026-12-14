package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.core.settings.ReviewMoments
import com.artiuillab.tieryourlife.core.settings.notePublished
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.core.theme.messages.UserMessages
import com.artiuillab.tieryourlife.core.theme.messages.guard
import com.artiuillab.tieryourlife.core.theme.messages.picturesDroppedMessage
import com.artiuillab.tieryourlife.core.usage.Usage
import com.artiuillab.tieryourlife.core.usage.UsageFeature
import com.artiuillab.tieryourlife.core.usage.UsageStep
import com.artiuillab.tieryourlife.core.usage.boardMade
import com.artiuillab.tieryourlife.core.usage.listFinished
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishRefused
import com.artiuillab.tieryourlife.feature.community.domain.model.Topic
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateReview
import com.artiuillab.tieryourlife.feature.community.domain.repository.Carrying
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.repository.InlinePublishCarrier
import com.artiuillab.tieryourlife.feature.community.domain.repository.PublishCarrier
import com.artiuillab.tieryourlife.feature.community.domain.repository.Published
import com.artiuillab.tieryourlife.feature.community.domain.repository.RecordPublished
import com.artiuillab.tieryourlife.feature.push.domain.PushAsks
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.UpdateDone
import com.artiuillab.tieryourlife.feature.tier.domain.lists.cardCount
import com.artiuillab.tieryourlife.feature.tier.domain.lists.finishedFrom
import com.artiuillab.tieryourlife.feature.tier.domain.lists.withItemMoved
import com.artiuillab.tieryourlife.feature.tier.domain.model.BoardFull
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft
import com.artiuillab.tieryourlife.feature.tier.domain.model.RemovedTierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListDisplayMode
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListSummary
import com.artiuillab.tieryourlife.feature.tier.domain.model.manualPoolItems
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.repository.UploadAllowance
import com.artiuillab.tieryourlife.feature.tier.domain.repository.fits
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BoardSync
import com.artiuillab.tieryourlife.feature.tier.presentation.navigation.tierDetailRoute
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components.BoardPublicationController
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components.CopiedPictures
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components.PublishSheetController
import com.artiuillab.tieryourlife.feature.tier.presentation.trash.publishedByAnotherAccount
import com.artiuillab.tieryourlife.feature.tier.presentation.trash.withListSent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

@HiltViewModel
class TierDetailViewModel @Inject constructor(
    private val repository: TierRepository,
    private val community: CommunityRepository,
    private val accountRepository: AccountRepository,
    private val savedStateHandle: SavedStateHandle,
    private val boardSync: BoardSync = BoardSync.None,
    private val reviewMoments: ReviewMoments = ReviewMoments.None,
    private val uploads: UploadAllowance = UploadAllowance.None,
    private val usage: Usage = Usage.None,
    private val preferences: AppPreferences? = null,
    publishCarrier: PublishCarrier? = null,
    private val pushAsks: PushAsks = PushAsks.None,
) : ViewModel() {

    private val tierListId = savedStateHandle.tierDetailRoute().tierListId

    private val _screen = MutableStateFlow(TierDetailScreenState(untouchedDraft = savedStateHandle.tierDetailRoute().fresh))

    /** A fresh board as New list made it, to tell the first real change by. */
    private var asMade: TierList? = null

    /** Waited for on the way out: a board left before it was kept would stay a draft and go with the next New list. */
    private var keeping: Job? = null

    val screen: StateFlow<TierDetailScreenState> = _screen.asStateFlow()

    // Views onto one value, so a write is seen at once and the screen gets one frame per change.
    private var board: TierDetailUiState
        get() = _screen.value.board
        set(value) {
            _screen.update { it.copy(board = value) }
            (value as? TierDetailUiState.Success)?.list?.let(::keepOnceChanged)
        }
    private var allLists: List<TierListSummary>
        get() = _screen.value.allLists
        set(value) = _screen.update { it.copy(allLists = value) }
    private var publishing: Boolean
        get() = _screen.value.publish.publishing
        set(value) = updatePublish { it.copy(publishing = value) }
    private var publishError: PublishError?
        get() = _screen.value.publish.error
        set(value) = updatePublish { it.copy(error = value) }
    private var publishedIsBehind: Boolean
        get() = _screen.value.publish.publishedIsBehind
        set(value) = updatePublish { it.copy(publishedIsBehind = value) }
    private var publicPending: Boolean?
        get() = _screen.value.publish.publicPending
        set(value) = updatePublish { it.copy(publicPending = value) }
    private var categoryWanted: Boolean
        get() = _screen.value.publish.categoryWanted
        set(value) = updatePublish { it.copy(categoryWanted = value) }
    private var awaitingApproval: Boolean
        get() = _screen.value.publish.awaitingApproval
        set(value) = updatePublish { it.copy(awaitingApproval = value) }

    private var updateReview: UpdateReview?
        get() = _screen.value.publish.updateReview
        set(value) = updatePublish { it.copy(updateReview = value) }

    /** As the last check of what is published said; a run of sync asks again. */
    private fun readAwaitingApproval(list: TierList?) {
        updatePublish { it.copy(changedElsewhere = list?.publishedId != null && preferences?.updateGoesOver(list.uid) == true) }
        val id = list?.publishedId
        awaitingApproval = id != null && id in preferences?.awaitingApproval().orEmpty()
        updateReview = id?.let { UpdateReview.of(it in preferences?.updatesUnderReview().orEmpty(), preferences?.refusedUpdates()?.get(it)) }
    }

    private fun updatePublish(change: (PublishState) -> PublishState) =
        _screen.update { it.copy(publish = change(it.publish)) }

    private val record = RecordPublished(repository, community, goesOver = { uid, over -> preferences?.setUpdateGoesOver(uid, over) }, standing = ::storeStanding)

    /** With none given, a publish lives as long as this screen does. */
    private val carrier = publishCarrier ?: InlinePublishCarrier(viewModelScope, community, record)

    private fun storeStanding(published: Published) {
        preferences?.notePublished(published.id, published.awaitingApproval, published.updateUnderReview)
    }

    // The publish button's state, from the checks before a publish and from the carrier after.
    private var checking = false
    private var checkingPending: Boolean? = null
    private var carrying: Carrying? = null
    private var tripEnd: Job? = null

    private fun showSending() {
        // Read now, not as last collected: the checks hand on and stop being busy in one step.
        val going = carrier.going.value[tierListId]
        publishing = checking || going != null
        publicPending = checkingPending ?: true.takeIf { going != null }
        updatePublish { it.copy(waitingForConnection = going?.offline == true) }
        // A trip can end before the collector below saw it start, and then it hears nothing: Updating would stay.
        if (going != null && tripEnd?.isActive != true) {
            tripEnd = viewModelScope.launch {
                carrier.going.first { tierListId !in it }
                showSending()
            }
        }
    }

    /** On its way: the sheet's work is done; past a minute, said once. */
    private fun carryingNow(now: Carrying?) {
        val was = carrying
        carrying = now
        if (now != null && was == null) sheet.close()
        if (now?.slow == true && was?.slow != true) viewModelScope.launch { messages.send(UserMessage.StillUpdating) }
        showSending()
    }

    private val messages = UserMessages()
    val userMessages: Flow<UserMessage> = messages.flow

    private val removedItems = mutableMapOf<Long, Deferred<RemovedTierItem?>>()
    private val publication = BoardPublicationController(
        repository, community, accountRepository, viewModelScope,
        current = { (board as? TierDetailUiState.Success)?.list },
        busy = { value, pending ->
            checking = value
            checkingPending = pending
            showSending()
        },
        error = { reason ->
            publishError = reason
            if (reason == PublishError.TopicUnavailable) forgetTopic()
            if (reason == PublishError.ListGone || reason == PublishError.NotYours) forgetPublished()
        },
        wantsCategory = { categoryWanted = true },
        takeDown = ::takeDown,
        recorded = ::recordPublished,
        reload = ::reloadTierList,
        carrier = carrier,
        couldNotUpdate = { messages.send(UserMessage.CouldNotUpdate) },
        couldNotCheck = { messages.send(UserMessage.CouldNotCheck) },
    )
    internal val publicationState = publication.state

    fun confirmPublication() = publication.confirmPreview()
    fun dismissPublication() = publication.dismissPreview()
    fun dismissPublicationError() = publication.dismissError()
    fun updateOverElsewhere() = publication.updateOverElsewhere()
    fun replacePublished() = publication.replacePublished()

    /** The comparison closed by any of its ways: the dot says the rest. */
    fun keepEditing() {
        publication.keepEditing()
        readAwaitingApproval((board as? TierDetailUiState.Success)?.list)
    }
    fun dismissRankingOffer() = publication.dismissOffer()
    fun shareRankingOffer(onSignIn: () -> Unit) = publication.shareOffer(onSignIn)
    fun recheckOriginal() = publication.recheckOriginal()

    private val copiedPictures = CopiedPictures(
        repository, community, viewModelScope,
        current = { (board as? TierDetailUiState.Success)?.list },
        reload = ::reloadTierList,
    )

    /** A card whose picture would not load; on a copy, its original may show another by now. */
    fun pictureLost(card: TierItem) = copiedPictures.lost(card)

    private val sheet = PublishSheetController(
        repository, community, viewModelScope,
        current = { (board as? TierDetailUiState.Success)?.list },
        reload = ::reloadTierList,
        publish = { setPublic(true) },
    )
    internal val publishSheet = sheet.state

    fun openPublishSheet() = sheet.open()

    fun leavePublishSheetForCover() = sheet.leaveForCover()

    fun backToPublishSheet() = sheet.back()
    fun chooseSection(section: String) = sheet.chooseSection(section)
    fun chooseTopic(topic: Topic?) = sheet.chooseTopic(topic)
    fun proposeTopic(name: String) = sheet.proposeTopic(name)
    fun publishFromSheet() = sheet.publish()
    fun publishFromSheetAfterSignIn() = sheet.publishAfterSignIn()
    fun signedInForSheet() = sheet.signedIn()

    fun nameFromSheet(title: String) = sheet.name(title)

    /** Closed by hand: what it said of a refusal goes with it, rather than opening the settings after. */
    fun closePublishSheet() {
        sheet.close()
        if (!publishing) dismissPublicationError()
    }

    init {
        viewModelScope.launch { carrier.going.map { it[tierListId] }.distinctUntilChanged().collect(::carryingNow) }
        viewModelScope.launch { carrier.ended.collect { publication.carried(it) } }
        // What the website or another phone did since shows on the board that is open, not the next time it opens.
        viewModelScope.launch {
            boardSync.finished.collect { report ->
                if (report.carried > 0) reloadTierList() else readAwaitingApproval((board as? TierDetailUiState.Success)?.list)
            }
        }
        viewModelScope.launch { runSuspendCatching { boardSync.sync() } }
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
                    reloadTierList()
                }
            }
        }
        loadTierList()
    }

    /** Offered where somebody stands after changing the board. The same act as publishing, over the same id, so the link keeps working. */
    fun updatePublished() = setPublic(true)

    private fun refreshPublishedStanding(list: TierList) {
        viewModelScope.launch {
            publishedIsBehind = runSuspendCatching { repository.isKnownBehind(list) }
                .onFailure { Timber.w(it, "Comparing the published copy failed") }
                .getOrNull() ?: return@launch
        }
    }

    /** From the publish buttons, which say beforehand what will happen: no panel to confirm. */
    fun setPublic(public: Boolean) = publication.setPublic(public, direct = true)

    /** A copy of someone's list goes out as this person's ranking of it, at once. */
    fun shareRanking() = publication.setPublic(public = true, asRanking = true, direct = true)

    /** A ranking comes down from the list it sits beside; a list of its own comes down by its id. */
    private suspend fun takeDown(list: TierList): Result<Published?> {
        val rankingOf = list.rankingOf
        val publishedId = list.publishedId
        return when {
            rankingOf != null -> community.withdrawRanking(rankingOf).map { null }
            publishedId != null -> community.unpublish(publishedId).map { null }
            else -> Result.success(null)
        }
    }

    /** Out or down. Out, the carrier has written it onto the board already: this is what the screen shows of it. */
    private suspend fun recordPublished(list: TierList, published: Published?) {
        if (published == null) {
            val recorded = messages.guard("Recording the list taken down") {
                repository.setPublished(tierListId, null, null)
                repository.setRankingOf(tierListId, null)
            }
            if (recorded) showPublished(null, null)
            awaitingApproval = false
            updateReview = null
            return
        }
        // Before anything waits: reading the list back would land after the
        // switch stops showing it as pending, and spring it back for a frame.
        showPublished(published, list.newTopicName?.takeIf { published.topicId != null && list.topicId == null })
        awaitingApproval = !published.ranking && published.awaitingApproval
        updateReview = UpdateReview.Waiting.takeIf { published.updateUnderReview }
        // As sent; the reading after says whether the board changed meanwhile.
        publishedIsBehind = false
        announcePublished(list, published)
    }

    /**
     * Out: the sheet has done its work, and the snackbar says the rest. An
     * Update says it on its button (Designer 14.12): ✓ Updated, or Up to date
     * when the list said so already; only pictures left out still need words.
     */
    private suspend fun announcePublished(list: TierList, published: Published) {
        val wasOut = list.publishedId != null || list.rankingOf != null
        if (!wasOut) usage.step(UsageStep.Published)
        if (list.publishedId != null && !published.ranking) {
            showDone(if (published.unchanged) UpdateDone.UpToDate else UpdateDone.Updated)
            picturesDroppedMessage(published.droppedPictures)?.let { messages.send(it) }
            return
        }
        messages.send(publishedMessage(published, wasOut = wasOut))
    }

    private var doneShown: Job? = null

    private fun showDone(done: UpdateDone) {
        doneShown?.cancel()
        updatePublish { it.copy(done = done, changedElsewhere = false) }
        doneShown = viewModelScope.launch {
            delay(DONE_SHOWN_MS)
            updatePublish { it.copy(done = null) }
        }
    }

    /**
     * A board out as a list that does not know its base (moved between
     * phones before the account kept it, Proxy 14.12) asks once, quietly: an
     * Update with no base is answered «unchanged» with the base to keep when
     * the board says what the list says, and is never written. Anything else
     * is kept to itself until its author presses Update.
     */
    private fun learnBase(list: TierList) {
        val owner = (accountRepository.current() as? Account.SignedIn)?.recordKey ?: return
        if (list.publishedId == null || list.publishedRevision != null || list.uid.isBlank() || !asked.add(list.uid)) return
        if (list.id in carrier.going.value) return
        viewModelScope.launch {
            val base = runSuspendCatching { community.learnBase(list, owner) }.getOrNull() ?: return@launch
            // The account's copy takes it up with the next sync: a base newer than the one it holds goes up alone.
            runSuspendCatching { repository.setPublishedRevision(list.id, base) }.onFailure { Timber.w(it, "Keeping the learned base failed") }
        }
    }

    /** Held for a moderator says more than where the copy went, and has nothing to view yet. */
    private fun publishedMessage(published: Published, wasOut: Boolean): UserMessage = when {
        published.underReview -> picturesDroppedMessage(published.droppedPictures) ?: UserMessage.PublishedUnderReview
        else -> UserMessage.Published(
            updated = wasOut,
            ranking = published.ranking,
            droppedPictures = published.droppedPictures,
            awaitingApproval = published.awaitingApproval,
            updateUnderReview = published.updateUnderReview,
        )
    }

    /** Finishes the publish that asked for it: a tap becoming two is smaller than a tap that only refuses. */
    fun setCategory(category: String) {
        val publishNext = categoryWanted
        categoryWanted = false
        viewModelScope.launch {
            messages.guard("Setting the category") { repository.setCategory(tierListId, category) }
            reloadTierList()
            if (publishNext) setPublic(true)
        }
    }

    fun categoryNotChosen() {
        categoryWanted = false
    }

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

    /** A game's result, or its undo, went through the repository: the board reads itself again, and a result may be shown to others. */
    fun arrangedByGame(undone: Boolean) {
        viewModelScope.launch { reloadTierList(afterGame = !undone) }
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
                .onSuccess { lists -> allLists = lists }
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
        mutate("Adding items to pool") {
            withinTheBoard {
                repository.addItemsToPool(tierListId, items).firstOrNull()?.let {
                    revealAdded(it)
                    usage.step(UsageStep.FirstCard)
                }
            }
        }
    }

    fun addManualItem(title: String, photoUris: List<String>) {
        mutate("Adding a manual item") {
            withinTheBoard {
                val ids = try {
                    repository.addItemsToPool(tierListId, manualPoolItems(title, photoUris))
                } catch (full: BoardFull) {
                    if (photoUris.isNotEmpty()) repeat(full.added) { usage.count(UsageFeature.PictureOwn) }
                    throw full
                }
                ids.firstOrNull()?.let(::revealAdded)
                if (photoUris.isNotEmpty()) repeat(ids.size) { usage.count(UsageFeature.PictureOwn) }
                if (ids.isNotEmpty()) usage.step(UsageStep.FirstCard)
            }
        }
        if (photoUris.isNotEmpty()) sayWhenTheyWait(photoUris.size)
    }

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
            board = current.copy(list = moved)
            if (moved.finishedFrom(current.list)) {
                viewModelScope.launch {
                    delay(ReviewMoments.FINISHED_PAUSE_MS)
                    reviewMoments.listFinished(moved.cardCount())
                    usage.listFinished(moved.cardCount())
                    pushAsks.listFinished()
                }
            }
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
        viewModelScope.launch {
            val answered = carrier.stop(tierListId)
            // Read after the stop: a first publish that ended meanwhile wrote its id onto the board, not onto the screen's copy.
            val found = repository.getTierListById(tierListId) ?: return@launch
            val list = community.withListSent(found, answered).getOrElse {
                messages.send(UserMessage.PublishedListStillPublic)
                return@launch
            }
            val somebodyElses = preferences?.let { publishedByAnotherAccount(accountRepository, it) }.orEmpty()
            val out = list.rankingOf != null || list.publishedId != null
            if (out && list.publishedId !in somebodyElses) {
                if (takeDown(list).isFailure) {
                    messages.send(UserMessage.PublishedListStillPublic)
                    return@launch
                }
                messages.guard("Recording the list taken down") {
                    repository.setPublished(tierListId, null, null)
                    repository.setRankingOf(tierListId, null)
                }
            }
            if (messages.guard("Deleting the list") { repository.deleteTierLists(listOf(tierListId)) }) onGone()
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
        removedItems[itemId] = viewModelScope.async {
            var removed: RemovedTierItem? = null
            messages.guard("Deleting an item") { removed = repository.deleteTierItem(itemId) }
            reloadTierList()
            removed
        }
    }

    fun restoreItem(itemId: Long) {
        val removal = removedItems.remove(itemId) ?: return
        viewModelScope.launch {
            val removed = removal.await() ?: return@launch
            messages.guard("Restoring an item") { repository.restoreTierItem(removed) }
            reloadTierList()
        }
    }

    fun forgetDeletedItem(itemId: Long) {
        val removal = removedItems.remove(itemId) ?: return
        viewModelScope.launch {
            val removed = removal.await() ?: return@launch
            // Nothing on screen changes, so a failure here is not the person's to hear about.
            runSuspendCatching { repository.forgetRemovedTierItem(removed) }
                .onFailure { Timber.w(it, "Letting go of a removed item's picture failed") }
        }
    }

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
    fun leave(then: () -> Unit) {
        val keeping = keeping
        if (!_screen.value.untouchedDraft && keeping?.isActive != true) return then()
        viewModelScope.launch {
            keeping?.join()
            if (_screen.value.untouchedDraft) {
                runSuspendCatching {
                    val now = repository.getTierListById(tierListId)
                    val made = asMade
                    if (now != null && made != null && now.asEdited() != made.asEdited()) keep()?.join() else repository.discardDraft(tierListId)
                }.onFailure { Timber.w(it, "Leaving a new list") }
            }
            then()
        }
    }

    private fun keepOnceChanged(list: TierList) {
        if (!_screen.value.untouchedDraft) return
        val made = asMade ?: return run { asMade = list }
        if (list.asEdited() != made.asEdited()) keep()
    }

    private fun keep(): Job? {
        if (!_screen.value.untouchedDraft) return keeping
        _screen.update { it.copy(untouchedDraft = false) }
        val ranked = (board as? TierDetailUiState.Success)?.list?.displayMode == TierListDisplayMode.FLAT_RANKED
        return viewModelScope.launch {
            runSuspendCatching { repository.keepDraft(tierListId) }.onSuccess { usage.boardMade(ranked) }
        }.also { keeping = it }
    }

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

    private fun showPublished(published: Published?, waiting: String?) {
        val current = board
        if (current is TierDetailUiState.Success) {
            val list = current.list
            val out = list.copy(
                publishedId = published?.takeUnless { it.ranking }?.id,
                rankingOf = published?.takeIf { it.ranking }?.id,
            )
            val topicId = published?.topicId
            board = current.copy(
                list = when {
                    topicId != null -> out.copy(
                        topicId = topicId,
                        topicName = list.topicName ?: list.newTopicName ?: published.topicName,
                        newTopicName = waiting,
                        topicTakenOff = false,
                    )
                    published != null -> out.copy(topicTakenOff = false)
                    else -> out
                },
            )
        }
    }

    /** The list it was out as is not there to replace: the board is private again, and Public makes a new one. */
    private fun forgetPublished() {
        viewModelScope.launch {
            val recorded = messages.guard("Forgetting a list that is gone") { repository.setPublished(tierListId, null, null) }
            val current = board
            if (recorded && current is TierDetailUiState.Success) {
                board = current.copy(list = current.list.copy(publishedId = null, publishedFingerprint = null))
            }
        }
    }

    /** A topic the server will not take any more is no topic: the next attempt goes without it. */
    private fun forgetTopic() {
        viewModelScope.launch {
            val recorded = messages.guard("Forgetting a refused topic") { repository.setTopic(tierListId, null, null, null) }
            val current = board
            if (recorded && current is TierDetailUiState.Success) {
                board = current.copy(list = current.list.copy(topicId = null, topicName = null, newTopicName = null))
            }
        }
    }

    /** Only the message the list itself can answer is dropped; a server refusal stands until the next attempt. */
    private fun dropSettledPublishError(list: TierList) {
        val settled = publishError == PublishError.NothingToPublish &&
            list.tiers.any { it.items.isNotEmpty() }
        if (settled) publishError = null
    }

    private var changesInFlight = 0

    /** Read back once the last of a burst lands: a read between two moves would put the second card back for a frame. */
    private fun mutate(operation: String, block: suspend () -> Unit) {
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

    private var loadRevision = 0

    private suspend fun reloadTierList(afterGame: Boolean = false) {
        val revision = ++loadRevision
        val owner = (accountRepository.current() as? Account.SignedIn)?.recordKey
        val hasVisibleList = board is TierDetailUiState.Success
        try {
            val list = repository.getTierListById(tierListId)
            if (changesInFlight > 0 || revision != loadRevision || owner != (accountRepository.current() as? Account.SignedIn)?.recordKey) return
            board = if (list != null) {
                dropSettledPublishError(list)
                if (list.publishedId != null) refreshPublishedStanding(list)
                readAwaitingApproval(list)
                TierDetailUiState.Success(list)
            } else {
                TierDetailUiState.NotFound
            }
            if (list != null) publication.loaded(list, afterGame)
            if (list != null) learnBase(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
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

/** What the person made, without the time the database stamped on it. */
private fun TierList.asEdited() = copy(editedAt = null)

/** Taking a list down fails in words of its own: "could not publish" would say the opposite of what was asked. */
internal fun publishErrorOf(failure: Throwable, public: Boolean): PublishError = when {
    failure is PublishRefused -> failure.error
    public -> PublishError.Unknown
    failure is IOException -> PublishError.Offline
    else -> PublishError.NotTakenDown
}

private const val DONE_SHOWN_MS = 2_000L

/** Boards whose base was asked for in this process: once is enough. */
private val asked: MutableSet<String> = ConcurrentHashMap.newKeySet()
