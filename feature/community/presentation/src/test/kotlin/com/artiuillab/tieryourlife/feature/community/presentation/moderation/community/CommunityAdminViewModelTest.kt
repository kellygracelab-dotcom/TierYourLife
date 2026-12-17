package com.artiuillab.tieryourlife.feature.community.presentation.moderation.community

import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityAdmin
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.CommunityPage
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedEntry
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedLists
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedRefusal
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedRefused
import com.artiuillab.tieryourlife.feature.community.domain.model.FeedSort
import com.artiuillab.tieryourlife.feature.community.domain.model.ListFigures
import com.artiuillab.tieryourlife.feature.community.domain.model.ListMarks
import com.artiuillab.tieryourlife.feature.community.domain.model.ListStatsPage
import com.artiuillab.tieryourlife.feature.community.domain.model.ListStatsRow
import com.artiuillab.tieryourlife.feature.community.domain.model.MarksChange
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.StaffListRow
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsMark
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsPeriod
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsQuery
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsSort
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsWho
import com.artiuillab.tieryourlife.feature.community.presentation.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CommunityAdminViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val now = 1_000_000L
    private fun list(id: String) = PublishedListSummary(id, id, "u-$id", "Ann", category = "other", itemCount = 3, updatedAtMillis = 1)

    private val community = object : FakeCommunityRepository() {
        val asked = mutableListOf<String?>()
        override suspend fun fresh() = Result.success(listOf(list("n1"), list("n2")))
        override suspend fun feed(
            category: String?,
            query: String?,
            author: String?,
            after: String?,
            sort: FeedSort,
            following: Boolean,
            topic: String?,
        ): Result<CommunityPage> {
            asked += query
            return Result.success(CommunityPage(listOf(list("n1"), list("p1"), list("p2"))))
        }
        override suspend fun open(id: String) = Result.success(PublishedList(list(id), emptyList(), emptyList()))
    }

    @Test
    fun topOfFeedShowsTheOwnersTop_NewAndPopularWithoutWhatNewShows() = runBlocking<Unit> {
        val admin = FakeCommunityAdmin(
            top = FeaturedLists(3, listOf(FeaturedEntry("f", now + 10))),
            kept = listOf(StaffListRow("k", "Beer", marks = ListMarks(offNew = true))),
        )
        val vm = TopOfFeedViewModel(admin, community) { now }

        val ready = vm.state.firstWithin { it is TopOfFeedState.Ready } as TopOfFeedState.Ready

        assertEquals(listOf("f"), (ready.featured as FeaturedPart.Ready).lists.entries.map { it.id })
        assertEquals(listOf("n1", "n2"), ready.fresh.map { it.id })
        assertEquals(listOf("p1", "p2"), ready.popular.map { it.id })
        assertEquals("k", ready.keptOut.single().id)
    }

    @Test
    fun aModeratorSeesTheRestWithoutTheTop() = runBlocking<Unit> {
        val admin = object : FakeCommunityAdmin() {
            override suspend fun featured() = Result.failure<FeaturedLists>(FeaturedRefused(FeaturedRefusal.OwnerOnly))
        }
        val vm = TopOfFeedViewModel(admin, community) { now }

        val ready = vm.state.firstWithin { it is TopOfFeedState.Ready } as TopOfFeedState.Ready
        assertEquals(FeaturedPart.OwnerOnly, ready.featured)
    }

    @Test
    fun anyOtherFailureSaysSo() = runBlocking<Unit> {
        val admin = object : FakeCommunityAdmin() {
            override suspend fun featured() = Result.failure<FeaturedLists>(FeaturedRefused(FeaturedRefusal.Failed))
        }
        val vm = TopOfFeedViewModel(admin, community) { now }
        vm.state.firstWithin { it is TopOfFeedState.Failed }
    }

    @Test
    fun removingFromTheTopCanBeUndone_andAnEndChangesOnlyThatList() = runBlocking<Unit> {
        val admin = FakeCommunityAdmin(top = FeaturedLists(3, listOf(FeaturedEntry("a", now + 10), FeaturedEntry("b", null))))
        val vm = TopOfFeedViewModel(admin, community) { now }
        vm.state.firstWithin { it is TopOfFeedState.Ready }

        vm.unfeature("a", "Birds")
        val said = withTimeout(WAIT) { vm.news.first() }
        assertEquals(R.string.admin_news_unfeatured, said.text)
        assertEquals(listOf("b" to null), admin.saves.last())
        vm.state.firstWithin { it is TopOfFeedState.Ready && (it.featured as FeaturedPart.Ready).lists.entries.size == 1 }
        said.undo!!()
        until { admin.saves.size == 2 }
        assertEquals(listOf("a" to now + 10, "b" to null), admin.saves.last())

        vm.state.firstWithin { it is TopOfFeedState.Ready && (it.featured as FeaturedPart.Ready).lists.entries.size == 2 }
        vm.featureUntil("b", "Cats", 77L)
        val changed = withTimeout(WAIT) { vm.news.first() }
        assertEquals(R.string.admin_news_featured_until, changed.text)
        assertEquals(77L, changed.date)
        until { admin.saves.size == 3 }
        assertEquals(listOf("a" to now + 10, "b" to 77L), admin.saves.last())
    }

    @Test
    fun aMarkIsSentAndSaid_andUndoSendsItsOpposite() = runBlocking<Unit> {
        val admin = FakeCommunityAdmin()
        val vm = TopOfFeedViewModel(admin, community) { now }
        vm.state.firstWithin { it is TopOfFeedState.Ready }

        vm.marking.mark(MarkTarget("n1", "Birds", ListMarks(staffPick = true)), MarksChange(offHome = true))
        val said = withTimeout(WAIT) { vm.news.first() }
        assertEquals(R.string.admin_news_off_home, said.text)
        assertEquals("Birds", said.arg)
        said.undo!!()
        until { admin.marks.size == 3 }
        assertEquals(
            listOf("n1" to MarksChange(offHome = true), "n1" to MarksChange(offHome = false), "n1" to MarksChange(staffPick = true)),
            admin.marks,
        )
    }

    @Test
    fun pinningPutsTheListOnTopForAWeek() = runBlocking<Unit> {
        val admin = FakeCommunityAdmin()
        val vm = TopOfFeedViewModel(admin, community) { now }
        vm.state.firstWithin { it is TopOfFeedState.Ready }

        vm.marking.pin(MarkTarget("n1", "Birds", ListMarks()))
        assertEquals(R.string.admin_news_pinned, withTimeout(WAIT) { vm.news.first() }.text)
        assertEquals(listOf("n1" to now + PIN_DAYS * DAY_MILLIS), admin.saves.single())
    }

    @Test
    fun addAListFindsByNameOrByItsLink() = runBlocking<Unit> {
        val vm = TopOfFeedViewModel(FakeCommunityAdmin(), community) { now }

        vm.find("https://tieryourlife.web.app/l/abc")
        assertEquals(listOf("abc"), (vm.found.firstWithin { it is Found.Lists } as Found.Lists).lists.map { it.id })
        vm.find("birds")
        vm.found.firstWithin { it is Found.Lists && it.lists.size == 3 }
        assertEquals("birds", community.asked.last())
        vm.find(" ")
        vm.found.firstWithin { it == Found.Idle }
    }

    @Test
    fun listStatsAsksForThirtyDaysByOpenings_andTheSameColumnTurnsTheOrder() = runBlocking<Unit> {
        val row = ListStatsRow(StaffListRow("a", "Birds"), ListFigures(opened = 5))
        val admin = FakeCommunityAdmin(page = ListStatsPage(StatsSummary(authors = 4), null, 1, listOf(row), nextOffset = 50))
        val vm = ListStatsViewModel(admin, FakeCommunityRepository()) { now }

        val ready = vm.state.firstWithin { it.phase == Phase.Ready }
        assertEquals(4, ready.summary.authors)
        assertEquals(StatsPeriod.Month, admin.queries.first().period)
        assertEquals(StatsSort.Opened, admin.queries.first().sort)
        assertTrue(admin.queries.first().descending)

        vm.more()
        vm.state.firstWithin { it.rows.size == 2 }
        assertEquals(50, admin.queries.last().offset)

        vm.sort(StatsSort.Opened)
        vm.state.firstWithin { !it.query.descending }
        vm.sort(StatsSort.Took)
        vm.state.firstWithin { it.query.sort == StatsSort.Took && it.query.descending }
        vm.who(StatsWho.House)
        vm.period(StatsPeriod.Week)
        vm.state.firstWithin { it.query.who == StatsWho.House && it.query.period == StatsPeriod.Week && it.query.offset == 0 }
    }

    @Test
    fun listStatsKnowsTheApprovedSections_andNarrowsBySectionAndLabel() = runBlocking<Unit> {
        val admin = FakeCommunityAdmin()
        val vm = ListStatsViewModel(admin, FakeCommunityRepository()) { now }
        vm.state.firstWithin { it.phase == Phase.Ready && it.sections.isNotEmpty() }

        val games = vm.state.value.sections.first().id
        vm.section(games)
        vm.mark(StatsMark.StaffPick)
        vm.state.firstWithin { it.query.section == games && it.query.mark == StatsMark.StaffPick }
        until { admin.queries.last().let { it.section == games && it.mark == StatsMark.StaffPick && it.offset == 0 } }
        vm.section(null)
        until { admin.queries.last().section == null }
    }

    @Test
    fun aListsPageOpensWithWhatItsRowShowed_andCloses() = runBlocking<Unit> {
        val row = ListStatsRow(StaffListRow("a", "Birds"), ListFigures(opened = 5))
        val vm = ListStatsViewModel(FakeCommunityAdmin(), FakeCommunityRepository()) { now }
        vm.state.firstWithin { it.phase == Phase.Ready }

        vm.open(row)
        assertEquals(row, vm.state.value.opened)
        vm.state.firstWithin { it.detail != null }
        vm.close()
        assertNull(vm.state.value.opened)
    }

    @Test
    fun aFailedPeriodIsNotShownUnderTheNewChips() = runBlocking<Unit> {
        var fail = false
        val admin = object : FakeCommunityAdmin() {
            override suspend fun listStats(query: StatsQuery) =
                if (fail) Result.failure(IllegalStateException("offline")) else super.listStats(query)
        }
        val vm = ListStatsViewModel(admin, FakeCommunityRepository()) { now }
        vm.state.firstWithin { it.phase == Phase.Ready }
        fail = true
        vm.period(StatsPeriod.AllTime)
        vm.state.firstWithin { it.phase == Phase.Failed }
    }

    private suspend fun until(check: () -> Boolean) = withTimeout(WAIT) {
        while (!check()) delay(10)
    }

    private companion object {
        const val WAIT = 5_000L
    }
}
