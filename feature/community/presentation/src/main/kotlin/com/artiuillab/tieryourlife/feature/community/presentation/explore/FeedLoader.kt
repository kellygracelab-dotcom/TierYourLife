package com.artiuillab.tieryourlife.feature.community.presentation.explore

import com.artiuillab.tieryourlife.feature.community.domain.model.AppUnverified
import com.artiuillab.tieryourlife.feature.community.domain.model.CommunityPage
import com.artiuillab.tieryourlife.feature.community.domain.model.FeedFreshness
import com.artiuillab.tieryourlife.feature.community.domain.model.PageGone
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityClock
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityFeedCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import java.io.IOException

/** Whether there is anything to show: skeletons, lists, or the block that says why not. */
enum class FeedPhase { Loading, Ready, Failed }

/** One feed as the screen draws it (docs/design-spec-community-explore.md §13). */
data class FeedPane(
    val lists: List<PublishedListSummary> = emptyList(),
    val phase: FeedPhase = FeedPhase.Loading,
    val canLoadMore: Boolean = false,
    val loadingMore: Boolean = false,
    /** The next page failed: the foot of the feed says so with Try again; scrolling to it again asks at most once in ten seconds. */
    val moreFailed: Boolean = false,
    /** The pull-to-refresh indicator: the only spinner, and only when the person pulled. */
    val refreshing: Boolean = false,
    /** Retry was pressed and is being answered; the button waits, without a spinner. */
    val retrying: Boolean = false,
    /** Newer lists came while the person was scrolled down: held, with the New lists pill. */
    val newListsWaiting: Boolean = false,
    /** When what is on screen was fetched, while the offline strip should say so; null when it should not show. */
    val offlineSinceMillis: Long? = null,
    /** A following feed from somebody who follows nothing at all. */
    val followingNobody: Boolean = false,
    /** Put away in this sitting, id to whether it was reported: a quiet note where the card was. */
    val justHidden: Map<String, Boolean> = emptyMap(),
    /** The proxy would not vouch for this installation: not the connection, so the block says so. */
    val unverified: Boolean = false,
    /** The last failure was the service's, not the connection's (Codex BU07): the words do not send the person to their Wi-Fi. */
    val serverDown: Boolean = false,
)

sealed interface FeedNotice {
    /** A pull that failed: what is on screen stays, and says how old it is. */
    data class RefreshFailed(val showingFromMillis: Long) : FeedNotice
}

/**
 * A feed opened from what the phone kept and refreshed by the rules of §13:
 * the kept page shows at once, the server is asked on every arrival, an answer that lands while the person is scrolled down is
 * held behind the New lists pill, and a failure leaves what is on screen with
 * at most a strip saying how old it is.
 */
