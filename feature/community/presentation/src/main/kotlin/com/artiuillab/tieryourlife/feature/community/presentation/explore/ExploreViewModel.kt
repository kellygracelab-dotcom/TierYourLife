package com.artiuillab.tieryourlife.feature.community.presentation.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.feature.community.domain.model.CommunityPage
import com.artiuillab.tieryourlife.feature.community.domain.model.FeedKeys
import com.artiuillab.tieryourlife.feature.community.domain.model.FeedSort
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportReason
import com.artiuillab.tieryourlife.feature.community.domain.model.Section
import com.artiuillab.tieryourlife.feature.community.domain.model.Topic
import com.artiuillab.tieryourlife.feature.community.domain.model.matchesSearch
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityClock
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityFeedCache
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityNetwork
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.repository.SectionCatalog
import com.artiuillab.tieryourlife.feature.community.presentation.components.OnFiled
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowAfterSignIn
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowRefusal
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowTarget
import com.artiuillab.tieryourlife.feature.community.presentation.follow.GuestFollows
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/** Explore (§2): the sections in the server's order, and the popular and the newest feed under them. */
data class ExploreUiState(
    /** What the tiles draw: approved sections only. */
    val sections: List<Section> = Section.BUILT_IN,
    /** The popular feed. */
    val feed: FeedPane = FeedPane(),
    /** Everything published, newest first: the New chip. */
    val newest: FeedPane = FeedPane(),
    /** People's fresh lists, first in Popular with a New badge: up to [FRESH_ON_TOP], as on the website; [feed] leaves them out. */
    val fresh: List<PublishedListSummary> = emptyList(),
    /** Popular's Featured, shown above New as on the website; [feed] is the rest of Popular. */
    val featured: List<PublishedListSummary> = emptyList(),
    /** Non-null while the search bar is up. */
    val query: String? = null,
    val results: SearchResults = SearchResults(),
    /** The biggest topics anywhere, shown by a search before anything is typed. */
    val popularTopics: List<Topic> = emptyList(),
    val nowMillis: Long = 0L,
)

