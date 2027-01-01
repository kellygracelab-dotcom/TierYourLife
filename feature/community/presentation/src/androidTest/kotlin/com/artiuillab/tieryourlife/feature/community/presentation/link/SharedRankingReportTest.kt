package com.artiuillab.tieryourlife.feature.community.presentation.link

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportReason
import com.artiuillab.tieryourlife.feature.community.domain.model.SharedRanking
import com.artiuillab.tieryourlife.feature.community.presentation.components.CommunityTestTags
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Here and not among the JVM tests: the dialog's text field never lets a Robolectric clock rest. */
@RunWith(AndroidJUnit4::class)
class SharedRankingReportTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val ranking = SharedRanking(
        code = "k7mnp2xq",
        list = PublishedList(
            summary = PublishedListSummary("list", "Films", "", "Ann", category = "film_tv", itemCount = 1, updatedAtMillis = 0),
            tiers = listOf(Tier(id = 0, label = "S", colorLight = "#B03A32", colorDark = "#F1948C", items = emptyList())),
            items = listOf(TierItem(0, "Mine", null)),
        ),
        author = "Ann",
        listAvailable = true,
        rows = listOf(listOf(0)),
        pool = emptyList(),
        hasOwnCards = true,
    )

    @Test
    fun aReasonChosen_isSentFromTheMenu() {
        val reported = mutableListOf<ReportReason>()
        composeRule.setContent {
            TierYourLifeTheme {
                SharedRankingContent(
                    state = SharedRankingUiState.Shown(ranking),
                    ways = SharedRankingWays(),
                    onReport = { reason, _, filed ->
                        reported += reason
                        filed(true)
                    },
                )
            }
        }
        composeRule.onNodeWithTag(SharedRankingTestTags.MORE).performClick()
        composeRule.onNodeWithTag(SharedRankingTestTags.REPORT).performClick()
        composeRule.onNodeWithTag(CommunityTestTags.REPORT_DIALOG).assertIsDisplayed()
        composeRule.onNodeWithTag(CommunityTestTags.reportReason(ReportReason.offered.first())).performClick().assertIsSelected()
        composeRule.onNodeWithTag(CommunityTestTags.REPORT_SEND).performClick()
        composeRule.runOnIdle { assertEquals(listOf(ReportReason.offered.first()), reported) }
    }
}
