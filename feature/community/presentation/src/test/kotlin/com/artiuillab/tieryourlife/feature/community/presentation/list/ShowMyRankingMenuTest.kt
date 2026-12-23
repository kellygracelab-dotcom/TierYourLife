package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.community.presentation.components.CommunityTestTags
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** "Show my ranking to others" in the list's menu: once arranged, never on one's own list, and a guest signs in first. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp")
class ShowMyRankingMenuTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val board = TierList(
        id = 0,
        title = "Every A24 film",
        tiers = listOf(
            Tier(id = 0, label = "S", colorLight = "#B03A32", colorDark = "#F1948C", items = listOf(TierItem(1, "Moonlight", null))),
            Tier(id = -1, label = "Unranked", colorLight = "#DAD7E0", colorDark = "#46464F", isPool = true, items = emptyList()),
        ),
    )
    private val arranged = CommunityListUiState.Success(list = board, authorName = "Olena M.", authorUid = "olena", arranged = true, signedIn = true, rankingCount = 1)

    private var shown = 0
    private var signIns = 0
    private var withdrawn = 0

    private fun openRankings(state: CommunityListUiState.Success, notice: RankingNotice? = null) {
        composeRule.setContent {
            TierYourLifeTheme {
                CommunityListScreenContent(
                    state = state,
                    onBack = {},
                    onMoveItem = { _, _, _ -> },
                    onSave = {},
                    onRetry = {},
                    onShowMyRanking = { shown++ },
                    onSignIn = { signIns++ },
                    onWithdrawRanking = { withdrawn++ },
                    rankingNotices = notice?.let { flowOf(it) } ?: flowOf(),
                )
            }
        }
        composeRule.onNodeWithTag(CommunityListTestTags.MORE).performClick()
        composeRule.onNodeWithTag(CommunityTestTags.ACTION_SHOW_RANKING).assertDoesNotExist()
        composeRule.onNodeWithTag(CommunityTestTags.ACTION_RANKINGS).performClick()
    }

    @Test
    fun arrangedMine_offersToShowIt_andTappingSendsIt() {
        openRankings(arranged.copy(showing = Showing.Mine))

        composeRule.onNodeWithText("Show in Rankings").performClick()

        composeRule.runOnIdle { assertEquals(1, shown) }
    }

    @Test
    fun nothingArranged_offersNothing() {
        openRankings(arranged.copy(arranged = false))

        composeRule.onNodeWithTag(CommunityTestTags.ACTION_SHOW_RANKING).assertDoesNotExist()
    }

    @Test
    fun aGuest_isOfferedToSignInInstead() {
        openRankings(arranged.copy(signedIn = false))

        composeRule.onNodeWithText("Sign in to show in Rankings").performClick()

        composeRule.runOnIdle {
            assertEquals(1, signIns)
            assertEquals(0, shown)
        }
    }

    /**
     * Reader brief 09.12: back from signing in, the guest is where they left,
     * on the Rankings with their version, and nothing is shown before they tap.
     */
    @Test
    fun aGuestBackFromSigningIn_isBackInRankings_andNothingIsShownUntilTheyTap() {
        val restoration = StateRestorationTester(composeRule)
        var state by mutableStateOf(arranged.copy(signedIn = false, showing = Showing.Mine, unsaved = true))
        restoration.setContent {
            TierYourLifeTheme {
                CommunityListScreenContent(
                    state = state,
                    onBack = {},
                    onMoveItem = { _, _, _ -> },
                    onSave = {},
                    onRetry = {},
                    onShowMyRanking = { shown++ },
                    onSignIn = { signIns++ },
                    rankingNotices = flowOf(),
                )
            }
        }
        composeRule.onNodeWithTag(CommunityListTestTags.MORE).performClick()
        composeRule.onNodeWithTag(CommunityTestTags.ACTION_RANKINGS).performClick()
        composeRule.onNodeWithText("Sign in to show in Rankings").performClick()
        composeRule.runOnIdle { assertEquals(1, signIns) }

        state = state.copy(signedIn = true)
        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithTag(CommunityListTestTags.RANKINGS_SHEET).assertExists()
        composeRule.onNodeWithTag(CommunityTestTags.ACTION_SHOW_RANKING).assertTextEquals("Show in Rankings")
        composeRule.runOnIdle { assertEquals(0, shown) }
        composeRule.onNodeWithTag(CommunityTestTags.ACTION_SHOW_RANKING).performClick()
        composeRule.runOnIdle { assertEquals(1, shown) }
    }

    @Test
    fun theirOwnList_isNotOfferedIt() {
        openRankings(arranged.copy(authorUid = "me", own = true))

        composeRule.onNodeWithTag(CommunityTestTags.ACTION_SHOW_RANKING).assertDoesNotExist()
    }

    // Reader brief 09.12: once it is in Rankings it is updated there after a change, or taken out.
    @Test
    fun alreadyInRankings_andChangedSince_updatesIt_insteadOfShowingIt() {
        val moved = board.copy(tiers = board.tiers.reversed())
        openRankings(arranged.copy(showing = Showing.Mine, rankingShown = true, rankingAt = board, mine = moved, unsaved = true))

        composeRule.onNodeWithText("Show in Rankings").assertDoesNotExist()
        composeRule.onNodeWithText("Update in Rankings").performClick()

        composeRule.runOnIdle { assertEquals(1, shown) }
    }

    @Test
    fun alreadyInRankings_andUnchanged_saysSo_withNothingToUpdate() {
        openRankings(arranged.copy(showing = Showing.Mine, rankingShown = true, rankingAt = board, mine = board))

        composeRule.onNodeWithText("Your ranking is in Rankings").assertExists()
        composeRule.onNodeWithTag(CommunityTestTags.ACTION_SHOW_RANKING).assertDoesNotExist()
        composeRule.onNodeWithTag(CommunityTestTags.ACTION_REMOVE_RANKING).assertExists()
    }

    @Test
    fun removingFromRankings_asksFirst() {
        openRankings(arranged.copy(rankingShown = true))

        composeRule.onNodeWithTag(CommunityTestTags.ACTION_REMOVE_RANKING).performClick()
        composeRule.onNodeWithText("Remove your ranking from Rankings?").assertExists()
        composeRule.runOnIdle { assertEquals(0, withdrawn) }
        composeRule.onNodeWithTag(CommunityListTestTags.REMOVE_RANKING_CONFIRM).performClick()

        composeRule.runOnIdle { assertEquals(1, withdrawn) }
        composeRule.onNodeWithTag(CommunityListTestTags.REMOVE_RANKING_DIALOG).assertDoesNotExist()
    }

    @Test
    fun notInRankings_offersNoRemove() {
        openRankings(arranged)

        composeRule.onNodeWithTag(CommunityTestTags.ACTION_REMOVE_RANKING).assertDoesNotExist()
    }

    @Test
    fun aRankingShown_saysWhereItIs() {
        openRankings(arranged, notice = RankingNotice.Shown)

        composeRule.onNodeWithText("Your ranking is in Rankings").assertExists()
    }
}
