package com.artiuillab.tieryourlife.feature.tier.board

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The pool is a sheet: open where there is ranking to do, folded where there is not, and a tap switches. */
@RunWith(AndroidJUnit4::class)
class TierDetailPoolSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun anOwnBoardWithCardsLeftToRank_opensWithThePoolOut() {
        setScreen(board(unranked = 2), readOnly = false)

        composeRule.onNodeWithTag(TierDetailTestTags.POOL_ITEMS).assertIsDisplayed()

        // By the handle: the middle of an own pool's head is the One at a time switch.
        composeRule.onNodeWithTag(TierDetailTestTags.POOL_TOGGLE).performTouchInput { click(Offset(centerX, 8.dp.toPx())) }

        composeRule.onNodeWithTag(TierDetailTestTags.POOL_ITEMS).assertDoesNotExist()
        composeRule.onNodeWithTag(TierDetailTestTags.ADD_CHIP).assertIsDisplayed()
    }

    @Test
    fun aReadersPool_startsFolded_andOpensOnATap() {
        setScreen(board(unranked = 2), readOnly = true)

        composeRule.onNodeWithTag(TierDetailTestTags.POOL_ITEMS).assertDoesNotExist()
        composeRule.onNodeWithTag(TierDetailTestTags.POOL_PANEL).assertIsDisplayed()

        composeRule.onNodeWithTag(TierDetailTestTags.POOL_TOGGLE).performClick()

        composeRule.onNodeWithTag(TierDetailTestTags.POOL_ITEMS).assertIsDisplayed()
    }

    @Test
    fun anEmptyPool_startsFolded_withTheAddChipStillInReach() {
        setScreen(board(unranked = 0), readOnly = false)

        composeRule.onNodeWithTag(TierDetailTestTags.POOL_ITEMS).assertDoesNotExist()
        composeRule.onNodeWithTag(TierDetailTestTags.ADD_CHIP).assertIsDisplayed()
    }

    @Test
    fun firstEmptyBoardStartsOpen_andTheUserCanFoldIt() {
        val blank = board(unranked = 0).let { list -> list.copy(tiers = list.tiers.map { it.copy(items = emptyList()) }) }
        setScreen(blank, readOnly = false, firstBoard = true)
        composeRule.onNodeWithTag(TierDetailTestTags.POOL_ITEMS).assertIsDisplayed()
        tapHandle()
        composeRule.onNodeWithTag(TierDetailTestTags.POOL_ITEMS).assertDoesNotExist()
    }

    @Test
    fun foldedPoolShowsTheInsertedBatch_andTheFirstNewCardCanBeDragged() {
        val list = mutableStateOf(board(unranked = 18))
        val added = mutableStateOf<Long?>(null)
        var taps = 0
        var moved: Pair<Long, Long>? = null
        composeRule.setContent {
            BoardTestTheme {
                TierDetailScreenContent(
                    state = TierDetailUiState.Success(list.value),
                    actions = TierDetailActions(
                        onAddClick = { taps++ },
                        onMoveItem = { id, to, _ -> moved = id to to },
                        addedPoolCard = added.value,
                        onPoolCardShown = { added.value = null },
                    ),
                )
            }
        }
        tapHandle()
        composeRule.onNodeWithTag(TierDetailTestTags.ADD_CHIP).performClick()
        composeRule.runOnIdle { assertEquals(1, taps) }
        composeRule.onNodeWithTag(TierDetailTestTags.POOL_ITEMS).assertDoesNotExist()
        // The insertion response can precede the Room reload. Until the IDs arrive, the pool is untouched.
        composeRule.runOnIdle { added.value = 118L }
        composeRule.onNodeWithTag(TierDetailTestTags.POOL_ITEMS).assertDoesNotExist()
        composeRule.runOnIdle { list.value = board(unranked = 20) }
        val card = composeRule.onNodeWithTag(TierDetailTestTags.tile(118))
        card.assertIsDisplayed()
        val from = card.fetchSemanticsNode().boundsInRoot.center
        val to = composeRule.onNodeWithTag(TierDetailTestTags.tierRow(1)).fetchSemanticsNode().boundsInRoot.center
        composeRule.onRoot().performTouchInput {
            down(from)
            advanceEventTime(250)
            moveTo(from + Offset(2f, 0f))
            moveTo(to, delayMillis = 40)
            up()
        }
        composeRule.runOnIdle { assertEquals(118L to 1L, moved) }
        tapHandle()
        composeRule.onNodeWithTag(TierDetailTestTags.POOL_ITEMS).assertDoesNotExist()
    }

    private fun tapHandle() {
        composeRule.onNodeWithTag(TierDetailTestTags.POOL_TOGGLE).performTouchInput { click(Offset(centerX, 8.dp.toPx())) }
    }

    private fun setScreen(list: TierList, readOnly: Boolean, firstBoard: Boolean = false) {
        composeRule.setContent {
            BoardTestTheme {
                TierDetailScreenContent(
                    state = TierDetailUiState.Success(list),
                    actions = TierDetailActions(openPoolAtStart = firstBoard),
                    readOnly = readOnly,
                )
            }
        }
    }

    private fun board(unranked: Int) = TierList(
        id = 1,
        title = "Sci-fi films",
        tiers = listOf(
            Tier(id = 1, label = "S", colorLight = "#B03A32", colorDark = "#F1948C", items = listOf(TierItem(1, "Arrival", null))),
            Tier(
                id = -1,
                label = "Unranked",
                colorLight = "#DAD7E0",
                colorDark = "#46464F",
                items = List(unranked) { TierItem(100L + it, "Card $it", null) },
                isPool = true,
            ),
        ),
    )
}
