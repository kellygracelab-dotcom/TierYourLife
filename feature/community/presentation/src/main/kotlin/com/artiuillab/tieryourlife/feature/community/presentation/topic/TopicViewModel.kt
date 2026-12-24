package com.artiuillab.tieryourlife.feature.community.presentation.topic

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.core.theme.messages.UserMessages
import com.artiuillab.tieryourlife.feature.community.domain.model.AppUnverified
import com.artiuillab.tieryourlife.feature.community.domain.model.FeedFreshness
import com.artiuillab.tieryourlife.feature.community.domain.model.FeedSort
import com.artiuillab.tieryourlife.feature.community.domain.model.PageGone
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportReason
import com.artiuillab.tieryourlife.feature.community.domain.model.TopicStatus
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityClock
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityNetwork
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.community.presentation.components.OnFiled
import com.artiuillab.tieryourlife.feature.community.presentation.components.reportFailure
import com.artiuillab.tieryourlife.feature.community.presentation.explore.ExploreSearch
import com.artiuillab.tieryourlife.feature.community.presentation.explore.SearchScope
import com.artiuillab.tieryourlife.feature.community.presentation.explore.hides
import com.artiuillab.tieryourlife.feature.community.presentation.feed.CommunityFeed
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowAfterSignIn
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowRefusal
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowTarget
import com.artiuillab.tieryourlife.feature.community.presentation.follow.GuestFollows
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.topicRoute
import dagger.hilt.android.lifecycle.HiltViewModel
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
import javax.inject.Inject

