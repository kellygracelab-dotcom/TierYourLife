package com.artiuillab.tieryourlife.feature.play.presentation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.play.domain.FakeSavedGames
import com.artiuillab.tieryourlife.feature.play.domain.GameKind
import com.artiuillab.tieryourlife.feature.tier.board.play.PlayRequest
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The picker is a window of its own over the board, its scrim with it. Taken
 * away in the frame the duels are first drawn, it can leave the window before
 * they reach the screen, and the bare board shows between the two.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlayLayerTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val unranked = board(1L to emptyList(), 2L to emptyList(), POOL to (1L..6L).toList())
    private val request = PlayRequest.ownBoard(unranked)

    @Test
    fun startingAGame_keepsThePickerUp_untilTheDuelsAreDrawnUnderIt() {
        val viewModel = testPlayViewModel(FakeSavedGames(), MovingTierRepository(unranked))
        composeRule.setContent { TierYourLifeTheme { PlayLayer(request, open = true, onArranged = { _, _ -> }, onClose = {}, viewModel = viewModel) } }
        // Start stays under the games, in reach without scrolling (Codex AD23).

        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag(PlayTestTags.START).performClick()
        composeRule.mainClock.advanceTimeByFrame()

        assertEquals(1, tagged(PlayTestTags.DUEL))
        assertEquals(1, tagged(PlayTestTags.PICKER))

        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeByFrame()

        assertEquals(1, tagged(PlayTestTags.DUEL))
        assertEquals(0, tagged(PlayTestTags.PICKER))
    }

    /** Codex AD23: on the smallest phone, in Russian, Start is whole on screen without scrolling to it. */
    @Test
    @Config(qualifiers = "+ru-w320dp-h640dp")
    fun narrowPickerKeepsNewGameActionDiscoverable() {
        val viewModel = testPlayViewModel(FakeSavedGames(), MovingTierRepository(unranked))
        composeRule.setContent { TierYourLifeTheme { PlayLayer(request, open = true, onArranged = { _, _ -> }, onClose = {}, viewModel = viewModel) } }

        val start = composeRule.onNodeWithTag(PlayTestTags.START).assertIsDisplayed().getUnclippedBoundsInRoot()

        assertTrue("Start ends at ${start.bottom}", start.bottom <= 640.dp)
        assertTrue(start.top >= 0.dp)
    }

    /** Design brief of 22.12: nothing placed, nothing to warn of. */
    @Test
    fun nothingPlaced_noWarning_andSmartSaysItsCount() {
        val viewModel = testPlayViewModel(FakeSavedGames(), MovingTierRepository(unranked))
        composeRule.setContent { TierYourLifeTheme { PlayLayer(request, open = true, onArranged = { _, _ -> }, onClose = {}, viewModel = viewModel) } }

        composeRule.onNodeWithTag(PlayTestTags.PLACED_WARNING).assertDoesNotExist()
        composeRule.onNodeWithText("Progress is saved after your first pick.").assertExists()
        composeRule.onNodeWithText("Fills every tier · 15 duels, never more").assertExists()
    }

    /** Some of the game's cards are placed: those are counted, never "all", with Undo to take the game back. */
    @Test
    fun placedCards_areCounted_withUndo() {
        showPickerOver(board(1L to listOf(1L, 2L), 2L to listOf(3L), POOL to (4L..6L).toList()))

        composeRule.onNodeWithText("Play will rearrange your 3 placed cards.").assertExists()
        composeRule.onNodeWithText("Use Undo to restore your ranking.").assertExists()
    }

    @Test
    fun everyCardPlaced_saysAll() {
        showPickerOver(board(1L to listOf(1L, 2L), 2L to listOf(3L, 4L), POOL to emptyList()))

        composeRule.onNodeWithText("Play will rearrange all 4 cards.").assertExists()
    }

    /** Design brief of 22.12: Pick on the list, a tap on a card and on a letter, then the window with those cards. */
    @Test
    fun pickingOnTheList_bringsTheChosenCardsToTheWindow() {
        showPickerOver(board(1L to listOf(1L, 2L), 2L to listOf(3L), POOL to (4L..6L).toList()))
        composeRule.onNodeWithTag(PlayTestTags.CHOOSE_CARDS).performScrollTo().performClick()
        composeRule.onNodeWithTag(PlayTestTags.PICK_ON_LIST_LINK).performScrollTo().performClick()
        composeRule.onNodeWithTag(PlayTestTags.PICK_PLAY).assertIsNotEnabled()

        composeRule.onNodeWithTag(PlayTestTags.pickTier(1L)).performClick()
        composeRule.onNodeWithTag(PlayTestTags.pickCard(5L)).performClick()
        composeRule.onNodeWithTag(PlayTestTags.pickCard(5L)).assertIsOn()
        composeRule.onNodeWithTag(PlayTestTags.PICK_PLAY).assertTextContains("Play 3 cards").performClick()

        composeRule.onNodeWithTag(PlayTestTags.CHOOSE_CARDS).assertTextContains("3 chosen cards")
        composeRule.onNodeWithTag(PlayTestTags.PICK_ON_LIST).assertDoesNotExist()
    }

    private fun showPickerOver(board: TierList) {
        val viewModel = testPlayViewModel(FakeSavedGames(), MovingTierRepository(board))
        composeRule.setContent {
            TierYourLifeTheme { PlayLayer(PlayRequest.ownBoard(board), open = true, onArranged = { _, _ -> }, onClose = {}, viewModel = viewModel) }
        }
    }

    /** Design brief of 22.12: ✕ during a game is "Paused"; Keep playing goes back to the same duel. */
    @Test
    fun theCrossDuringAGame_opensPaused_andKeepPlayingReturns() {
        val viewModel = testPlayViewModel(FakeSavedGames(), MovingTierRepository(unranked))
        composeRule.setContent { TierYourLifeTheme { PlayLayer(request, open = true, onArranged = { _, _ -> }, onClose = {}, viewModel = viewModel) } }
        composeRule.onNodeWithTag(PlayTestTags.START).performClick()
        composeRule.waitForIdle()
        viewModel.duel.pick(first = true)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(PlayTestTags.QUIT).performClick()
        composeRule.waitForIdle()

        assertEquals(1, tagged(PlayTestTags.PAUSED))
        composeRule.onNodeWithText("Duel 2 of 15 · your tiers so far").assertExists()

        composeRule.onNodeWithTag(PlayTestTags.KEEP_PLAYING).performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(0, tagged(PlayTestTags.PAUSED))
        assertEquals(2, (viewModel.state.value.stage as PlayStage.Dueling).duel.number)
    }

    /** Its Discard would throw away the game being played. */
    @Test
    fun gameSaved_leavesTheScreen_onceTheGameIsPlayedOn() {
        val games = FakeSavedGames()
        val viewModel = testPlayViewModel(games, MovingTierRepository(unranked))
        composeRule.setContent { TierYourLifeTheme { PlayLayer(request, open = true, onArranged = { _, _ -> }, onClose = {}, viewModel = viewModel) } }
        composeRule.onNodeWithTag(PlayTestTags.START).performClick()
        composeRule.waitForIdle()
        viewModel.duel.pick(first = true)
        composeRule.mainClock.autoAdvance = false
        viewModel.duel.quit()
        composeRule.waitUntil(5_000) {
            composeRule.mainClock.advanceTimeByFrame()
            said("Discard") == 1
        }

        viewModel.open()
        viewModel.offers.resume()
        // Well before the message would have gone by itself.
        composeRule.mainClock.advanceTimeBy(1_000)

        assertEquals(1, tagged(PlayTestTags.DUEL))
        assertEquals(0, said("Discard"))
        viewModel.notices.discardSaved()
        assertEquals(1, games.games.size)
    }

    private fun said(text: String): Int =
        composeRule.onAllNodes(hasText(text)).fetchSemanticsNodes(atLeastOneRootRequired = false).size

    @Test
    fun theFourGames_areOnTheSheet_andStartPlaysTheOneChosen() {
        val viewModel = testPlayViewModel(FakeSavedGames(), MovingTierRepository(unranked))
        composeRule.setContent { TierYourLifeTheme { PlayLayer(request, open = true, onArranged = { _, _ -> }, onClose = {}, viewModel = viewModel) } }

        PlayGames.forEach { composeRule.onNodeWithTag(PlayTestTags.game(it)).assertExists() }
        composeRule.onNodeWithTag(PlayTestTags.game(GameKind.Smart)).assertIsSelected()
        composeRule.onNodeWithTag(PlayTestTags.game(GameKind.Hill)).performScrollTo().performClick()
        composeRule.onNodeWithTag(PlayTestTags.game(GameKind.Hill)).assertIsSelected()
        composeRule.onNodeWithTag(PlayTestTags.START).assertTextContains("King of the hill", substring = true)
        composeRule.onNodeWithTag(PlayTestTags.START).performClick()
        composeRule.waitForIdle()

        val duel = (viewModel.state.value.stage as PlayStage.Dueling).duel
        assertEquals(GameKind.Hill, duel.kind)
        assertEquals(5, duel.total)
    }

    private fun tagged(tag: String): Int =
        composeRule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes(atLeastOneRootRequired = false).size
}
