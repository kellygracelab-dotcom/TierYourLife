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
import com.artiuillab.tieryourlife.feature.community.domain.model.SectionDirectory
import com.artiuillab.tieryourlife.feature.community.domain.model.Topic
import com.artiuillab.tieryourlife.feature.community.domain.model.matchesSearch
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityClock
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityFeedCache
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityNetwork
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.repository.FirstScreen
import com.artiuillab.tieryourlife.feature.community.domain.repository.FirstScreens
import com.artiuillab.tieryourlife.feature.community.domain.repository.SectionCatalog
import com.artiuillab.tieryourlife.feature.community.presentation.components.OnFiled
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowAfterSignIn
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowRefusal
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowTarget
import com.artiuillab.tieryourlife.feature.community.presentation.follow.GuestFollows
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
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
    /** Approved sections only, as last heard. */
    val sections: List<Section> = Section.BUILT_IN,
    /** What the tiles draw: [sections] in the places they took when this visit began. */
    val tiles: List<Section> = sections,
    /** False while the sections are the app's own nine and an answer is on its way. */
    val sectionsKnown: Boolean = true,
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
    private val first: FirstScreens,
    afterSignIn: FollowAfterSignIn,
) : ViewModel() {

    private val notes = Channel<CommunityNotice>(Channel.BUFFERED)

    private val menu = ListMenuActions(preferences, community, viewModelScope) { notes.send(it) }

    internal val feed = FeedLoader(FeedKeys.EXPLORE, viewModelScope, cache, clock, menu::isVisible) { after ->
        if (after == null) popularWithRow() else community.feed(sort = FeedSort.Popular, after = after)
    }

    internal val newest = FeedLoader(FeedKeys.EXPLORE_NEWEST, viewModelScope, cache, clock, menu::isVisible) { after ->
        community.feed(sort = FeedSort.Recent, after = after)
    }

    /** As the server sent it; [freshShown] is the part not hidden. */
    private var freshAnswer: List<PublishedListSummary> = emptyList()

    /** The row has been asked for and comes with Popular's first page: nobody else needs to ask. */
    private var rowComing = true

    private val steady = SteadySections()

    /** Counts the arrivals: each may draw the tiles anew. */
    private val visit = MutableStateFlow(0)
    private var opened = false

    /** The sections were asked for and the answer, or its failure, is in. */
    private val sectionsHeard = MutableStateFlow(false)
    private val freshShown = MutableStateFlow<List<PublishedListSummary>>(emptyList())

    val picturesOnWifiOnly: () -> Boolean = preferences::picturesOnWifiOnly

    val search = ExploreSearch(community, viewModelScope, menu::isVisible) { typed ->
        catalog.directory.value.shown.any { it.matchesSearch(typed) }
    }

    init {
        // Come before the tab was opened: it is there on the first frame, so before [state] takes its first value.
        first.ready?.let(::showFirst)
    }

    val state: StateFlow<ExploreUiState> = combine(
        combine(catalog.directory, sectionsHeard, visit, ::Triple),
        combine(feed.pane, newest.pane, freshShown, ::Triple),
        search.query,
        search.results,
        search.popularTopics,
    ) { sections, lists, q, found, topics ->
        drawn(sections, lists).copy(query = q, results = found, popularTopics = topics)
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        drawn(
            Triple(catalog.directory.value, sectionsHeard.value, visit.value),
            Triple(feed.pane.value, newest.pane.value, freshShown.value),
        ),
    )

    private fun drawn(
        sections: Triple<SectionDirectory, Boolean, Int>,
        lists: Triple<FeedPane, FeedPane, List<PublishedListSummary>>,
    ): ExploreUiState {
        val (directory, heard, visiting) = sections
        val (popular, newestPane, freshLists) = lists
        val featured = popular.lists.filter { it.featured }
        val onTop = freshOnTop(freshLists, featured)
        return ExploreUiState(
            sections = directory.shown,
            tiles = steady.arrange(directory.shown, visiting),
            sectionsKnown = heard || directory.counted || directory.sections != Section.BUILT_IN,
            feed = popular.without(featured + onTop),
            newest = newestPane,
            fresh = onTop,
            featured = featured,
            nowMillis = clock.nowMillis(),
        )
    }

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
                if (freshAnswer.isEmpty() && !rowComing) loadFresh()
                if (!catalog.directory.value.counted) loadSections()
            }
        }
    }

    /**
     * Every arrival: the kept feed first, then the server, every time. The
     * fresh row is read from the phone before Popular is, so the two open
     * together rather than the row pushing the feed down a moment later
     * (Danylo, 29.11: no flicker). A phone that kept nothing opens on the
     * site's first screen, or on the answer if that comes sooner.
     */
    fun open() {
        // The first arrival is the one the tiles were already drawn for.
        if (opened) visit.value++
        opened = true
        viewModelScope.launch {
            if (freshAnswer.isEmpty()) cache.read(FeedKeys.EXPLORE_FRESH)?.let { showFresh(it.page.lists) }
            feed.open()
            if (cache.read(FeedKeys.EXPLORE) == null) first.get()?.let(::showFirst)
        }
        loadSections()
    }

    private fun showFirst(screen: FirstScreen) {
        if (feed.pane.value.phase == FeedPhase.Ready) return
        if (freshAnswer.isEmpty()) showFresh(screen.fresh)
        feed.showFirst(screen.popular, screen.atMillis)
    }

    /** Both asked for at once, so a cold server is waited for once; a row not on screen yet is given a little longer than the page. */
    private suspend fun popularWithRow(): Result<CommunityPage> {
        rowComing = true
        val row = viewModelScope.async { community.fresh() }
        val page = community.feed(sort = FeedSort.Popular)
        val together = if (freshAnswer.isEmpty()) withTimeoutOrNull(ROW_AFTER_PAGE_MS) { row.await() } else null
        if (together != null) freshArrived(together) else viewModelScope.launch { freshArrived(row.await()) }
        return page
    }

    /** Popular pulled down: its feed and the row over it. */
    fun refreshPopular() = feed.pullToRefresh()

    /** A failure keeps what was there: the row is a bonus, never a reason for an error. */
    private fun loadFresh() {
        viewModelScope.launch { freshArrived(community.fresh()) }
    }

    private suspend fun freshArrived(answer: Result<List<PublishedListSummary>>) {
        rowComing = false
        answer.onSuccess {
            showFresh(it)
            cache.write(FeedKeys.EXPLORE_FRESH, CommunityPage(it), clock.nowMillis())
        }
    }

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
        viewModelScope.launch {
            catalog.refresh()
            sectionsHeard.value = true
        }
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

/** Longer after Popular's page, and it shows without the row; the row comes in when it does. */
internal const val ROW_AFTER_PAGE_MS = 1_000L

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
