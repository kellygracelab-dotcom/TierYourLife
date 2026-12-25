package com.artiuillab.tieryourlife.feature.tier.board

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.artiuillab.tieryourlife.feature.tier.domain.lists.withItemMoved
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EditorPoolGestureTest : TierDetailScreenTestBase() {
    @Test
    fun holdingAndMovingInThePoolKeepsTheBoardStill_butItsOwnEdgeScrolls() {
        val tiers = (1L..25L).map { tier(it, "Tier $it", emptyList()) }
        val pool = tier(100, "Pool", listOf(item(500, "Card")), isPool = true)
        setScreen(TierDetailUiState.Success((tiers + pool).asTierList()))
        val card = tileBounds(500).center
        val list = composeRule.onNodeWithTag(TierDetailTestTags.TIER_LIST)
        val bounds = list.fetchSemanticsNode().boundsInRoot
        fun scroll() = list.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        val start = scroll()
        val root = composeRule.onRoot()
        composeRule.mainClock.autoAdvance = false
        try {
            root.performTouchInput {
                down(card)
                advanceEventTime(600)
                moveTo(card + Offset(0f, -2f))
            }
            composeRule.mainClock.advanceTimeBy(700)
            composeRule.onNodeWithTag(TierDetailTestTags.FLOATING_DRAG_TILE).assertExists()
            assertEquals("while holding the pool card", start, scroll(), 0f)
            root.performTouchInput { moveTo(Offset(bounds.center.x, card.y)) }
            composeRule.mainClock.advanceTimeBy(700)
            assertEquals("while moving along the pool", start, scroll(), 0f)
            root.performTouchInput { moveTo(Offset(bounds.center.x, bounds.bottom - 3f)) }
            composeRule.mainClock.advanceTimeBy(900)
            assertTrue("the board's bottom edge scrolls", scroll() > start)
            root.performTouchInput { moveTo(Offset(bounds.center.x, card.y)) }
            composeRule.mainClock.advanceTimeBy(32)
            val returned = scroll()
            composeRule.mainClock.advanceTimeBy(700)
            assertEquals("back inside the pool", returned, scroll(), 0f)
            root.performTouchInput { up() }
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun tapRankedCardThenFoldedEmptyPool_returnsAndUndoesAtTheOriginalIndex() {
        checkTapAndUndo(empty = true)
    }

    @Test
    fun tapRankedCardThenOpenPoolBackground_appendsAfterExistingCardsAndUndoes() {
        checkTapAndUndo(empty = false)
    }

    @Test
    fun lastDropFoldsOnlyAfterSave_andUndoReopensTheFirstCard() {
        val ranked = (1L..20L).map { tier(it, "Tier $it", emptyList()) }
        val initial = (ranked + tier(100, "Pool", listOf(item(500, "Last")), isPool = true)).asTierList()
        val state = mutableStateOf(TierDetailUiState.Success(initial))
        composeRule.setContent {
            BoardTestTheme {
                TierDetailScreenContent(
                    state = state.value,
                    actions = TierDetailActions(onMoveItem = { id, to, index ->
                        state.value = state.value.copy(list = state.value.list.withItemMoved(id, to, index))
                    }),
                )
            }
        }
        val items = composeRule.onNodeWithTag(TierDetailTestTags.POOL_ITEMS)
        val tile = TierDetailTestTags.tile(500)
        val root = composeRule.onRoot()
        val from = tileBounds(500).center
        root.performTouchInput {
            down(from)
            advanceEventTime(600)
            moveTo(from + Offset(0f, -2f))
            cancel()
        }
        items.assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(initial, state.value.list) }

        dragTile(tile, TierDetailTestTags.tierRow(1), horizontalBias = 0.6f)
        composeRule.runOnIdle { assertEquals(listOf(500L), state.value.list.tiers.first().items.map { it.id }) }
        items.assertIsDisplayed()
        composeRule.runOnIdle { state.value = TierDetailUiState.Success(state.value.list) }
        items.assertDoesNotExist()
        val undo = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.tier_detail_snackbar_undo)
        composeRule.onNodeWithText(undo).performTouchInput { click() }
        composeRule.runOnIdle {
            assertEquals(initial, state.value.list)
            state.value = TierDetailUiState.Success(state.value.list)
        }
        composeRule.onNodeWithTag(tile).assertIsDisplayed()
    }

    @Test
    fun aFailedFinalMoveKeepsTheTrayOpen_andItStaysManuallyOpenWhenEmpty() {
        val ranked = listOf(tier(1, "S", listOf(item(10, "Ranked"))))
        val initial = (ranked + tier(100, "Pool", listOf(item(500, "Last")), isPool = true)).asTierList()
        val state = mutableStateOf(TierDetailUiState.Success(initial))
        composeRule.setContent {
            BoardTestTheme {
                TierDetailScreenContent(
                    state = state.value,
                    actions = TierDetailActions(
                        openPoolAtStart = true,
                        onMoveItem = { id, to, index ->
                            state.value = state.value.copy(list = state.value.list.withItemMoved(id, to, index))
                        },
                    ),
                )
            }
        }
        dragTile(TierDetailTestTags.tile(500), TierDetailTestTags.tierRow(1), 0.7f)
        composeRule.runOnIdle { state.value = TierDetailUiState.Success(initial) }
        composeRule.onNodeWithTag(TierDetailTestTags.tile(500)).assertIsDisplayed()
        val finished = initial.withItemMoved(500, 1, 1)
        composeRule.runOnIdle { state.value = TierDetailUiState.Success(finished) }
        val items = composeRule.onNodeWithTag(TierDetailTestTags.POOL_ITEMS)
        items.assertDoesNotExist()
        composeRule.onNodeWithTag(TierDetailTestTags.POOL_TOGGLE).performTouchInput { click(Offset(centerX, 8.dp.toPx())) }
        composeRule.runOnIdle { state.value = TierDetailUiState.Success(finished.copy(title = "Changed")) }
        items.assertIsDisplayed()
        composeRule.onNodeWithTag(TierDetailTestTags.tile(10)).performTouchInput { click() }
        items.performTouchInput { click() }
        composeRule.runOnIdle {
            assertEquals(listOf(10L), state.value.list.tiers.last().items.map { it.id })
            assertEquals(listOf(500L), state.value.list.tiers.first().items.map { it.id })
        }
    }

    @Test
    fun returningToAManuallyFoldedNonemptyPoolKeepsItsOrderAndFold() {
        checkTapAndUndo(empty = false, folded = true)
    }

    private fun checkTapAndUndo(empty: Boolean, folded: Boolean = empty) {
        val ranked = tier(1, "S", listOf(item(11, "First"), item(12, "Second").copy(imageUrl = "https://img.invalid/12.jpg"), item(13, "Third")))
        val pool = tier(100, "Pool", if (empty) emptyList() else listOf(item(50, "Unranked")), isPool = true)
        val original = (listOf(ranked) + (2L..20L).map { tier(it, "Tier $it", emptyList()) } + pool).asTierList()
        val board = mutableStateOf(original)
        val moves = mutableListOf<Triple<Long, Long, Int>>()
        var addTaps = 0
        composeRule.setContent {
            BoardTestTheme {
                TierDetailScreenContent(
                    state = TierDetailUiState.Success(board.value),
                    actions = TierDetailActions(
                        onAddClick = { addTaps++ },
                        onMoveItem = { id, target, index ->
                            moves += Triple(id, target, index)
                            board.value = board.value.withItemMoved(id, target, index)
                        },
                    ),
                )
            }
        }
        val items = composeRule.onNodeWithTag(TierDetailTestTags.POOL_ITEMS)
        val toggle = composeRule.onNodeWithTag(TierDetailTestTags.POOL_TOGGLE)
        if (folded && !empty) toggle.performTouchInput { click(Offset(centerX, 8.dp.toPx())) }
        composeRule.onNodeWithTag(TierDetailTestTags.ADD_CHIP).performTouchInput { click() }
        composeRule.onNodeWithTag(TierDetailTestTags.tile(12)).performTouchInput { click() }
        // The head returns the picked card, its button does not: it only shows the picture.
        composeRule.onNodeWithTag(TierDetailTestTags.VIEW_PICTURE).performTouchInput { click() }
        composeRule.onNodeWithTag(TierDetailTestTags.PICTURE_CLOSE).performTouchInput { click() }
        composeRule.onNodeWithTag(TierDetailTestTags.PICTURE_VIEWER).assertDoesNotExist()
        composeRule.runOnIdle {
            assertEquals(1, addTaps)
            assertEquals(original, board.value)
        }
        if (folded) {
            items.assertDoesNotExist()
            toggle.performTouchInput { click(Offset(centerX, 8.dp.toPx())) }
            if (empty) items.assertIsDisplayed() else items.assertDoesNotExist()
        } else {
            items.performTouchInput { click(Offset(width * 0.9f, centerY)) }
            items.assertIsDisplayed()
        }
        composeRule.runOnIdle {
            assertEquals(listOf(Triple(12L, 100L, pool.items.size)), moves)
            assertEquals(pool.items.map { it.id } + 12L, board.value.tiers.last().items.map { it.id })
            assertEquals(listOf(11L, 13L), board.value.tiers.first().items.map { it.id })
        }
        val undo = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.tier_detail_snackbar_undo)
        composeRule.onNodeWithText(undo).performTouchInput { click() }
        composeRule.runOnIdle {
            assertEquals(Triple(12L, 1L, 1), moves.last())
            assertEquals(original, board.value)
        }
        if (folded) items.assertDoesNotExist() else items.assertIsDisplayed()
        toggle.performTouchInput { click(Offset(centerX, 8.dp.toPx())) }
        if (folded) items.assertIsDisplayed() else items.assertDoesNotExist()
    }
}
