package com.artiuillab.tieryourlife.feature.community.domain

import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedEntry
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedLists
import com.artiuillab.tieryourlife.feature.community.domain.model.ListFigures
import com.artiuillab.tieryourlife.feature.community.domain.model.ListStatsDetail
import com.artiuillab.tieryourlife.feature.community.domain.model.ListStatsPage
import com.artiuillab.tieryourlife.feature.community.domain.model.MarksChange
import com.artiuillab.tieryourlife.feature.community.domain.model.StaffListRow
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsPeriod
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsQuery
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsSummary
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityAdmin

/**
 * The owner's Community tab with nothing on top and no lists counted. Saves
 * and marks are taken and kept, so a test can say what was sent.
 */
open class FakeCommunityAdmin(
    var top: FeaturedLists = FeaturedLists(max = 3, entries = emptyList()),
    var page: ListStatsPage = ListStatsPage(StatsSummary(), null, 0, emptyList(), null),
    var kept: List<StaffListRow> = emptyList(),
) : CommunityAdmin {
    val saves = mutableListOf<List<Pair<String, Long?>>>()
    val marks = mutableListOf<Pair<String, MarksChange>>()
    val queries = mutableListOf<StatsQuery>()

    override suspend fun featured(): Result<FeaturedLists> = Result.success(top)

    override suspend fun saveFeatured(entries: List<Pair<String, Long?>>): Result<FeaturedLists> {
        saves += entries
        top = FeaturedLists(top.max, entries.map { (id, until) -> FeaturedEntry(id, until) })
        return Result.success(top)
    }

    override suspend fun setMarks(id: String, change: MarksChange): Result<StaffListRow> {
        marks += id to change
        return Result.success(StaffListRow(id, id))
    }

    override suspend fun keptOut(): Result<List<StaffListRow>> = Result.success(kept)

    override suspend fun listStats(query: StatsQuery): Result<ListStatsPage> {
        queries += query
        return Result.success(page)
    }

    override suspend fun listStatsOf(id: String, period: StatsPeriod): Result<ListStatsDetail> =
        Result.success(ListStatsDetail(StaffListRow(id, id), ListFigures(), emptyList()))
}
