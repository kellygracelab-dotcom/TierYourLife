package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.core.settings.ReviewMoments
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.core.theme.messages.UserMessages
import com.artiuillab.tieryourlife.core.theme.messages.guard
import com.artiuillab.tieryourlife.core.usage.Usage
import com.artiuillab.tieryourlife.core.usage.UsageStep
import com.artiuillab.tieryourlife.core.usage.boardMade
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.FollowState
import com.artiuillab.tieryourlife.feature.community.domain.model.ListGone
import com.artiuillab.tieryourlife.feature.community.domain.model.OpenedFrom
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.Ranking
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportReason
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportSubject
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.repository.OpenedLists
import com.artiuillab.tieryourlife.feature.community.domain.repository.PublishedNotes
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingDrafts
import com.artiuillab.tieryourlife.feature.community.domain.repository.UnsavedRankings
import com.artiuillab.tieryourlife.feature.community.presentation.components.ListMark
import com.artiuillab.tieryourlife.feature.community.presentation.components.OnFiled
import com.artiuillab.tieryourlife.feature.community.presentation.components.mark
import com.artiuillab.tieryourlife.feature.community.presentation.components.reportFailure
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowAfterSignIn
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowRefusal
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowTarget
import com.artiuillab.tieryourlife.feature.community.presentation.follow.GuestFollows
import com.artiuillab.tieryourlife.feature.community.presentation.list.components.PrivateRankingProgress
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.communityListRoute
import com.artiuillab.tieryourlife.feature.push.domain.PushAsks
import com.artiuillab.tieryourlife.feature.tier.board.ListFinishing
import com.artiuillab.tieryourlife.feature.tier.board.share.SavedDraft
import com.artiuillab.tieryourlife.feature.tier.domain.lists.withItemMoved
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListDisplayMode
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BoardSync
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

private const val POOL_TIER_ID = -1L

