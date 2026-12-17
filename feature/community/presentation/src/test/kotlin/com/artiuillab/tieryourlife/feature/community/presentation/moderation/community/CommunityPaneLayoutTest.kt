package com.artiuillab.tieryourlife.feature.community.presentation.moderation.community

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.platform.app.InstrumentationRegistry
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedEntry
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedLists
import com.artiuillab.tieryourlife.feature.community.domain.model.ListDay
import com.artiuillab.tieryourlife.feature.community.domain.model.ListFigures
import com.artiuillab.tieryourlife.feature.community.domain.model.ListMarks
import com.artiuillab.tieryourlife.feature.community.domain.model.ListStatsDetail
import com.artiuillab.tieryourlife.feature.community.domain.model.ListStatsRow
import com.artiuillab.tieryourlife.feature.community.domain.model.MarksChange
import com.artiuillab.tieryourlife.feature.community.domain.model.PlaceChange
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.StaffListRow
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsSort
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsSummary
import com.artiuillab.tieryourlife.feature.community.presentation.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Community pane on a phone (BRIEF v2, after-6 and after-7). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-xhdpi")
class CommunityPaneLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val now = 1_765_000_000_000L

    private fun list(id: String, title: String, house: Boolean = false, staffPick: Boolean = false) = PublishedListSummary(
        id = id,
        title = title,
        authorUid = if (house) "tyl-editorial" else "u-$id",
        authorName = if (house) "" else "Mia",
        category = "other",
        itemCount = 3,
        updatedAtMillis = now - 3 * DAY_MILLIS,
        staffPick = staffPick,
    )

    private val ready = TopOfFeedState.Ready(
        featured = FeaturedPart.Ready(FeaturedLists(3, listOf(FeaturedEntry("f", now + DAY_MILLIS, list = list("f", "Eurovision"))))),
        fresh = listOf(list("n1", "Birds", staffPick = true)),
        keptOut = listOf(StaffListRow("k", "Beer", marks = ListMarks(offNew = true, offHome = true))),
        popular = listOf(list("p1", "Pizza styles", house = true)),
        nowMillis = now,
    )

    private val row = ListStatsRow(
        StaffListRow("n1", "Birds", list = list("n1", "Birds"), marks = ListMarks(popularScore = 40, popularPlace = 1)),
        ListFigures(opened = 82, took = 10, previousOpened = 0, previousTook = 0, placeChange = PlaceChange.Moved(13)),
        inNew = true,
    )
    private val offHome = ListStatsRow(
        StaffListRow("c", "Beer", list = list("c", "Beer"), marks = ListMarks(offHome = true)),
        ListFigures(opened = 12, took = 1, placeChange = PlaceChange.New),
    )

    private val marked = mutableListOf<Pair<String, MarksChange>>()
    private val pinned = mutableListOf<String>()
    private val opened = mutableListOf<String>()
    private val sorted = mutableListOf<StatsSort>()
    private val unfeatured = mutableListOf<String>()
    private val until = mutableListOf<Pair<String, Long?>>()
    private val openedRows = mutableListOf<String>()

    private fun setPane(
        top: TopOfFeedState = ready,
        stats: ListStatsState = ListStatsState(phase = Phase.Ready, summary = StatsSummary(publishedByPeople = 8, authors = 4), previous = StatsSummary(authors = 2), rows = listOf(row, offHome)),
        owner: Boolean = true,
        startTab: CommunityTab = CommunityTab.TopOfFeed,
    ) {
        val menu = ListMenuCalls(
            onMark = { target, change -> marked += target.id to change },
            onPin = if (owner) ({ pinned += it.id }) else null,
            onOpen = { opened += it },
        )
        composeRule.setContent {
            var tab by remember { mutableStateOf(startTab) }
            TierYourLifeTheme {
                CommunityPaneContent(
                    tab = tab,
                    onTab = { tab = it },
                    top = top,
                    stats = stats,
                    topCalls = TopOfFeedCalls(
                        menu = menu,
                        adding = AddingCalls(Found.Lists(listOf(list("s", "Sea creatures"))), onFind = {}, onPin = { pinned += it.id }),
                        onUnfeature = { unfeatured += it.id },
                        onFeatureUntil = { entry, end -> until += entry.id to end },
                        onStats = { tab = CommunityTab.ListStats },
                        onRetry = {},
                    ),
                    statsCalls = ListStatsCalls(
                        onPeriod = {},
                        onWho = {},
                        onSort = { sorted += it },
                        onMore = {},
                        onOpen = { openedRows += it.row.id },
                        onRetry = {},
                    ),
                    statsMenu = menu,
                    onCloseStatsPage = {},
                )
            }
        }
    }

    private fun text(id: Int, vararg args: Any) = context.getString(id, *args)

    @Test
    fun topOfFeed_showsTheBlocksInTheFeedsOrder() {
        setPane()
        composeRule.onNodeWithTag(CommunityAdminTags.featured("f")).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.admin_top_featured_count, 1, 3)).assertIsDisplayed()
        composeRule.onAllNodesWithTag(CommunityAdminTags.FREE_PLACE).assertCountEquals(2)
        composeRule.onNodeWithTag(CommunityAdminTags.fresh("n1")).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.admin_top_new_empty)).assertIsDisplayed()
        composeRule.onNodeWithTag(CommunityAdminTags.TOP_OF_FEED).performScrollToNode(hasTestTag(CommunityAdminTags.keptOut("k")))
        composeRule.onNodeWithText(text(R.string.admin_top_off_home_chip, "Beer")).assertIsDisplayed()
        composeRule.onNodeWithTag(CommunityAdminTags.PREVIEW_BUTTON).assertIsDisplayed()
    }

    @Test
    fun theListMenuOffersEachMark_andAHouseListHasNoStaffPick() {
        setPane()
        composeRule.onNodeWithTag(CommunityAdminTags.menu("n1")).performClick()
        composeRule.onNodeWithText(text(R.string.admin_menu_remove_from_new)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.admin_menu_keep_off_home)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.admin_menu_remove_staff_pick)).assertIsDisplayed()
        composeRule.onNodeWithTag(CommunityAdminTags.MENU_HOME).performClick()
        assertEquals(listOf("n1" to MarksChange(offHome = true)), marked)

        composeRule.onNodeWithTag(CommunityAdminTags.TOP_OF_FEED).performScrollToNode(hasTestTag(CommunityAdminTags.menu("p1")))
        composeRule.onNodeWithTag(CommunityAdminTags.menu("p1")).performClick()
        composeRule.onNodeWithTag(CommunityAdminTags.MENU_PICK).assertDoesNotExist()
        composeRule.onNodeWithTag(CommunityAdminTags.MENU_PIN).performClick()
        assertEquals(listOf("p1"), pinned)
    }

    @Test
    fun aKeptOutChipPutsItBack_andTheTopsMenuChangesItsEnd() {
        setPane()
        composeRule.onNodeWithTag(CommunityAdminTags.TOP_OF_FEED).performScrollToNode(hasTestTag(CommunityAdminTags.keptOut("k")))
        composeRule.onNodeWithTag(CommunityAdminTags.keptOut("k")).performClick()
        assertEquals(listOf("k" to MarksChange(offHome = false)), marked)

        composeRule.onNodeWithTag(CommunityAdminTags.TOP_OF_FEED).performScrollToNode(hasTestTag(CommunityAdminTags.featured("f")))
        composeRule.onNodeWithTag(CommunityAdminTags.menu("f")).performClick()
        composeRule.onNodeWithText(text(R.string.admin_top_change_date)).performClick()
        composeRule.onNodeWithText(text(R.string.admin_term_no_end)).performClick()
        assertEquals(listOf("f" to null), until)
        composeRule.onNodeWithTag(CommunityAdminTags.menu("f")).performClick()
        composeRule.onNodeWithTag(CommunityAdminTags.UNFEATURE).performClick()
        assertEquals(listOf("f"), unfeatured)
    }

    @Test
    fun addAListPinsWhatWasFound() {
        setPane()
        composeRule.onNodeWithTag(CommunityAdminTags.ADD).performClick()
        composeRule.onNodeWithTag(CommunityAdminTags.ADD_FIELD).assertIsDisplayed()
        composeRule.onNodeWithTag(CommunityAdminTags.addResult("s")).performClick()
        assertEquals(listOf("s"), pinned)
        composeRule.onNodeWithTag(CommunityAdminTags.ADD_FIELD).assertDoesNotExist()
    }

    @Test
    fun aModeratorSeesNoTopAndCannotPin() {
        setPane(top = ready.copy(featured = FeaturedPart.OwnerOnly), owner = false)
        composeRule.onNodeWithText(text(R.string.admin_top_featured)).assertDoesNotExist()
        composeRule.onNodeWithTag(CommunityAdminTags.menu("n1")).performClick()
        composeRule.onNodeWithTag(CommunityAdminTags.MENU_PIN).assertDoesNotExist()
        composeRule.onNodeWithTag(CommunityAdminTags.MENU_OPEN).performClick()
        assertEquals(listOf("n1"), opened)
    }

    @Test
    fun asPeopleSeeIt_opensTheFirstScreenOverEverything() {
        setPane()
        composeRule.onNodeWithTag(CommunityAdminTags.PREVIEW_BUTTON).performClick()
        composeRule.onNodeWithTag(CommunityAdminTags.PREVIEW).assertIsDisplayed()
    }

    @Test
    fun listStats_summarisesThePeriod_andEachListInARow() {
        setPane(startTab = CommunityTab.ListStats)
        composeRule.onNodeWithTag(CommunityAdminTags.SUMMARY).assertIsDisplayed()
        composeRule.onNodeWithText("▲ 2").assertIsDisplayed()
        composeRule.onNodeWithTag(CommunityAdminTags.statsRow("n1")).assertIsDisplayed()
        composeRule.onNodeWithText("▲ 13").assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.admin_stats_new_place)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.admin_stats_off_home)).assertIsDisplayed()

        composeRule.onNodeWithTag(CommunityAdminTags.SORT).performClick()
        composeRule.onNodeWithTag(CommunityAdminTags.sort(StatsSort.Took)).performClick()
        assertEquals(listOf(StatsSort.Took), sorted)
        composeRule.onNodeWithTag(CommunityAdminTags.statsRow("n1")).performClick()
        assertEquals(listOf("n1"), openedRows)
    }

    @Test
    fun aListsPageShowsItsNumbersAndNinetyDays() {
        val detail = ListStatsDetail(row.row, row.figures, List(90) { ListDay("d$it", opened = it % 7, took = it % 3, inNew = it > 80, featured = it in 40..50) })
        setPane(
            startTab = CommunityTab.ListStats,
            stats = ListStatsState(phase = Phase.Ready, rows = listOf(row), opened = row, detail = detail),
        )
        composeRule.onNodeWithTag(CommunityAdminTags.STATS_PAGE).assertIsDisplayed()
        composeRule.onNodeWithTag(CommunityAdminTags.CHART).assertIsDisplayed()
        composeRule.onNodeWithText("40 · #1").assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.admin_stats_from_place, 14)).assertIsDisplayed()
    }

    @Test
    fun aListsPageThatFailedSaysSo() {
        setPane(startTab = CommunityTab.ListStats, stats = ListStatsState(phase = Phase.Ready, opened = row, detailFailed = true))
        composeRule.onNodeWithText(text(R.string.admin_community_load_failed)).assertIsDisplayed()
    }
}
