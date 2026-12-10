package com.artiuillab.tieryourlife.feature.tier.board.components.drag

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailActions
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailScreenContent
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListDisplayMode
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Codex AD29: a card carried along a sideways tier of two thousand cards lands where it would in a short one. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class LongStripDropTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val moves = mutableListOf<Triple<Long, Long, Int>>()

    @Test
    fun aCardCarriedRight_landsWhereItWouldInAShortRow() = sameAsInAShortRow(from = 0, past = 4) { it.left + 50f }

    @Test
    fun aCardCarriedLeft_landsWhereItWouldInAShortRow() = sameAsInAShortRow(from = 5, past = 1) { it.right - 50f }

    @Test
    fun farIntoTheRow_itLandsThereCountedFromTheRowsStart() {
        setBoard()
        val short = carry(SHORT, from = 5, past = 1) { it.right - 50f }
        composeRule.onNodeWithTag(TierDetailTestTags.tierItems(LONG)).performScrollToIndex(FAR)
        composeRule.waitForIdle()

        val long = carry(LONG, from = FAR + 5, past = FAR + 1) { it.right - 50f }

        assertEquals(FAR + short, long)
    }

    @Test
    fun rightToLeft_aCardCarriedTowardsTheStart_landsWhereItWouldInAShortRow() =
        sameAsInAShortRow(from = 5, past = 1, direction = LayoutDirection.Rtl) { it.left + 50f }

    /** The same carry along the first cards of a short row and of a long one ends in the same place. */
    private fun sameAsInAShortRow(from: Int, past: Int, direction: LayoutDirection = LayoutDirection.Ltr, x: (Rect) -> Float) {
        setBoard(direction)
        val short = carry(SHORT, from, past, x)
        val long = carry(LONG, from, past, x)

        assertEquals(short, long)
        assertEquals(listOf(SHORT, LONG), moves.map { it.second })
    }

    /** Lifts card [from] of [tier], carries it to [x] across card [past] as laid out once lifted, drops it: where it landed. */
    private fun carry(tier: Long, from: Int, past: Int, x: (Rect) -> Float): Int {
        lift(tile(tier, from))
        val target = bounds(tile(tier, past))
        moveTo(Offset(x(target), target.center.y))
        drop()
        return moves.last().third
    }

    private fun lift(tag: String) {
        composeRule.onNodeWithTag(tag).performTouchInput {
            down(center)
            advanceEventTime(HOLD)
            moveBy(Offset(0f, 30f))
            advanceEventTime(16)
        }
        composeRule.onNodeWithTag(TierDetailTestTags.FLOATING_DRAG_TILE).assertExists()
    }

    private fun moveTo(rootPoint: Offset) {
        composeRule.onRoot().performTouchInput {
            moveTo(rootPoint)
            advanceEventTime(16)
        }
        composeRule.waitForIdle()
    }

    private fun drop() {
        composeRule.onRoot().performTouchInput { up() }
        composeRule.waitForIdle()
    }

    private fun tile(tier: Long, index: Int) = TierDetailTestTags.tile(tier * TIER_IDS + index)

    private fun bounds(tag: String): Rect = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    private fun setBoard(direction: LayoutDirection = LayoutDirection.Ltr) {
        val list = TierList(
            id = 1,
            title = "Films",
            displayMode = TierListDisplayMode.HORIZONTAL_SCROLL,
            tiers = listOf(
                strip(SHORT, cards = 12),
                strip(LONG, cards = CARDS),
                Tier(id = POOL, label = "Pool", colorLight = "#000000", colorDark = "#000000", items = emptyList(), isPool = true),
            ),
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                TierYourLifeTheme {
                    TierDetailScreenContent(
                        state = TierDetailUiState.Success(list),
                        actions = TierDetailActions(onMoveItem = { id, tier, at -> moves += Triple(id, tier, at) }),
                    )
                }
            }
        }
    }

    private fun strip(id: Long, cards: Int) = Tier(
        id = id,
        label = "T$id",
        colorLight = "#000000",
        colorDark = "#000000",
        items = List(cards) { TierItem(id = id * TIER_IDS + it, title = "Card $it", imageUrl = null) },
    )

    private companion object {
        const val SHORT = 1L
        const val LONG = 2L
        const val POOL = 6L
        const val TIER_IDS = 10_000L
        const val CARDS = 2_000
        const val FAR = 1_000
        const val HOLD = 250L
    }
}