@HiltViewModel
class CommunityListViewModel @Inject constructor(
    private val community: CommunityRepository,
    private val tiers: TierRepository,
    private val preferences: AppPreferences,
    savedStateHandle: SavedStateHandle,
    private val accounts: AccountRepository,
    private val openedLists: OpenedLists,
    afterSignIn: FollowAfterSignIn,
    private val drafts: RankingDrafts,
    unsavedRankings: UnsavedRankings,
    boardSync: BoardSync,
    reviewMoments: ReviewMoments,
    private val usage: Usage,
    pushAsks: PushAsks,
    publishedNotes: PublishedNotes,
) : ViewModel() {

    private val route = savedStateHandle.communityListRoute()
    val publishedId = route.publishedId
    val resumesGame = route.resumeGame

    /** What the card showed, for the screen to draw while the list is on its way. */
    val preview: ListPreview? = route.preview()

    /** The first frame is the real page with blank cards when the card knew how the tiers fill. */
    private val _state = MutableStateFlow(
        preview?.firstFrame(publishedId, signedIn = accounts.current() is Account.SignedIn) ?: CommunityListUiState.Loading,
    )
    val state: StateFlow<CommunityListUiState> = _state.asStateFlow()

    private val messages = UserMessages()
    val userMessages: Flow<UserMessage> = messages.flow

    /** The readers' placings of this list: read on demand, chosen into the left half, this reader's own taken down. */
    internal val rankings = ListRankings(
        publishedId, community, _state, viewModelScope, messages,
        reread = { open(quietly = true) },
        visibilityChanged = { progress.publicVisibility(it) },
        accounts = accounts,
        mineReady = { progress.isCurrentOwner },
        withBoard = { send -> progress.withPublicBoard(send) },
        hiddenAuthors = { preferences.hiddenAuthorUids() },
    )

    /** Told once a ranking was shown, or that it takes signing in. */
    val rankingNotices: Flow<RankingNotice> = rankings.notices

    private val told = Channel<ListNotice>(Channel.BUFFERED)
    val listNotices: Flow<ListNotice> = told.receiveAsFlow()

    /** On their own list: the board behind it, opened in the page's place, and the list's taking down. */
    internal val ownList = OwnList(
        publishedId = publishedId,
        community = community,
        tiers = tiers,
        state = _state,
        scope = viewModelScope,
        messages = messages,
        tell = told::send,
        opensBoard = !route.fromBoard,
        forget = { openedLists.forget(publishedId) },
    )

    /** Mine put in place in one step, with Undo: from a move on Theirs, from Theirs again, or from scratch. */
    private val history = ReaderHistory(_state)
    internal val theirsStart = TheirsStart(_state, viewModelScope, told::send, history, untouched = { progress.untouched })
    internal val game = GameTurns(_state, history)

    /** When the board on screen was last changed by its author, as the server said. */
    private var shownUpdatedAt: Long? = null
    internal val progress: PrivateRankingProgress = PrivateRankingProgress(
        publishedId, _state, accounts, drafts, unsavedRankings, ::emptied,
        invalidateUndo = {
            history.clear()
            game.forget()
            theirsStart.forget()
        },
        tiers = tiers,
    )
    internal val personalBoard = PersonalBoardEditor(_state, history, viewModelScope, messages)

    internal val finishing = ListFinishing(reviewMoments, usage, viewModelScope, pushAsks::listFinished) {
        (_state.value as? CommunityListUiState.Success)?.mine
    }

    internal val thoughts = AuthorsThoughtsReader(publishedId, publishedNotes, _state, viewModelScope) { open(quietly = true) }

    private val timing = OpenTiming()

    /** Taps on Follow so far: an answer asked for before the latest one does not get to undo it. */
    private var followTaps = 0

    private val guest = GuestFollows(afterSignIn, viewModelScope)

    init {
        viewModelScope.launch {
            if (route.mine && ownList.openBoardIfHere()) return@launch
            open(quietly = false)
        }
        viewModelScope.launch { _state.collect(progress::keepUnsaved) }
        viewModelScope.launch { _state.collect { (it as? CommunityListUiState.Success)?.mine?.let(finishing::seen) } }
        viewModelScope.launch { guest.signInRequests.collect { told.send(ListNotice.SignInToFollow) } }
        viewModelScope.launch { boardSync.finished.collect { progress.copyMayHaveArrived() } }
        guest.afterSignIn({ it == authorTarget() }) { setFollowing(FollowState(following = true)) }
        viewModelScope.launch {
            accounts.account.collect { account ->
                rankings.accountChanged(account)
                if (account == Account.Unknown) return@collect
                val owner = (account as? Account.SignedIn)?.recordKey
                progress.ownerChanged(owner)
                _state.update { current ->
                    if (current is CommunityListUiState.Success) current.copy(signedIn = account is Account.SignedIn) else current
                }
                rankings.peek()
            }
        }
    }

    private fun loadFollowState(authorUid: String) {
        if (authorUid.isEmpty()) return
        val tapsBefore = followTaps
        viewModelScope.launch {
            val state = community.followState(authorUid)
                .onFailure { Timber.i(it, "Not showing whether this author is followed") }
                .getOrNull() ?: return@launch
            if (followTaps != tapsBefore) return@launch
            _state.update { current ->
                if (current is CommunityListUiState.Success) current.copy(follow = state) else current
            }
        }
    }

    private fun authorTarget(): FollowTarget? =
        (_state.value as? CommunityListUiState.Success)?.authorUid?.takeIf { it.isNotEmpty() }?.let(FollowTarget::Author)

    /** Shown before the server answers, put back, and said, if it refuses. */
    fun toggleFollow() {
        val current = _state.value as? CommunityListUiState.Success ?: return
        val was = current.follow ?: return
        val target = authorTarget() ?: return
        if (!was.following && !guest.mayFollow(target)) return
        setFollowing(FollowState(following = !was.following))
    }

    private fun setFollowing(now: FollowState) {
        val current = _state.value as? CommunityListUiState.Success ?: return
        val was = current.follow
        followTaps++
        _state.update { (it as CommunityListUiState.Success).copy(follow = now) }

        viewModelScope.launch {
            val result = if (now.following) {
                community.follow(current.authorUid)
            } else {
                community.unfollow(current.authorUid)
            }
            result.onFailure { error ->
                Timber.w(error, "Following an author failed")
                _state.update { state ->
                    if (state is CommunityListUiState.Success) state.copy(follow = was) else state
                }
                told.send(ListNotice.FollowRefused(FollowRefusal.of(now.following, error)))
            }
        }
    }

    fun load() {
        viewModelScope.launch { open(quietly = false) }
    }

    /**
     * The copy kept from the last visit is drawn first, when nothing real is
     * on screen yet, and the server is asked behind it. Quietly: no
     * placeholder in between. Whatever real page is on screen stays when the
     * server cannot be reached; a list that is gone is forgotten. Their own
     * list whose board is here is never drawn: the board opens instead.
     */
    private suspend fun open(quietly: Boolean) {
        if (!showKept()) return
        if (!quietly && _state.value !is CommunityListUiState.Success) _state.value = CommunityListUiState.Loading
        val tapsBefore = followTaps
        timing.phase("server") { community.open(publishedId, OpenedFrom.of(route.openedFrom)) }.fold(
            onSuccess = { answer ->
                openedLists.keep(answer)
                if (givesWayToBoard(answer)) return
                val loaded = timing.phase("own copy") { present(answer, fromServer = true, followTapped = followTaps != tapsBefore) }
                timing.shown()
                thoughts.read()
                rankings.peek()
                if (!loaded.own && !quietly) usage.step(UsageStep.OpenList)
                if (loaded.own) {
                    ownList.find()
                } else if (!loaded.editorial && answer.summary.viewerFollowsAuthor == null) {
                    loadFollowState(loaded.authorUid)
                }
            },
            onFailure = { error ->
                if (error is ListGone) {
                    openedLists.forget(publishedId)
                    progress.listGone()
                }
                val onScreen = _state.value as? CommunityListUiState.Success
                when {
                    error is ListGone -> _state.value = CommunityListUiState.Gone
                    onScreen == null || onScreen.arriving -> _state.value = CommunityListUiState.Error
                    else -> thoughts.read()
                }
            },
        )
    }

    /** The copy kept from the last visit, while nothing real is on screen; false when the board opened instead. */
    private suspend fun showKept(): Boolean {
        if ((_state.value as? CommunityListUiState.Success)?.arriving == false) return true
        val kept = openedLists.read(publishedId) ?: return true
        if (givesWayToBoard(kept)) return false
        timing.phase("kept copy") { present(kept, fromServer = false) }
        timing.shown()
        return true
    }

    private suspend fun givesWayToBoard(list: PublishedList): Boolean = list.summary.mine && ownList.openBoardIfHere()

    /**
     * The answer on screen. The same board as the one already there, by the
     * author's last change and by its cards, keeps everything the reader did
     * with it; only the counts and the lines about it change.
     */
    private suspend fun present(answer: PublishedList, fromServer: Boolean, followTapped: Boolean = false): CommunityListUiState.Success {
        val before = _state.value as? CommunityListUiState.Success
        val fresh = stateOf(answer, before, followTapped)
        val sameBoard = before != null &&
            progress.isCurrentOwner &&
            !before.arriving &&
            shownUpdatedAt == answer.summary.updatedAtMillis &&
            before.list == fresh.list
        rankings.opened(answer, fromServer, sameBoard)
        ownList.opened(answer)
        shownUpdatedAt = answer.summary.updatedAtMillis
        if (!sameBoard) {
            history.clear()
            game.forget()
            theirsStart.forget()
        }
        val continuing = if (sameBoard) fresh.keepingWhatTheReaderDid(before) else null
        val opened = progress.opened(answer, fresh, before, continuing)
        // Whether the author is followed may have been answered while this was being put together.
        return _state.updateAndGet { now ->
            val follow = (now as? CommunityListUiState.Success)?.follow
            if (follow != null && follow != before?.follow) opened.copy(follow = follow) else opened
        } as CommunityListUiState.Success
    }

    private fun stateOf(
        answer: PublishedList,
        before: CommunityListUiState.Success?,
        followTapped: Boolean,
    ): CommunityListUiState.Success {
        val own = answer.summary.mine
        val knowsTheirs = answer.arrangement.any { it != null }
        // What somebody came for: the list as its author ranked it. Their own is only ever that.
        val opensOn = if (!own && (!knowsTheirs || route.rankFirst)) Showing.Mine else Showing.Theirs
        return CommunityListUiState.Success(
            list = asTheAuthorLeftIt(answer),
            mine = emptied(answer),
            // A switch flipped while the blank cards were up stays flipped.
            showing = if (before?.arriving == true && knowsTheirs && !own) before.showing else opensOn,
            knowsTheirs = knowsTheirs,
            authorName = answer.summary.authorName,
            authorUid = answer.summary.authorUid,
            authorPhotoUrl = answer.summary.authorPhotoUrl,
            mark = markOf(answer.summary, OpenedFrom.of(route.openedFrom)),
            editorial = answer.summary.editorial,
            // A tap made while this answer was on its way is newer than it.
            follow = before?.follow.takeIf { followTapped }
                ?: answer.summary.viewerFollowsAuthor
                    ?.let { FollowState(following = it) }
                ?: before?.follow,
            rankingCount = answer.summary.rankingCount,
            basedOn = answer.summary.basedOn,
            source = answer.source?.takeIf { answer.summary.editorial },
            section = answer.summary.category,
            own = own,
            anonymous = answer.summary.anonymous,
            fromBoard = route.fromBoard,
            listId = publishedId,
            version = answer.summary.updatedAtMillis,
            signedIn = accounts.current() is Account.SignedIn,
            ownBoardId = before?.ownBoardId,
            trashedBoardId = before?.trashedBoardId,
            ownBoardLookedUp = before?.ownBoardLookedUp == true,
            translations = answer.translations,
            language = answer.language,
            thoughts = answer.thoughtsAfter(before?.thoughts),
            cover = answer.summary.coverImageUrl?.let { url -> answer.coverAttribution?.let { CoverCredit(url, it) } },
        )
    }

    /** Two boards kept side by side: your own work stays where you left it while you glance at the author's. */
    fun show(which: Showing) {
        _state.update { current ->
            if (current !is CommunityListUiState.Success) current else current.copy(showing = which)
        }
    }

    /** The private draft follows ordinary moves without publishing anything. */
    fun moveItem(itemId: Long, toTierId: Long, toPosition: Int) {
        val current = _state.value as? CommunityListUiState.Success ?: return
        if (current.own && !current.arriving) {
            told.trySend(ListNotice.MovesOnItsBoard)
            return
        }
        if (current.own || current.arriving || current.saving) return
        if (current.showing == Showing.Theirs) return theirsStart.move(current, itemId, toTierId, toPosition)
        val moved = current.mine.withItemMoved(itemId, toTierId, toPosition)
        finishing.moved(itemId, current.mine, moved)
        if (history.apply(moved) != null) theirsStart.forget()
    }

    /** A game's result on someone else's list, or the game's own undo of it. */
    fun putInMine(board: TierList, undone: Boolean = false) {
        theirsStart.forget()
        game.put(board, undone)
    }

    /**
     * The copy's id lands in the state; the screen then offers to open it rather than leaving on its own.
     * It becomes the reader's own board, so it keeps the words they read it in, [languageTag]'s.
     * Before the reader has a version, the placing on screen is the one saved;
     * after, always theirs (a template has only the reader's half).
     */
    fun saveToMyLists(languageTag: String = "") {
        val current = _state.value as? CommunityListUiState.Success ?: return
        if (current.own || current.arriving) return
        if (!current.needsPrivateSave) return
        val which = if (current.twoHalves && !current.unsaved) current.showing else Showing.Mine
        _state.update { if (it is CommunityListUiState.Success) it.copy(saving = true) else it }

        viewModelScope.launch {
            val owner = progress.ownerKey
            var newId: Long? = null
            val saved = messages.guard("Saving a community list") {
                newId = progress.saveCopy(which, languageTag)
            }
            if (progress.ownerKey != owner || !progress.isCurrentOwner) return@launch
            if ((_state.value as? CommunityListUiState.Success)?.version == current.version) {
                finishSaving(newId, saved, which)
                if (saved) history.clear()
            }
            if (saved && current.savedId == null) {
                usage.boardMade(ranked = current.mine.displayMode == TierListDisplayMode.FLAT_RANKED)
                // What the popular ordering counts. Its failure is not this
                // person's problem: they have their copy either way.
                community.noteTaken(publishedId)
                    .onFailure { Timber.i(it, "Not counting this list as taken") }
            }
        }
    }

    private fun finishSaving(id: Long?, saved: Boolean, which: Showing) {
        _state.update { now ->
            when {
                now !is CommunityListUiState.Success -> now
                saved -> now.copy(
                    saving = false, savedId = id, unsaved = false, pickedUp = false, gameStep = null,
                    // The author's placing kept as one's own is not what a link here was made from.
                    savedDraft = if (which == Showing.Mine) SavedDraft(now.draftId, (now.savedDraft?.time ?: 0) + 1) else now.savedDraft,
                    draftId = "",
                )
                else -> now.copy(saving = false)
            }
        }
    }

    fun showMyRanking() {
        val current = _state.value as? CommunityListUiState.Success ?: return
        // Nothing placed is nothing to show: saving the copy would mark the empty board arranged and send it.
        if (!current.canShowRanking) return
        rankings.showMine()
    }

    fun hide() {
        val current = _state.value as? CommunityListUiState.Success ?: return
        if (current.own) return
        preferences.hideList(publishedId, current.list.title)
        finishing.forget()
    }

    fun hideAuthor(authorUid: String, name: String) {
        preferences.hideAuthor(authorUid, name)
        finishing.forget()
        rankings.dropAuthor(authorUid)
    }

    /** Somebody's placing of this list: it goes to a person as it is, and nothing hides until the reader asks. */
    fun reportRanking(ranking: Ranking, reason: ReportReason, note: String?, onFiled: OnFiled = {}) {
        if (ranking.mine) return
        viewModelScope.launch {
            community.report(ReportSubject.RankingOf(publishedId, ranking.uid), reason, note).onSuccess { onFiled(true) }.onFailure {
                Timber.w(it, "Could not file the report about a ranking")
                messages.send(reportFailure(it))
                onFiled(false)
            }
        }
    }

    /** Off this reader's screen at once; whether it comes down for everyone is a person's decision. */
    fun report(reason: ReportReason, note: String?, onFiled: OnFiled = {}) {
        if ((_state.value as? CommunityListUiState.Success)?.own == true) return
        hide()
        viewModelScope.launch {
            community.report(publishedId, reason, note).onSuccess { onFiled(true) }.onFailure {
                Timber.w(it, "Could not file the report")
                // Shown again in the feed, so it can be reported again; hidden, it never could.
                preferences.unhideList(publishedId)
                messages.send(reportFailure(it))
                onFiled(false)
            }
        }
    }

    /** As the author left it. A card whose tier the snapshot does not know goes to the pool, beside the author's own unranked cards. */
    private fun asTheAuthorLeftIt(published: PublishedList): TierList {
        val where = published.arrangement
        val ranked = published.tiers.mapIndexed { index, tier ->
            tier.copy(items = published.items.filterIndexed { at, _ -> where.getOrNull(at) == index })
        }
        val unranked = published.items.filterIndexed { at, _ -> where.getOrNull(at) == null }
        return TierList(
            id = 0,
            title = published.summary.title,
            tiers = ranked + pool(unranked),
            authorName = published.summary.authorName,
        )
    }

    /** The same board with every card back in the pool, for ranking it yourself. */
    private fun emptied(published: PublishedList) = TierList(
        id = 0,
        title = published.summary.title,
        tiers = published.tiers.map { it.copy(items = emptyList()) } + pool(published.items),
        authorName = published.summary.authorName,
    )
}

