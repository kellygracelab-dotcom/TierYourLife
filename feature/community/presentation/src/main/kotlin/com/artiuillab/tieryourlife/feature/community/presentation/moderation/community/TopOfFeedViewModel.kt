package com.artiuillab.tieryourlife.feature.community.presentation.moderation.community

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedLists
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedRefusal
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedRefused
import com.artiuillab.tieryourlife.feature.community.domain.model.FeedSort
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.StaffListRow
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityAdmin
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityClock
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.community.presentation.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The owner's top of the feed: a moderator is not shown it. */
sealed interface FeaturedPart {
    data object OwnerOnly : FeaturedPart
    data class Ready(val lists: FeaturedLists) : FeaturedPart
}

/** Top of feed, in the feed's order (BRIEF v2, section 2). */
sealed interface TopOfFeedState {
    data object Loading : TopOfFeedState
    data object Failed : TopOfFeedState
    data class Ready(
        val featured: FeaturedPart,
        /** New's row as people see it, up to four. */
        val fresh: List<PublishedListSummary>,
        val keptOut: List<StaffListRow>,
        /** Popular's first page under New, without the lists New shows. */
        val popular: List<PublishedListSummary>,
        val nowMillis: Long,
    ) : TopOfFeedState
}

@HiltViewModel
class TopOfFeedViewModel @Inject constructor(
    private val admin: CommunityAdmin,
    private val community: CommunityRepository,
    private val clock: CommunityClock,
) : ViewModel() {
    private val mutable = MutableStateFlow<TopOfFeedState>(TopOfFeedState.Loading)
    val state: StateFlow<TopOfFeedState> = mutable.asStateFlow()
    private var reading: Job? = null
    private var finding: Job? = null
    private val foundLists = MutableStateFlow<Found>(Found.Idle)

    /** «Add a list»: what the search or a pasted link found. */
    val found: StateFlow<Found> = foundLists.asStateFlow()

    internal val marking = AdminMarking(admin, viewModelScope, clock::nowMillis, changed = ::load)
    val news: Flow<AdminNews> = marking.news

    init {
        load()
    }

    fun load() {
        reading?.cancel()
        reading = viewModelScope.launch {
            val featured = async { admin.featured() }
            val fresh = async { community.fresh() }
            val popular = async { community.feed(sort = FeedSort.Popular) }
            val keptOut = async { admin.keptOut() }
            val onTop = fresh.await().getOrNull()?.take(FRESH_ROW)
            val page = popular.await().getOrNull()
            val top = featured.await()
            val ownerOnly = (top.exceptionOrNull() as? FeaturedRefused)?.why == FeaturedRefusal.OwnerOnly
            val topFailed = top.isFailure && !ownerOnly
            mutable.value = if (onTop == null || page == null || topFailed) {
                TopOfFeedState.Failed.takeIf { mutable.value !is TopOfFeedState.Ready } ?: mutable.value
            } else {
                val shownIds = onTop.mapTo(HashSet()) { it.id }
                TopOfFeedState.Ready(
                    featured = top.getOrNull()?.let(FeaturedPart::Ready) ?: FeaturedPart.OwnerOnly,
                    fresh = onTop,
                    keptOut = keptOut.await().getOrDefault(emptyList()),
                    popular = page.lists.filterNot { it.id in shownIds },
                    nowMillis = clock.nowMillis(),
                )
            }
        }
    }

    /** Remove from Featured, with Undo putting the choice back as it was. */
    fun unfeature(id: String, title: String) {
        val before = featuredNow() ?: return
        val kept = keptChoice(before, clock.nowMillis())
        save(kept.filterNot { it.first == id }, AdminNews(R.string.admin_news_unfeatured, title, undo = { save(kept, null) }))
    }

    /** A new end for a list on top; null is «No end». Said, with Undo putting the old end back. */
    fun featureUntil(id: String, title: String, until: Long?) {
        val before = featuredNow() ?: return
        val kept = keptChoice(before, clock.nowMillis())
        val undo = { save(kept, null) }
        val news = if (until == null) {
            AdminNews(R.string.admin_news_featured_no_end, title, undo)
        } else {
            AdminNews(R.string.admin_news_featured_until, title, undo, date = until)
        }
        save(kept.map { if (it.first == id) id to until else it }, news)
    }

    /** By title, or one list by its link (`…/l/{id}`), as the website's Add a list finds it. */
    fun find(text: String) {
        finding?.cancel()
        val asked = text.trim()
        if (asked.isEmpty()) {
            foundLists.value = Found.Idle
            return
        }
        foundLists.value = Found.Busy
        finding = viewModelScope.launch {
            val id = linkedListId(asked)
            val answer = if (id != null) community.open(id).map { listOf(it.summary) } else community.feed(query = asked).map { it.lists }
            foundLists.value = answer.fold({ Found.Lists(it) }, { Found.Failed })
        }
    }

    private fun featuredNow(): FeaturedLists? =
        ((mutable.value as? TopOfFeedState.Ready)?.featured as? FeaturedPart.Ready)?.lists

    private fun save(choice: List<Pair<String, Long?>>, done: AdminNews?) {
        viewModelScope.launch {
            val result = admin.saveFeatured(choice)
            result.onSuccess { saved ->
                mutable.update { (it as? TopOfFeedState.Ready)?.copy(featured = FeaturedPart.Ready(saved)) ?: it }
                done?.let(marking::tell)
            }
            result.onFailure { marking.tell(AdminNews(pinFailure(it))) }
            load()
        }
    }
}

/** As many as New shows on the first screen. */
internal const val FRESH_ROW = 4

sealed interface Found {
    data object Idle : Found
    data object Busy : Found
    data object Failed : Found
    data class Lists(val lists: List<PublishedListSummary>) : Found
}

private val LIST_LINK = Regex("/l/([A-Za-z0-9]{1,40})(?:[/?#]|$)")

/** The list a pasted link names, as the website reads it; null for anything else. */
internal fun linkedListId(text: String): String? = LIST_LINK.find(text.trim())?.groupValues?.get(1)