@HiltViewModel
class ExploreViewModel @Inject constructor(
    private val community: CommunityRepository,
    private val cache: CommunityFeedCache,
    network: CommunityNetwork,
    preferences: AppPreferences,
    private val clock: CommunityClock,
    private val catalog: SectionCatalog,
    afterSignIn: FollowAfterSignIn,
) : ViewModel() {

    private val notes = Channel<CommunityNotice>(Channel.BUFFERED)

    private val menu = ListMenuActions(preferences, community, viewModelScope) { notes.send(it) }

    internal val feed = FeedLoader(FeedKeys.EXPLORE, viewModelScope, cache, clock, menu::isVisible) { after ->
        community.feed(sort = FeedSort.Popular, after = after)
    }

    internal val newest = FeedLoader(FeedKeys.EXPLORE_NEWEST, viewModelScope, cache, clock, menu::isVisible) { after ->
        community.feed(sort = FeedSort.Recent, after = after)
    }

    /** As the server sent it; [freshShown] is the part not hidden. */
    private var freshAnswer: List<PublishedListSummary> = emptyList()
    private val freshShown = MutableStateFlow<List<PublishedListSummary>>(emptyList())

    val picturesOnWifiOnly: () -> Boolean = preferences::picturesOnWifiOnly

    val search = ExploreSearch(community, viewModelScope, menu::isVisible) { typed ->
        catalog.directory.value.shown.any { it.matchesSearch(typed) }
    }

    val state: StateFlow<ExploreUiState> = combine(
        catalog.directory,
        combine(feed.pane, newest.pane, freshShown, ::Triple),
        search.query,
        search.results,
        search.popularTopics,
    ) { directory, (pane, newestPane, freshLists), q, found, topics ->
        val featured = pane.lists.filter { it.featured }
        val onTop = freshOnTop(freshLists, featured)
        ExploreUiState(
            sections = directory.shown,
            feed = pane.without(featured + onTop),
            newest = newestPane,
            fresh = onTop,
            featured = featured,
            query = q,
            results = found,
            popularTopics = topics,
            nowMillis = clock.nowMillis(),
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ExploreUiState())

    private val guest = GuestFollows(afterSignIn, viewModelScope)

    /** A guest's Follow opens the sign-in; signing in follows. */
    val signInRequests: Flow<Unit> = guest.signInRequests

    val notices: Flow<CommunityNotice> = merge(
        notes.receiveAsFlow(),
        merge(feed.notices, newest.notices).map { notice -> notice.toCommunityNotice() },
    )

    init {
        guest.afterSignIn({ it is FollowTarget.Section }) { setFollowing((it as FollowTarget.Section).id, true) }
        viewModelScope.launch {
            network.available.collect {
                feed.onNetworkBack()
                newest.onNetworkBack()
                if (freshAnswer.isEmpty()) loadFresh()
                if (!catalog.directory.value.counted) loadSections()
            }
        }
    }

    /**
     * Every arrival: the kept feed first, then the server, every time. The
     * fresh row is read from the phone before Popular is, so the two open
     * together rather than the row pushing the feed down a moment later.
     * With none kept yet (the first open after an update), Popular waits for
     * the server's row a little, in its skeleton (Danylo, 29.11: no flicker).
     */
    fun open() {
        viewModelScope.launch {
            val awaited = freshAnswer.isEmpty() && !showKeptFresh() && withTimeoutOrNull(FIRST_FRESH_WAIT_MS) { fetchFresh() } == true
            feed.open()
            if (!awaited) loadFresh()
        }
        loadSections()
    }

    private suspend fun showKeptFresh(): Boolean {
        val kept = cache.read(FeedKeys.EXPLORE_FRESH) ?: return false
        showFresh(kept.page.lists)
        return true
    }

    /** Popular pulled down: its feed and the row over it. */
    fun refreshPopular() {
        feed.pullToRefresh()
        loadFresh()
    }

    /** A failure keeps what was there: the row is a bonus, never a reason for an error. */
    private fun loadFresh() {
        viewModelScope.launch { fetchFresh() }
    }

    private suspend fun fetchFresh(): Boolean = community.fresh().onSuccess {
        showFresh(it)
        cache.write(FeedKeys.EXPLORE_FRESH, CommunityPage(it), clock.nowMillis())
    }.isSuccess

    private fun showFresh(lists: List<PublishedListSummary>) {
        freshAnswer = lists
        refilterFresh()
    }

    private fun refilterFresh() {
        freshShown.value = freshAnswer.filter(menu::isVisible)
    }

    /** The New chip, each time it is chosen: the kept feed first, then the server. */
    fun openNewest() = newest.open()

    /** At most every ten minutes: the catalog keeps the rest. */
    private fun loadSections() {
        viewModelScope.launch { catalog.refresh() }
    }

    fun follow(sectionId: String) {
        if (guest.mayFollow(FollowTarget.Section(sectionId))) setFollowing(sectionId, true)
    }

    fun unfollow(sectionId: String) = setFollowing(sectionId, false)

    private fun setFollowing(sectionId: String, now: Boolean) {
        viewModelScope.launch {
            catalog.setFollowing(sectionId, now).fold(
                onSuccess = { followed ->
                    notes.send(if (now) CommunityNotice.NowFollowing(followed, moved = followed != sectionId) else CommunityNotice.Unfollowed(sectionId))
                },
                onFailure = { notes.send(CommunityNotice.FollowFailed(FollowRefusal.of(now, it))) },
            )
        }
    }

    /** From the popular feed, or with [fromNewest] the New one: the note goes where the card was, and the other feed drops it too. */
    fun hideList(summary: PublishedListSummary, fromNewest: Boolean = false) {
        menu.hideList(loaderOf(fromNewest), summary)
        refreshHidden()
    }

    fun hideAuthor(authorUid: String, name: String) {
        menu.hideAuthor(listOf(feed, newest), authorUid, name)
        refreshHidden()
    }

    fun report(summary: PublishedListSummary, reason: ReportReason, note: String?, fromNewest: Boolean = false, onFiled: OnFiled = {}) {
        menu.report(loaderOf(fromNewest), summary, reason, note) { sent ->
            // Not sent, the list is shown again, wherever it stood.
            if (!sent) refreshHidden()
            onFiled(sent)
        }
        refreshHidden()
    }

    private fun loaderOf(newestFeed: Boolean) = if (newestFeed) newest else feed

    /** Come back from Settings, where hiding can be undone: what shows is filtered again. */
    fun refreshHidden() {
        feed.refilter()
        newest.refilter()
        refilterFresh()
        search.refilter()
    }
}

/** Fewer than this and the row stays away: a single card is not a row. */
internal const val FRESH_ON_TOP = 4

/** Longer, and Popular opens without the row; it comes in when it does. */
internal const val FIRST_FRESH_WAIT_MS = 3_000L

/**
 * New's row: the fresh lists that are not already in Featured above it, four of them. `?fresh=1` never says
 * featured, so Popular's Featured is what tells (QA A1, 17.12).
 */
internal fun freshOnTop(lists: List<PublishedListSummary>, featured: List<PublishedListSummary> = emptyList()): List<PublishedListSummary> {
    val above = featured.mapTo(HashSet()) { it.id }
    return lists.filterNot { it.id in above }.take(FRESH_ON_TOP)
}

/**
 * Popular under the fresh lists, those taken out of every page so none shows
 * twice. Only what is shown: the loader's pages and cursor stay the server's,
 * so Show more goes on where the server's last page ended.
 */
internal fun FeedPane.without(onTop: List<PublishedListSummary>): FeedPane {
    if (onTop.isEmpty()) return this
    val ids = onTop.mapTo(HashSet()) { it.id }
    return copy(lists = lists.filterNot { it.id in ids })
}

internal fun FeedNotice.toCommunityNotice(): CommunityNotice = when (this) {
    is FeedNotice.RefreshFailed -> CommunityNotice.RefreshFailed(showingFromMillis)
}