/** The counts and lines of this answer, with the reader's own work and choices from [before]. */
private fun CommunityListUiState.Success.keepingWhatTheReaderDid(before: CommunityListUiState.Success) = copy(
    mine = before.mine,
    showing = before.showing,
    arranged = before.arranged,
    saving = before.saving,
    unsaved = before.unsaved,
    pickedUp = before.pickedUp,
    reader = before.reader,
    savedId = before.savedId,
    rankings = before.rankings,
    rankingsLoading = before.rankingsLoading,
    moreRankings = before.moreRankings,
    chosenRanking = before.chosenRanking,
    theirs = before.theirs,
    sendingRanking = before.sendingRanking,
    ownBusy = before.ownBusy,
    gameStep = before.gameStep,
    rankingShown = before.rankingShown,
    rankingAt = before.rankingAt,
    changes = before.changes,
    draftId = before.draftId,
    savedDraft = before.savedDraft,
)

/** The one tier a published list does not carry: where its unplaced cards wait. */
internal fun pool(items: List<TierItem>) = Tier(
    id = POOL_TIER_ID,
    label = "Unranked",
    colorLight = "#DAD7E0",
    colorDark = "#46464F",
    items = items,
    isPool = true,
)

/**
 * The mark the card wore where the list was opened, Featured over Staff pick over New, as on the website:
 * the page's own answer says Staff pick, and Featured only as the card did (QA A2, 17.12).
 */
internal fun markOf(list: PublishedListSummary, from: OpenedFrom?): ListMark? =
    list.copy(featured = list.featured || from == OpenedFrom.Featured).mark(fresh = from == OpenedFrom.New)
