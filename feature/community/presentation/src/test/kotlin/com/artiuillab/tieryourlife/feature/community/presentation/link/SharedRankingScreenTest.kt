package com.artiuillab.tieryourlife.feature.community.presentation.link

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.testing.TestPictures
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What a link to somebody's placing opens (Designer, 26.12). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-xhdpi")
class SharedRankingScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val went = mutableListOf<String>()
    private val ways = SharedRankingWays(
        onBack = { went += "back" },
        onOpenList = { id, toRank -> went += if (toRank) "rank $id" else "list $id" },
        onOpenBoard = { went += "board $it" },
        onOpenCommunity = { went += "community" },
    )

    private val shown = SharedRankingUiState.Shown(sharedRanking)
    private val withOwnCards = SharedRankingUiState.Shown(sharedRanking.copy(hasOwnCards = true))
    private val own = SharedRankingUiState.Shown(sharedRanking.copy(mine = true, hasOwnCards = true), OwnPlacing.OnTheList)

    private fun show(state: SharedRankingUiState, dark: Boolean = false, direction: LayoutDirection = LayoutDirection.Ltr) {
        composeRule.setContent {
            TierYourLifeTheme(darkTheme = dark) {
                TestPictures.Provide {
                    CompositionLocalProvider(LocalLayoutDirection provides direction) {
                        SharedRankingContent(state, ways, onRetry = { went += "again" })
                    }
                }
            }
        }
    }

    private fun capture(name: String, state: SharedRankingUiState, dark: Boolean = false, direction: LayoutDirection = LayoutDirection.Ltr) {
        show(state, dark, direction)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    @Test
    fun somebodysPlacing_leadsToOnesOwn() {
        capture("shared_ranking", shown)
        composeRule.onNodeWithText("by Olena M. · ranked by a visitor").assertIsDisplayed()
        composeRule.onAllNodesWithTag(SharedRankingTestTags.MORE).fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
        composeRule.onNodeWithText("Rank this list").performClick()
        composeRule.runOnIdle { assertEquals(listOf("rank a24"), went) }
    }

    @Test
    fun somebodysPlacing_dark() = capture("shared_ranking_dark", shown, dark = true)

    @Test
    fun aCard_staysUnderALongPress_andOpensItsPictureOnATap() {
        show(shown)
        composeRule.onNodeWithTag(TierDetailTestTags.tile(0)).performTouchInput { longClick() }
        composeRule.onNodeWithTag(TierDetailTestTags.tile(2)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(TierDetailTestTags.SHOWN_BOARD).assertExists()
        composeRule.runOnIdle { assertTrue(went.isEmpty()) }
    }

    @Test
    fun share_sendsThisSameLink() {
        show(shown)
        composeRule.onNodeWithText("Share").performClick()
        composeRule.runOnIdle {
            val chooser = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
            val sent = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)?.getStringExtra(Intent.EXTRA_TEXT)
            assertEquals("Every A24 film\nhttps://tieryourlife.com/r/k7mnp2xq", sent)
        }
    }

    @Test
    fun cardsOfTheirOwn_areReportedFromTheMenu() {
        show(withOwnCards)
        composeRule.onNodeWithTag(SharedRankingTestTags.MORE).performClick()
        composeRule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/shared_ranking_menu.png", roborazziOptions = OPTIONS)
        composeRule.onNodeWithText("Report this ranking").assertIsDisplayed()
    }

    @Test
    fun onesOwn_isChanged_andNotReported() {
        capture("shared_ranking_own", own)
        composeRule.onNodeWithText("by Olena M. · ranked by you").assertIsDisplayed()
        composeRule.onAllNodesWithTag(SharedRankingTestTags.MORE).fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
        composeRule.onNodeWithText("Edit").performClick()
        composeRule.runOnIdle { assertEquals(listOf("rank a24"), went) }
    }

    @Test
    fun aListWithoutAnAuthor_namesOnlyWhoPlacedIt() {
        show(SharedRankingUiState.Shown(sharedRanking.copy(author = null)))
        composeRule.onNodeWithText("ranked by a visitor").assertIsDisplayed()
    }

    @Test
    fun theListGone_isSaidUnderTheCards() = capture("shared_ranking_list_gone", SharedRankingUiState.Shown(sharedRanking.copy(listAvailable = false)))

    @Test
    fun turnedOff_leadsToTheList() {
        capture("shared_ranking_off", SharedRankingUiState.TurnedOff("a24"))
        composeRule.onNodeWithText("Open the original list").performClick()
        composeRule.runOnIdle { assertEquals(listOf("list a24"), went) }
    }

    @Test
    fun turnedOffWithTheListGone_leadsToCommunity() {
        capture("shared_ranking_off_gone", SharedRankingUiState.TurnedOff(null))
        composeRule.onNodeWithText("Community").performClick()
        composeRule.runOnIdle { assertEquals(listOf("community"), went) }
    }

    @Test
    fun nothingThere_leadsToCommunity() = capture("shared_ranking_missing", SharedRankingUiState.Missing)

    @Test
    fun notRead_isTriedAgain() {
        capture("shared_ranking_failed", SharedRankingUiState.Failed)
        composeRule.onNodeWithText("Try again").performClick()
        composeRule.runOnIdle { assertEquals(listOf("again"), went) }
    }

    @Test
    fun loading() = capture("shared_ranking_loading", SharedRankingUiState.Loading)

    @Test
    @Config(qualifiers = "en-w1280dp-h800dp-land-mdpi")
    fun loading_onATablet() = capture("shared_ranking_loading_tablet", SharedRankingUiState.Loading)

    @Test
    fun theBoard_arrivesWhereItsRowsWaited() = arrivesInPlace()

    @Test
    @Config(qualifiers = "en-w891dp-h411dp-land-mdpi")
    fun heldSideways_theBoardArrivesInPlaceToo() = arrivesInPlace()

    @Test
    @Config(qualifiers = "en-w1280dp-h800dp-land-mdpi")
    fun onATablet_theBoardArrivesInPlaceToo() = arrivesInPlace()

    private fun arrivesInPlace() {
        var state by mutableStateOf<SharedRankingUiState>(SharedRankingUiState.Loading)
        composeRule.setContent {
            TierYourLifeTheme { TestPictures.Provide { SharedRankingContent(state, ways) } }
        }
        val waited = composeRule.onAllNodesWithTag(SharedRankingTestTags.WAITING_ROW)[0].fetchSemanticsNode().boundsInRoot
        composeRule.runOnIdle { state = shown }
        val row = composeRule.onNodeWithTag(TierDetailTestTags.tierRow(0)).fetchSemanticsNode().boundsInRoot
        assertEquals(waited.top, row.top, 1f)
        assertEquals(waited.left, row.left, 1f)
    }

    @Test
    fun nothingOnTheBoard_offersToMoveOrRemove() {
        show(withOwnCards)
        val nodes = composeRule.onAllNodes(hasAnyAncestor(hasTestTag(TierDetailTestTags.TIER_LIST)), useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue(nodes.isNotEmpty())
        nodes.forEach { node ->
            assertTrue(SemanticsActions.CustomActions !in node.config)
            assertTrue(SemanticsActions.OnLongClick !in node.config)
            node.config.getOrNull(SemanticsActions.OnClick)?.let { assertEquals("View picture", it.label) }
        }
    }

    private val long = SharedRankingUiState.Shown(
        sharedRanking.copy(
            author = "Maximiliane Alexandra von Hohenstein-Wittgenstein",
            list = sharedRanking.list.copy(summary = sharedRanking.list.summary.copy(title = "Every film A24 has released in cinemas since 2013")),
            hasOwnCards = true,
        ),
    )

    @Test
    @Config(qualifiers = "de-w320dp-h640dp-mdpi")
    fun aLongName_onTheSmallestPhone() = capture("shared_ranking_long_320_de", long)

    @Test
    @Config(qualifiers = "en-w640dp-h360dp-land-mdpi")
    fun aLongName_heldSideways() = capture("shared_ranking_long_sideways", long)

    @Test
    @Config(qualifiers = "de-w320dp-h640dp-mdpi")
    fun inGerman_onTheSmallestPhone() = capture("shared_ranking_320_de", withOwnCards)

    @Test
    @Config(qualifiers = "ru-w360dp-h800dp-mdpi", fontScale = 1.3f)
    fun inRussian_inLargeType() = capture("shared_ranking_360_ru_large", withOwnCards)

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-mdpi")
    fun inArabic() = capture("shared_ranking_ar", withOwnCards, direction = LayoutDirection.Rtl)

    @Test
    @Config(qualifiers = "en-w891dp-h411dp-land-mdpi")
    fun heldSideways() = capture("shared_ranking_sideways", withOwnCards)

    @Test
    @Config(qualifiers = "en-w1280dp-h800dp-land-mdpi")
    fun onATablet() = capture("shared_ranking_tablet", withOwnCards)

    @Test
    @Config(qualifiers = "en-w800dp-h1280dp-port-mdpi")
    fun onATabletHeldUpright() = capture("shared_ranking_tablet_upright", own)

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f))
    }
}
