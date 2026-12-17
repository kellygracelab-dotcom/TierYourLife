package com.artiuillab.tieryourlife.feature.community.presentation.moderation.community

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.feature.community.domain.model.ListStatsDetail
import com.artiuillab.tieryourlife.feature.community.domain.model.ListStatsRow
import com.artiuillab.tieryourlife.feature.community.domain.model.Section
import com.artiuillab.tieryourlife.feature.community.domain.model.SectionStatus
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsMark
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsPeriod
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsQuery
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsSort
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsWho
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityAdmin
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityClock
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class Phase { Loading, Failed, Ready }

/** List stats (BRIEF v2, section 4): the summary, then the lists, one page at a time. */
data class ListStatsState(
    val query: StatsQuery = StatsQuery(),
    val phase: Phase = Phase.Loading,
    val summary: StatsSummary = StatsSummary(),
    val previous: StatsSummary? = null,
    val total: Int = 0,
    val rows: List<ListStatsRow> = emptyList(),
    val nextOffset: Int? = null,
    val loadingMore: Boolean = false,
    /** The list whose page is open, and what it showed while its days come. */
    val opened: ListStatsRow? = null,
    val detail: ListStatsDetail? = null,
    val detailFailed: Boolean = false,
    /** The approved sections, for the section filter. */
    val sections: List<Section> = emptyList(),
)

@HiltViewModel
class ListStatsViewModel @Inject constructor(
    private val admin: CommunityAdmin,
    private val community: CommunityRepository,
    clock: CommunityClock,
) : ViewModel() {
    private val mutable = MutableStateFlow(ListStatsState())
    val state: StateFlow<ListStatsState> = mutable.asStateFlow()
    private var reading: Job? = null

    internal val marking = AdminMarking(admin, viewModelScope, clock::nowMillis, changed = ::reload)
    val news: Flow<AdminNews> = marking.news

    init {
        reload()
        viewModelScope.launch {
            community.sections().onSuccess { all ->
                mutable.update { it.copy(sections = all.filter { section -> section.status == SectionStatus.Approved }) }
            }
        }
    }

    fun period(period: StatsPeriod) = ask(mutable.value.query.copy(period = period, offset = 0))

    fun who(who: StatsWho) = ask(mutable.value.query.copy(who = who, offset = 0))

    /** A section id, or null for all of them. */
    fun section(section: String?) = ask(mutable.value.query.copy(section = section, offset = 0))

    fun mark(mark: StatsMark?) = ask(mutable.value.query.copy(mark = mark, offset = 0))

    /** The same column again turns the order round; another starts from the most. */
    fun sort(sort: StatsSort) {
        val query = mutable.value.query
        ask(query.copy(sort = sort, descending = query.sort != sort || !query.descending, offset = 0))
    }

    fun reload() {
        ask(mutable.value.query.copy(offset = 0))
        mutable.value.opened?.let(::open)
    }

    fun more() {
        val state = mutable.value
        val next = state.nextOffset ?: return
        if (state.loadingMore || state.phase != Phase.Ready) return
        mutable.update { it.copy(loadingMore = true) }
        reading = viewModelScope.launch {
            val page = admin.listStats(state.query.copy(offset = next))
            mutable.update { now ->
                page.fold(
                    onSuccess = { now.copy(rows = now.rows + it.rows, nextOffset = it.nextOffset, loadingMore = false) },
                    onFailure = { now.copy(loadingMore = false) },
                )
            }
        }
    }

    fun open(row: ListStatsRow) {
        mutable.update { it.copy(opened = row, detail = it.detail?.takeIf { shown -> shown.row.id == row.row.id }, detailFailed = false) }
        viewModelScope.launch {
            val detail = admin.listStatsOf(row.row.id, mutable.value.query.period)
            mutable.update { now ->
                if (now.opened?.row?.id != row.row.id) now else now.copy(detail = detail.getOrNull(), detailFailed = detail.isFailure)
            }
        }
    }

    fun close() = mutable.update { it.copy(opened = null, detail = null, detailFailed = false) }

    private fun ask(query: StatsQuery) {
        reading?.cancel()
        mutable.update { it.copy(query = query, phase = if (it.phase == Phase.Ready) Phase.Ready else Phase.Loading, loadingMore = false) }
        reading = viewModelScope.launch {
            val page = admin.listStats(query)
            mutable.update { now ->
                page.fold(
                    onSuccess = {
                        now.copy(
                            phase = Phase.Ready,
                            summary = it.summary,
                            previous = it.previous,
                            total = it.total,
                            rows = it.rows,
                            nextOffset = it.nextOffset,
                        )
                    },
                    // Never the last answer under the new chips: it would read as this period's.
                    onFailure = { now.copy(phase = Phase.Failed) },
                )
            }
        }
    }
}