@HiltViewModel
class TopicViewModel @Inject constructor(
    private val community: CommunityRepository,
    private val preferences: AppPreferences,
    afterSignIn: FollowAfterSignIn,
    savedStateHandle: SavedStateHandle,
    network: CommunityNetwork,
    private val clock: CommunityClock,
) : ViewModel() {

    private val route = savedStateHandle.topicRoute()

    private val messages = UserMessages()
    val userMessages: Flow<UserMessage> = messages.flow

    private val refusals = Channel<FollowRefusal>(Channel.BUFFERED)
    val followRefusals: Flow<FollowRefusal> = refusals.receiveAsFlow()

    private val target = FollowTarget.Topic(route.topicId)
    private val guest = GuestFollows(afterSignIn, viewModelScope)

    /** A guest's Follow opens the sign-in; signing in follows. */
    val signInRequests: Flow<Unit> = guest.signInRequests

    private val _state = MutableStateFlow(
        TopicUiState(name = route.name.orEmpty(), section = route.section, picture = route.picture, pictureFocus = route.focus),
    )
    val state: StateFlow<TopicUiState> = _state.asStateFlow()

    /** Opens on this topic's lists; its chip widens it to everything. */
    val search = ExploreSearch(community, viewModelScope, visible = { !preferences.hides(it) }) { false }

    fun enterSearch() = search.enter(SearchScope.Topic(route.topicId))

    private var cursor: String? = null
    private var loadJob: Job? = null
    private var moreJob: Job? = null
    private var moreFailedAt: Long? = null

    init {
        loadTopic()
        load()
        guest.afterSignIn({ it == target }) { setFollowing(true) }
        viewModelScope.launch { network.available.collect { if (moreFailed()) retryMore() } }
    }

    private fun moreFailed() = (_state.value.feed as? CommunityFeed.Ready)?.moreFailed == true

    private fun loadTopic() {
        viewModelScope.launch {
            community.topic(route.topicId).fold(
                onSuccess = { topic ->
                    _state.update {
                        it.copy(
                            topic = topic,
                            name = topic.name,
                            section = topic.section,
                            picture = topic.pictureUrl ?: it.picture,
                            pictureFocus = if (topic.pictureUrl != null) topic.pictureFocus else it.pictureFocus,
                            headerFailed = false,
                        )
                    }
                },
                onFailure = { error ->
                    Timber.w(error, "Reading a topic failed")
                    _state.update { it.copy(headerFailed = true) }
                },
            )
        }
    }

    fun load() {
        loadJob?.cancel()
        moreJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(feed = CommunityFeed.Loading) }
            val feed = community.feed(topic = route.topicId, sort = _state.value.sort).fold(
                onSuccess = { page ->
                    cursor = page.nextCursor
                    CommunityFeed.Ready(
                        lists = page.lists.filterNot(preferences::hides).distinctBy { it.id },
                        canLoadMore = page.nextCursor != null,
                    )
                },
                onFailure = { error ->
                    Timber.w(error, "Loading a topic's lists failed")
                    cursor = null
                    if (error is AppUnverified) CommunityFeed.Unverified else CommunityFeed.Failed
                },
            )
            _state.update { it.copy(feed = feed) }
        }
    }

    /** Near the end of what is shown; after a failure, only once ten seconds have passed. */
    fun loadMore() {
        if (!moreFailed() || FeedFreshness.mayRetry(moreFailedAt, clock.nowMillis())) fetchMore()
    }

    /** The foot's Try again. */
    fun retryMore() = fetchMore()

    private fun fetchMore() {
        val shown = _state.value.feed as? CommunityFeed.Ready ?: return
        val after = cursor ?: return
        if (shown.loadingMore) return
        _state.update { it.copy(feed = shown.copy(loadingMore = true, moreFailed = false)) }
        moreJob = viewModelScope.launch {
            community.feed(topic = route.topicId, sort = _state.value.sort, after = after).fold(
                onSuccess = { page ->
                    cursor = page.nextCursor
                    _state.update { current ->
                        val now = current.feed as? CommunityFeed.Ready ?: return@update current
                        current.copy(
                            feed = now.copy(
                                lists = (now.lists + page.lists.filterNot(preferences::hides)).distinctBy { it.id },
                                canLoadMore = page.nextCursor != null,
                                loadingMore = false,
                            ),
                        )
                    }
                },
                onFailure = { error ->
                    Timber.w(error, "Loading another page of a topic failed")
                    moreFailedAt = clock.nowMillis()
                    _state.update { current ->
                        val now = current.feed as? CommunityFeed.Ready ?: return@update current
                        current.copy(feed = now.copy(loadingMore = false, moreFailed = error !is PageGone))
                    }
                    // Asking again from that cursor would only be refused again.
                    if (error is PageGone) load()
                },
            )
        }
    }

    fun selectSort(sort: FeedSort) {
        if (_state.value.sort == sort) return
        _state.update { it.copy(sort = sort) }
        load()
    }

    /** Answers before the server does, and goes back, saying so, if the request fails. */
    fun toggleFollow() {
        val was = _state.value.topic ?: return
        if (was.status != TopicStatus.Approved) return
        if (!was.following && !guest.mayFollow(target)) return
        setFollowing(!was.following)
    }

    private fun setFollowing(now: Boolean) {
        val was = _state.value.topic
        _state.update { it.copy(topic = was?.copy(following = now)) }
        viewModelScope.launch {
            val result = if (now) community.followTopic(route.topicId) else community.unfollowTopic(route.topicId)
            result.onFailure { error ->
                Timber.w(error, "Following a topic failed")
                _state.update { it.copy(topic = was) }
                refusals.send(FollowRefusal.of(now, error))
            }
        }
    }

    /** A reader's word that the list does not belong here; a moderator moves it, nothing hides. */
    fun notThisTopic(summary: PublishedListSummary) {
        viewModelScope.launch {
            community.report(summary.id, ReportReason.WrongCategory, null).onFailure { error ->
                Timber.w(error, "Reporting a list as out of place failed")
                messages.send(reportFailure(error))
            }
        }
    }

    fun hideList(summary: PublishedListSummary) {
        preferences.hideList(summary.id, summary.title)
        search.refilter()
        _state.update { current ->
            val now = current.feed as? CommunityFeed.Ready ?: return@update current
            current.copy(feed = now.copy(lists = now.lists.filterNot { it.id == summary.id }))
        }
    }

    /** Everything from this person goes from the topic's lists now, and stays gone when it opens again. */
    fun hideAuthor(authorUid: String, name: String) {
        preferences.hideAuthor(authorUid, name)
        search.refilter()
        _state.update { current ->
            val now = current.feed as? CommunityFeed.Ready ?: return@update current
            current.copy(feed = now.copy(lists = now.lists.filterNot(preferences::hides)))
        }
    }

    fun report(summary: PublishedListSummary, reason: ReportReason, note: String?, onFiled: OnFiled = {}) {
        hideList(summary)
        viewModelScope.launch {
            community.report(summary.id, reason, note).onSuccess { onFiled(true) }.onFailure { error ->
                Timber.w(error, "Could not file the report")
                preferences.unhideList(summary.id)
                search.refilter()
                messages.send(reportFailure(error))
                onFiled(false)
            }
        }
    }
}
