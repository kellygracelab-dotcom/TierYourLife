package com.artiuillab.tieryourlife.feature.community.domain.repository

import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedLists
import com.artiuillab.tieryourlife.feature.community.domain.model.ListStatsDetail
import com.artiuillab.tieryourlife.feature.community.domain.model.ListStatsPage
import com.artiuillab.tieryourlife.feature.community.domain.model.MarksChange
import com.artiuillab.tieryourlife.feature.community.domain.model.StaffListRow
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsPeriod
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsQuery

/** The admin's Community tab (Proxy #264): the top of the feed, marks on lists, List stats. Staff only. */
interface CommunityAdmin {

    /** The owner's lists on top of the feed; a moderator is refused with OwnerOnly. */
    suspend fun featured(): Result<FeaturedLists>

    /** The whole choice, in order, each with its end (null for none); fails with FeaturedRefused. */
    suspend fun saveFeatured(entries: List<Pair<String, Long?>>): Result<FeaturedLists>

    /** Fails with MarksRefused when the server will not have it. */
    suspend fun setMarks(id: String, change: MarksChange): Result<StaffListRow>

    /** Lists out of New or off the home page, for the chips «Kept out of New». */
    suspend fun keptOut(): Result<List<StaffListRow>>

    suspend fun listStats(query: StatsQuery): Result<ListStatsPage>

    suspend fun listStatsOf(id: String, period: StatsPeriod): Result<ListStatsDetail>
}
