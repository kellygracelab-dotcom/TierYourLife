package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.InMemoryBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.LocalBoardLayoutMemory
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailActions
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailScreenContent
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The pool ranked one card at a time: a tier's button, Skip, a card picked on the board, Undo, the end. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class OneByOneTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val moves = mutableListOf<Triple<Long, Long, Int>>()
    private val memory = InMemoryBoardLayoutMemory()
    private var list by mutableStateOf(board(poolCards = 3))

    @Test
    fun theSwitch_bringsUpThePoolsFirstCard_andATiersButtonSendsItToThatTiersEnd() {
        setBoard()
        composeRule.onNodeWithTag(TierDetailTestTags.ONE_BY_ONE_TOGGLE).performClick()
        assert(memory.oneCardAtATime)
        current("Card 0")

        composeRule.onNodeWithTag(TierDetailTestTags.oneByOneTier(TIER_A)).performClick()

        assertEquals(listOf(Triple(POOL_FIRST, TIER_A, 1)), moves)
        current("Card 1")
    }

    @Test
    fun skip_leavesThePoolAsItIs_andAfterTheLastCardComesBackToTheFirst() {
        memory.oneCardAtATime = true
        setBoard()

        repeat(2) { composeRule.onNodeWithTag(TierDetailTestTags.ONE_BY_ONE_SKIP).performClick() }
        current("Card 2")
        composeRule.onNodeWithTag(TierDetailTestTags.ONE_BY_ONE_SKIP).performClick()

        current("Card 0")
        assertEquals(emptyList<Triple<Long, Long, Int>>(), moves)
    }

    @Test
    fun aPlacedCardTapped_comesUpPicked_andGoesToThePoolsEnd() {
        memory.oneCardAtATime = true
        setBoard()

        composeRule.onNodeWithTag(TierDetailTestTags.tile(RANKED)).performClick()
        current("Ranked")
        composeRule.onNodeWithTag(TierDetailTestTags.ONE_BY_ONE_TO_POOL).performClick()

        assertEquals(listOf(Triple(RANKED, POOL, 3)), moves)
        current("Card 0")
    }

    @Test
    fun undo_putsThePlacedCardBackWhereItWas() {
        memory.oneCardAtATime = true
        setBoard()
        composeRule.onNodeWithTag(TierDetailTestTags.oneByOneTier(TIER_B)).performClick()

        composeRule.onNodeWithTag(TierDetailTestTags.ONE_BY_ONE_UNDO).performClick()

        assertEquals(listOf(Triple(POOL_FIRST, TIER_B, 0), Triple(POOL_FIRST, POOL, 0)), moves)
        current("Card 0")
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun theSecondDigit_sendsTheCardToTheSecondTier() {
        memory.oneCardAtATime = true
        setBoard()

        composeRule.onNodeWithTag(TierDetailTestTags.ONE_BY_ONE_PANEL).performKeyInput { pressKey(Key.Two) }

        assertEquals(listOf(Triple(POOL_FIRST, TIER_B, 0)), moves)
    }

    @Test
    @Config(qualifiers = "+land")
    fun inTheColumnBesideTheRows_theSwitchShowsThePanelInsteadOfTheCards() {
        setBoard()
        composeRule.onNodeWithTag(TierDetailTestTags.POOL_COLUMN).assertExists()

        composeRule.onNodeWithTag(TierDetailTestTags.ONE_BY_ONE_TOGGLE).performClick()

        current("Card 0")
        composeRule.onNodeWithTag(TierDetailTestTags.tile(POOL_FIRST)).assertDoesNotExist()
        composeRule.onNodeWithTag(TierDetailTestTags.oneByOneTier(TIER_A)).performClick()
        assertEquals(listOf(Triple(POOL_FIRST, TIER_A, 1)), moves)
    }

    @Test
    fun onAPhone_theCardsNameAndWhatIsLeftStandBesideIt() {
        memory.oneCardAtATime = true
        setBoard()

        composeRule.onNodeWithTag(TierDetailTestTags.ONE_BY_ONE_NAME).assertTextEquals("Card 0")
        composeRule.onNodeWithTag(TierDetailTestTags.POOL_COUNT, useUnmergedTree = true).assertTextEquals("3 cards left")
        composeRule.onNodeWithTag(TierDetailTestTags.tile(RANKED)).assertIsDisplayed()
    }

    @Test
    fun theTierButtons_takeAsFewEvenRowsAsSixToARowAllows() {
        assertEquals(TierButtonLayout(rows = 1, perRow = 5), tierButtonRows(5))
        assertEquals(TierButtonLayout(rows = 1, perRow = 6), tierButtonRows(6))
        assertEquals(TierButtonLayout(rows = 2, perRow = 4), tierButtonRows(7))
        assertEquals(TierButtonLayout(rows = 3, perRow = 5), tierButtonRows(13))
    }

    @Test
    fun aShortColumn_takesHeightFromTheCard_beforeTheButtons() {
        assertEquals(100.dp, columnCardHeight(400.dp, tierRows = 1))
        assertEquals(80.dp, columnCardHeight(192.dp, tierRows = 1))
        assertEquals(56.dp, columnCardHeight(150.dp, tierRows = 2))
        assertEquals(100.dp, columnCardHeight(Dp.Infinity, tierRows = 1))
    }

    @Test
    fun anEmptyPool_saysEveryCardIsPlaced_andExitGoesBackToDragging() {
        memory.oneCardAtATime = true
        list = board(poolCards = 0)
        setBoard()

        composeRule.onNodeWithTag(TierDetailTestTags.POOL_TOGGLE).performClick()
        composeRule.onNodeWithTag(TierDetailTestTags.ONE_BY_ONE_EXIT).performClick()

        assertFalse(memory.oneCardAtATime)
        composeRule.onNodeWithTag(TierDetailTestTags.ONE_BY_ONE_PANEL).assertDoesNotExist()
    }

    // UX review 23.12, item 7: nothing left in the tray says so in one line, offers no One by one, and Add is a plus.
    @Test
    fun aCompletedTray_saysAllPlaced_withoutTheSwitch() {
        list = board(poolCards = 0)
        setBoard()

        composeRule.onNodeWithTag(TierDetailTestTags.POOL_COUNT, useUnmergedTree = true).assertTextEquals("All placed")
        composeRule.onNodeWithTag(TierDetailTestTags.ONE_BY_ONE_TOGGLE).assertDoesNotExist()
        composeRule.onNodeWithTag(TierDetailTestTags.ADD_CHIP).assertIsDisplayed()
    }

    // Designer, 23.12: under a tablet's rows too there is nothing to go through; a card back in the pool brings the switch back.
    @Test
    @Config(qualifiers = "w800dp-h1280dp-mdpi")
    fun aTabletsCompletedPool_hasNoSwitch_untilACardIsBack() {
        list = board(poolCards = 0)
        setBoard()
        composeRule.onNodeWithTag(TierDetailTestTags.ONE_BY_ONE_TOGGLE).assertDoesNotExist()

        composeRule.runOnIdle { move(RANKED, POOL, 0) }
        composeRule.onNodeWithTag(TierDetailTestTags.ONE_BY_ONE_TOGGLE).assertIsDisplayed()
    }

    // Codex AU04: a new board with no cards showed "0 cards" and "All placed" together.
    @Test
    fun emptyBoardIsNotAnnouncedAsCompleted() {
        list = board(poolCards = 0, ranked = 0)
        setBoard()

        composeRule.onAllNodesWithText("All placed", useUnmergedTree = true).assertCountEquals(0)
        composeRule.onNodeWithTag(TierDetailTestTags.ONE_BY_ONE_TOGGLE).assertDoesNotExist()
        composeRule.onNodeWithTag(TierDetailTestTags.ADD_CHIP).assertIsDisplayed()
    }

    @Test
    fun aBoardWithOneCardLeft_isNotCompletedEither() {
        list = board(poolCards = 1, ranked = 0)
        setBoard()

        composeRule.onAllNodesWithText("All placed", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun aTrayWithCards_keepsItsCountAndTheSwitch() {
        setBoard()

        composeRule.onNodeWithTag(TierDetailTestTags.ONE_BY_ONE_TOGGLE).assertIsDisplayed()
        composeRule.onNodeWithTag(TierDetailTestTags.POOL_COUNT, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onAllNodesWithText("All placed", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun newlyAddedCardIsShownFirst_andSkipReturnsToPoolOrder() {
        val state = OneByOne { _, _, _ -> }
        val cards = list.tiers.first { it.isPool }.items
        state.showAdded(cards.last().id)
        assertEquals(cards.last(), state.current(list))
        state.skip(list, cards.last())
        assertEquals(cards.first(), state.current(list))
    }

    private fun current(title: String) {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(TierDetailTestTags.ONE_BY_ONE_CARD).assertContentDescriptionEquals(title)
    }

    private fun setBoard() {
        composeRule.setContent {
            CompositionLocalProvider(LocalBoardLayoutMemory provides memory) {
                TierYourLifeTheme {
                    TierDetailScreenContent(
                        state = TierDetailUiState.Success(list),
                        actions = TierDetailActions(onMoveItem = ::move),
                    )
                }
            }
        }
    }

    private fun move(itemId: Long, toTierId: Long, toPosition: Int) {
        moves += Triple(itemId, toTierId, toPosition)
        val item = list.tiers.flatMap { it.items }.first { it.id == itemId }
        val without = list.tiers.map { tier -> tier.copy(items = tier.items.filterNot { it.id == itemId }) }
        list = list.copy(
            tiers = without.map { tier ->
                if (tier.id == toTierId) tier.copy(items = tier.items.toMutableList().apply { add(toPosition.coerceAtMost(size), item) }) else tier
            },
        )
    }

    private fun board(poolCards: Int, ranked: Int = 1) = TierList(
        id = 1,
        title = "Films",
        tiers = listOf(
            tier(TIER_A, "S", List(ranked) { TierItem(id = RANKED + it, title = "Ranked", imageUrl = null) }),
            tier(TIER_B, "A", emptyList()),
            tier(POOL, "Pool", List(poolCards) { TierItem(id = POOL_FIRST + it, title = "Card $it", imageUrl = null) }, isPool = true),
        ),
    )

    private fun tier(id: Long, label: String, items: List<TierItem>, isPool: Boolean = false) =
        Tier(id = id, label = label, colorLight = "#000000", colorDark = "#000000", items = items, isPool = isPool)

    private companion object {
        const val TIER_A = 1L
        const val TIER_B = 2L
        const val RANKED = 100L
        const val POOL = 6L
        const val POOL_FIRST = 200L
    }
}