class FeedLoader(
    private val key: String,
    private val scope: CoroutineScope,
    private val cache: CommunityFeedCache,
    private val clock: CommunityClock,
    private val visible: (PublishedListSummary) -> Boolean = { true },
    private val fetch: suspend (after: String?) -> Result<CommunityPage>,
) {
    private val _pane = MutableStateFlow(FeedPane())
    val pane: StateFlow<FeedPane> = _pane.asStateFlow()

    private val _notices = Channel<FeedNotice>(Channel.BUFFERED)
    val notices: Flow<FeedNotice> = _notices.receiveAsFlow()

    private var shown: List<PublishedListSummary> = emptyList()

    /** The ids in [shown], kept as pages come so a new page is checked against them without walking the rest (Codex AD31). */
    private val known = HashSet<String>()
    private var cursor: String? = null
    private var fetchedAt: Long? = null
    private var held: Pair<CommunityPage, Long>? = null
    private var scrolledDown = false
    private var lastAttemptFailed = false
    private var lastAutomaticRetry: Long? = null
    private var readKept = false
    private var refreshJob: Job? = null
    private var moreJob: Job? = null
    private var moreFailedAt: Long? = null
    private var readFor: String? = cache.reader()

    /** What is on screen is the kept page, not yet answered by the server: there may well be more after it. */
    private var keptOnly = false

    /** The person reached the foot of a kept page: the next lists come with the server's first page. */
    private var moreWanted = false

    /**
     * On every arrival: the kept page first, then the server, every time.
     * Somebody else signed in meanwhile starts from nothing: what is on
     * screen was the last person's.
     */
    fun open() {
        val reader = cache.reader()
        val before = readFor
        readFor = reader
        // A first launch turns nobody into a guest under the feed: what shows is nobody's, and it stays.
        if (before != null && reader != before) {
            readKept = false
            refreshJob?.cancel()
            moreJob?.cancel()
            keptOnly = false
            moreWanted = false
            shown = emptyList()
            known.clear()
            cursor = null
            fetchedAt = null
            held = null
            _pane.value = FeedPane()
        }
        scope.launch {
            if (!readKept) {
                readKept = true
                cache.read(key)?.let { kept -> show(kept.page, kept.fetchedAtMillis, answered = false) }
            }
            refresh(pulled = false)
        }
    }

    /** The first screen, for a phone with nothing kept: anything already shown is newer or this person's own. */
    fun showFirst(page: CommunityPage, atMillis: Long) {
        if (_pane.value.phase != FeedPhase.Ready) show(page, atMillis, answered = false)
    }

    fun pullToRefresh() = refresh(pulled = true)

    /** Asked again from nothing: what it is made of changed (a first follow), so the old page is wrong, and skeletons stand in. */
    fun reload() {
        refreshJob?.cancel()
        keptOnly = false
        moreWanted = false
        shown = emptyList()
        known.clear()
        fetchedAt = null
        held = null
        _pane.value = FeedPane()
        refresh(pulled = false)
    }

    /** The strip's or the error block's button. */
    fun retry() {
        if (_pane.value.retrying) return
        _pane.update { it.copy(retrying = true) }
        refresh(pulled = false)
    }

    /** The network came back: a feed that failed tries again on its own, at most once every ten seconds. */
    fun onNetworkBack() {
        if (_pane.value.moreFailed) retryMore()
        if (!lastAttemptFailed && _pane.value.phase != FeedPhase.Failed) return
        val now = clock.nowMillis()
        if (!FeedFreshness.mayRetry(lastAutomaticRetry, now)) return
        lastAutomaticRetry = now
        refresh(pulled = false)
    }

    /** Back at the top, a held answer applies by itself; away from it, the next answer waits. */
    fun onScrolledDown(down: Boolean) {
        scrolledDown = down
        if (!down) applyHeld()
    }

    /** The pill: the held answer, with the feed back at the top. */
    fun applyHeld() {
        val (page, at) = held ?: return
        show(page, at)
    }

    /** Near the end of what is shown; after a failure, only once ten seconds have passed. */
    fun loadMore() {
        if (!_pane.value.moreFailed || FeedFreshness.mayRetry(moreFailedAt, clock.nowMillis())) fetchMore()
    }

    /** The foot's Try again. */
    fun retryMore() = fetchMore()

    private fun fetchMore() {
        val pane = _pane.value
        val after = cursor ?: return awaitFirstPage()
        // A request still out while the foot no longer says so is one a first page made moot: it gives way rather than block Try again.
        if (pane.phase != FeedPhase.Ready || pane.loadingMore && moreJob?.isActive == true) return
        moreJob?.cancel()
        _pane.update { it.copy(loadingMore = true, moreFailed = false) }
        moreJob = scope.launch {
            fetch(after).fold(
                onSuccess = { page ->
                    cursor = page.nextCursor
                    // Only the new page is checked and filtered; what is on screen stays as it is, a note where a card went included.
                    val fresh = page.lists.filter { known.add(it.id) }
                    shown = shown + fresh
                    _pane.update {
                        it.copy(lists = it.lists + fresh.filter(visible), canLoadMore = cursor != null, loadingMore = false)
                    }
                },
                onFailure = { error ->
                    Timber.w(error, "Loading another page of %s failed", key)
                    moreFailedAt = clock.nowMillis()
                    _pane.update { it.copy(loadingMore = false, moreFailed = error !is PageGone) }
                    if (error is PageGone) startOver()
                },
            )
        }
    }

    /**
     * The foot of a page with no cursor: the server's answer that waits behind the pill goes on below what is shown;
     * a kept page not yet answered shows the next lists coming and asks for that answer (Danylo 19.12: the feed
     * said it ended, then more came).
     */
    private fun awaitFirstPage() {
        if (held != null) return takeHeldBelow()
        if (!keptOnly || _pane.value.phase != FeedPhase.Ready) return
        moreWanted = true
        _pane.update { it.copy(loadingMore = true, moreFailed = false) }
        refresh(pulled = false)
    }

    /** The person is at the foot, so nothing they read moves: of the waiting answer only what is new comes, under it, with its cursor. */
    private fun takeHeldBelow() {
        val (page, at) = held ?: return
        held = null
        moreWanted = false
        cursor = page.nextCursor
        fetchedAt = at
        val fresh = page.lists.filter { known.add(it.id) }
        shown = shown + fresh
        _pane.update {
            it.copy(lists = it.lists + fresh.filter(visible), canLoadMore = cursor != null, loadingMore = false, newListsWaiting = false)
        }
    }

    /** Asking again from that cursor would only be refused again: the first page replaces what is on screen. */
    private fun startOver() {
        cursor = null
        refreshJob?.cancel()
        refresh(pulled = true)
    }

    /** What is hidden changed: the lists on screen are filtered again, with the note where a card went. */
    fun refilter(justHidden: Map<String, Boolean> = _pane.value.justHidden) {
        _pane.update { it.copy(lists = shown.filter { summary -> visible(summary) || summary.id in justHidden }, justHidden = justHidden) }
    }

    private fun refresh(pulled: Boolean) {
        if (refreshJob?.isActive == true) {
            if (pulled) _pane.update { it.copy(refreshing = true) }
            return
        }
        if (pulled) _pane.update { it.copy(refreshing = true) }
        refreshJob = scope.launch {
            val result = fetch(null)
            val now = clock.nowMillis()
            result.fold(
                onSuccess = { page -> arrived(page, now, pulled) },
                onFailure = { error -> failed(error, now, pulled) },
            )
        }
    }

    private suspend fun arrived(page: CommunityPage, now: Long, pulled: Boolean) {
        lastAttemptFailed = false
        keptOnly = false
        cache.write(key, page, now)
        val different = page.lists.map { it.id } != shown.map { it.id }
        if (holds(pulled, different)) {
            held = page to now
            fetchedAt = now
            _pane.update { it.copy(newListsWaiting = true, refreshing = false, retrying = false, offlineSinceMillis = null) }
            if (moreWanted) takeHeldBelow()
        } else {
            val wanted = moreWanted
            show(page, now)
            if (wanted) fetchMore()
        }
    }

    /** An answer waits behind the pill only when somebody is reading further down and it would change what they read. */
    private fun holds(pulled: Boolean, different: Boolean): Boolean = scrolledDown && !pulled && different && shown.isNotEmpty()

    private suspend fun failed(error: Throwable, now: Long, pulled: Boolean) {
        // A refused App Check token is told apart from a lost connection, in plain words: "check your connection" would send the person the wrong way.
        Timber.w(error, "Loading %s failed", key)
        lastAttemptFailed = true
        val wanted = moreWanted
        moreWanted = false
        if (wanted) moreFailedAt = now
        val keptAt = fetchedAt
        val serverDown = error !is AppUnverified && !error.isConnectionLost()
        if (keptAt == null) {
            _pane.update {
                it.copy(phase = FeedPhase.Failed, refreshing = false, retrying = false, unverified = error is AppUnverified, serverDown = serverDown)
            }
            return
        }
        _pane.update {
            it.copy(
                refreshing = false,
                retrying = false,
                loadingMore = it.loadingMore && !wanted,
                moreFailed = it.moreFailed || wanted,
                serverDown = serverDown,
                offlineSinceMillis = if (pulled) it.offlineSinceMillis else keptAt.takeIf { at -> FeedFreshness.showsOfflineStrip(true, at, now) },
            )
        }
        if (pulled) _notices.send(FeedNotice.RefreshFailed(keptAt))
    }

    private fun show(page: CommunityPage, at: Long, answered: Boolean = true) {
        // The next page from the old cursor would land under a first page it does not follow.
        moreJob?.cancel()
        keptOnly = !answered
        moreWanted = false
        shown = page.lists
        known.clear()
        shown.mapTo(known) { it.id }
        cursor = page.nextCursor
        fetchedAt = at
        held = null
        _pane.update {
            it.copy(
                lists = shown.filter(visible),
                phase = FeedPhase.Ready,
                unverified = false,
                serverDown = false,
                canLoadMore = cursor != null || keptOnly,
                loadingMore = false,
                moreFailed = false,
                refreshing = false,
                retrying = false,
                newListsWaiting = false,
                offlineSinceMillis = null,
                followingNobody = page.followingNobody,
                justHidden = emptyMap(),
            )
        }
    }
}

/** No answer came: the request never reached the service, or its reply never came back. */
internal fun Throwable.isConnectionLost(): Boolean = this is IOException
