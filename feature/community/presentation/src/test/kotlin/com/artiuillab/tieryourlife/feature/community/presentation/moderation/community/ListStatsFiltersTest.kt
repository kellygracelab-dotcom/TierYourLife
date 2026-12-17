package com.artiuillab.tieryourlife.feature.community.presentation.moderation.community

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.community.domain.model.Section
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsMark
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsPeriod
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsQuery
import com.artiuillab.tieryourlife.feature.community.presentation.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneOffset

/** List stats' section and label filters, the count of lists, and Pick dates (BRIEF v2, section 4). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-xhdpi")
class ListStatsFiltersTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun utc(day: String) = LocalDate.parse(day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test
    fun pickedDays_goAsTheServerTakesThem_atMostTwoYears() {
        assertEquals(StatsPeriod.Between("2026-12-01", "2026-12-10"), periodBetween(utc("2026-12-01"), utc("2026-12-10") + 5_000))
        assertEquals(StatsPeriod.Between("2026-12-05", "2026-12-05"), periodBetween(utc("2026-12-05"), utc("2026-12-05")))
        assertEquals(StatsPeriod.Between("2024-12-17", "2026-12-17"), periodBetween(utc("2020-01-01"), utc("2026-12-17")))
    }

    @Test
    fun theFiltersOfferEverySectionAndLabel_andTheCountOfLists() {
        val sections = mutableListOf<String?>()
        val marks = mutableListOf<StatsMark?>()
        val state = ListStatsState(
            query = StatsQuery(period = StatsPeriod.Between("2026-12-01", "2026-12-10")),
            phase = Phase.Ready,
            total = 261,
            sections = listOf(Section(id = "birds", name = "Birds")),
        )
        composeRule.setContent {
            TierYourLifeTheme {
                ListStats(
                    state,
                    ListStatsCalls(
                        onPeriod = {},
                        onWho = {},
                        onSort = {},
                        onMore = {},
                        onOpen = {},
                        onRetry = {},
                        onSection = { sections += it },
                        onMark = { marks += it },
                    ),
                    ListMenuCalls(onMark = { _, _ -> }, onPin = null, onOpen = {}),
                )
            }
        }

        composeRule.onNodeWithText(context.resources.getQuantityString(R.plurals.admin_stats_lists_count, 261, 261)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.admin_stats_no_lists)).assertIsDisplayed()
        composeRule.onNodeWithTag(CommunityAdminTags.SECTION_FILTER).performClick()
        composeRule.onNodeWithText("Birds").performClick()
        composeRule.onNodeWithTag(CommunityAdminTags.MARK_FILTER).performClick()
        composeRule.onNodeWithText(context.getString(R.string.admin_stats_mark_featured)).performClick()

        assertEquals(listOf<String?>("birds"), sections)
        assertEquals(listOf<StatsMark?>(StatsMark.Featured), marks)
    }
}
