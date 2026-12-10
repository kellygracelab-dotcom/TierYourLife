package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.community.presentation.components.CommunityTestTags
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Danylo 25.11, on Android and the web alike: no Author | Mine switch. The reader's
 * version with a link to theirs, theirs only to look at with the way back, and
 * both menu actions done at once with Undo.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp")
class WhoseVersionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val board = TierList(
        id = 0,
        title = "Every A24 film",
        tiers = listOf(
            Tier(id = 0, label = "S", colorLight = "#B03A32", colorDark = "#F1948C", items = listOf(TierItem(1, "Moonlight", null))),
            Tier(id = -1, label = "Unranked", colorLight = "#DAD7E0", colorDark = "#46464F", isPool = true, items = listOf(TierItem(2, "Lady Bird", null))),
        ),
    )
    private val emptied = board.copy(tiers = board.tiers.map { if (it.isPool) it.copy(items = board.tiers.flatMap { tier -> tier.items }) else it.copy(items = emptyList()) })
    private val theirs = CommunityListUiState.Success(list = board, mine = emptied, authorName = "Olena M.", authorUid = "olena")
    private val yours = theirs.copy(mine = board, arranged = true, showing = Showing.Mine, unsaved = true)

    @Test
    fun guestSharingAnEditedBoardGetsTheNeutralOriginalLinkAndNoPrivateCopy() {
        show(yours.copy(listId = "fixture", signedIn = false))
        composeRule.onNodeWithTag(CommunityListTestTags.SHARE_LINK).performClick()
        composeRule.onNodeWithText("Image of my ranking").assertExists()
        composeRule.onNodeWithText("The recipient will open the original list.").assertIsDisplayed()
        composeRule.onNodeWithText("Link to original board").performClick()
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val chooser = org.robolectric.Shadows.shadowOf(app).nextStartedActivity

        @Suppress("DEPRECATION")
        val send = chooser.getParcelableExtra<android.content.Intent>(android.content.Intent.EXTRA_INTENT)!!
        assertEquals(android.content.Intent.ACTION_SEND, send.action)
        assertEquals("Every A24 film\nhttps://tieryourlife.com/l/fixture", send.getStringExtra(android.content.Intent.EXTRA_TEXT))
        assertEquals(0, saves)
    }

    @Test
    fun viewingTheAuthorsBoardOffersItsImageAndKeepsTheTrial() {
        show(yours.copy(showing = Showing.Theirs))
        composeRule.onNodeWithTag(CommunityListTestTags.MORE).performClick()
        composeRule.onNodeWithTag("reader_menu_share").performClick()
        composeRule.onNodeWithText("Image of this ranking").performClick()
        composeRule.onNodeWithTag(com.artiuillab.tieryourlife.feature.tier.board.share.ShareTestTags.SHEET).assertExists()
        assertEquals(0, saves)
    }

    private val shown = mutableListOf<Showing>()
    private var saves = 0
    private var scratch = 0
    private var backToTheirs = 0
    private val undone = mutableListOf<Long>()

    @Test
    fun aLongBoardFoldsItsAuthorAndKeepsTheProfileInTheMenu() {
        val rows = (1L..32L).map { id ->
            Tier(id, "Festival $id", "#998877", "#998877", listOf(TierItem(id, "Film $id", null)))
        }
        val longBoard = board.copy(tiers = rows)
        show(theirs.copy(list = longBoard, theirs = longBoard, follow = com.artiuillab.tieryourlife.feature.community.domain.model.FollowState(false)))
        val author = composeRule.onNodeWithText("by Olena M.")
        author.assertIsDisplayed()
        val list = composeRule.onNodeWithTag(com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags.TIER_LIST)
        list.performTouchInput { swipeUp() }
        list.performScrollToIndex(16)
        list.performTouchInput { swipe(center, center.copy(y = center.y + 45f), durationMillis = 350) }
        author.assertIsNotDisplayed()
        composeRule.onNodeWithTag(CommunityListTestTags.MORE).performClick()
        composeRule.onNodeWithTag(CommunityTestTags.ACTION_VIEW_AUTHOR).assertIsDisplayed()
    }

    @Test
    fun anUpwardSwipeOnAShortBoardKeepsTheAuthor() {
        show(theirs)
        val list = composeRule.onNodeWithTag(com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags.TIER_LIST)
        list.performTouchInput { swipeUp() }
        composeRule.onNodeWithText("by Olena M.").assertIsDisplayed()
    }

    private fun show(state: CommunityListUiState.Success, notices: Flow<ListNotice> = emptyFlow()) {
        composeRule.setContent {
            TierYourLifeTheme {
                CommunityListScreenContent(
                    state = state,
                    onBack = {},
                    onMoveItem = { _, _, _ -> },
                    onSave = { saves++ },
                    onRetry = {},
                    onShow = { shown += it },
                    onStartFromScratch = { scratch++ },
                    onBackToTheirs = { backToTheirs++ },
                    onUndoStartFromTheirs = { undone += it },
                    listNotices = notices,
                )
            }
        }
    }

    @Test
    fun beforeAVersion_thereIsNoSwitchAndNoLink() {
        show(theirs)

        composeRule.onNodeWithTag(CommunityListTestTags.SEE_THEIRS).assertDoesNotExist()
        composeRule.onNodeWithTag(CommunityListTestTags.BACK_TO_YOURS).assertDoesNotExist()
        composeRule.onNodeWithText("Author").assertDoesNotExist()
    }

    @Test
    fun yourVersion_linksToTheirs() {
        show(yours)

        composeRule.onAllNodesWithText("Your version · not saved", useUnmergedTree = true).assertCountEquals(1)
        // Reader brief 09.12: a 48 dp target.
        composeRule.onNodeWithTag(CommunityListTestTags.SEE_THEIRS).assertHeightIsAtLeast(48.dp).performClick()

        composeRule.runOnIdle { assertEquals(listOf(Showing.Theirs), shown) }
    }

    // Reader brief 09.12: with the pool beside the rows, the line above the tiers says it and the pool's note does not.
    @Config(qualifiers = "en-w891dp-h411dp")
    @Test
    fun yourVersion_withThePoolBeside_isSaidOnce() {
        show(yours)

        composeRule.onAllNodesWithTag(CommunityListTestTags.STATUS, useUnmergedTree = true).assertCountEquals(1)
    }

    // Designer 25.11, as on the web: Save author's list before a version, Save my list after.
    @Test
    fun firstMoveKeepsUndoWithoutCoveringTheBoardWithAnotherByline() {
        show(yours, notices = flowOf(ListNotice.StartedFromTheirs("Olena M.", replaced = false)))
        composeRule.onNodeWithTag(CommunityListTestTags.GAME_STEP).assertIsDisplayed()
        composeRule.onAllNodesWithText("Your version · not saved", useUnmergedTree = true).assertCountEquals(1)
        composeRule.onNodeWithText("Your version starts from", substring = true).assertDoesNotExist()
    }

    @Test
    fun beforeAVersion_saveKeepsTheAuthors() {
        show(theirs)

        composeRule.onNodeWithTag(CommunityListTestTags.SAVE).assertExists()
        composeRule.onNodeWithText("Save a copy").assertExists()
    }

    @Test
    fun yourVersion_saveKeepsYours() {
        show(yours)

        composeRule.onNodeWithText("Save my version").assertExists()
    }

    // Looking at theirs, the same Save my list keeps the reader's version, not theirs.
    @Test
    fun theirsOverYours_isNamed_savesYours_andLeadsBack() {
        show(yours.copy(showing = Showing.Theirs))

        composeRule.onAllNodesWithText("Author’s ranking", useUnmergedTree = true).assertCountEquals(1)
        composeRule.onNodeWithText("Olena M.’s ranking", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("Save a copy").assertDoesNotExist()
        composeRule.onNodeWithText("Save my version").performClick()
        composeRule.runOnIdle { assertEquals(1, saves) }
        composeRule.onNodeWithTag(CommunityListTestTags.SEE_THEIRS).assertDoesNotExist()
        composeRule.onNodeWithText("Back to my version").performClick()

        composeRule.runOnIdle { assertEquals(listOf(Showing.Mine), shown) }
    }

    @Test
    fun anAuthorWithoutAName_isTheAuthor() {
        show(yours.copy(showing = Showing.Theirs, authorName = "", editorial = true))

        composeRule.onAllNodesWithText("Author’s ranking", useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun theMenu_backToTheirs_actsAtOnce() {
        show(yours)
        composeRule.onNodeWithTag(CommunityListTestTags.MORE).performClick()

        composeRule.onNodeWithText("Back to Olena M.’s ranking").performClick()

        composeRule.runOnIdle { assertEquals(1, backToTheirs) }
        composeRule.onNodeWithText("Cancel").assertDoesNotExist()
    }

    @Test
    fun theMenu_startFromScratch_actsAtOnce() {
        show(yours)
        composeRule.onNodeWithTag(CommunityListTestTags.MORE).performClick()

        composeRule.onNodeWithTag(CommunityTestTags.ACTION_START_FROM_SCRATCH).performClick()

        composeRule.runOnIdle { assertEquals(1, scratch) }
        composeRule.onNodeWithText("Cancel").assertDoesNotExist()
    }

    @Test
    fun theMenu_beforeAVersion_offersNeither() {
        show(theirs)
        composeRule.onNodeWithTag(CommunityListTestTags.MORE).performClick()

        composeRule.onNodeWithTag(CommunityTestTags.ACTION_BACK_TO_THEIRS).assertDoesNotExist()
        composeRule.onNodeWithTag(CommunityTestTags.ACTION_START_FROM_SCRATCH).assertDoesNotExist()
    }

    @Test
    fun aFreshStart_isSaid_withUndo() {
        show(yours, notices = flowOf(ListNotice.StartedFromScratch(undoId = 4)))

        composeRule.onNodeWithText("All cards are back in Cards left").assertExists()
        composeRule.onNode(hasText("Undo") and !hasTestTag(CommunityListTestTags.GAME_STEP)).performClick()

        composeRule.runOnIdle { assertEquals(listOf(4L), undone) }
    }
}
