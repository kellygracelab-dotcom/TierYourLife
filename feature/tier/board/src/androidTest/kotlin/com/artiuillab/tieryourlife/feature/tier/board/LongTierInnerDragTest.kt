package com.artiuillab.tieryourlife.feature.tier.board

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.artiuillab.tieryourlife.feature.tier.domain.lists.withItemMoved
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** CT-006: a card carried inside one long tier lands where its slot was, not back home. */
@RunWith(AndroidJUnit4::class)
class LongTierInnerDragTest : TierDetailScreenTestBase() {

    private val state = mutableStateOf(board())

    private fun board() = listOf(
        tier(1, "S", List(CARDS) { item(1000L + it, "S $it") }),
        tier(2, "A", List(20) { item(2000L + it, "A $it") }),
    ).asTierList()

    private fun setScreen() {
        composeRule.setContent {
            BoardTestTheme {
                TierDetailScreenContent(
                    state = TierDetailUiState.Success(state.value),
                    actions = TierDetailActions(onMoveItem = { id, to, at -> state.value = state.value.withItemMoved(id, to, at) }),
                )
            }
        }
    }

    private fun positionOf(id: Long) = state.value.tiers.single { it.id == 1L }.items.indexOfFirst { it.id == id }

    /** Its place on the whole board, top to bottom: holding at an edge may carry it into the next tier. */
    private fun placeOnBoard(id: Long) = state.value.tiers.flatMap { it.items }.indexOfFirst { it.id == id }

    /** Lifts [id], walks the finger to [to] a few pixels a frame, waits there and lets go. */
    private fun carry(id: Long, to: Offset, holdMillis: Long = 0) {
        val from = tileBounds(id).center
        val root = composeRule.onRoot()
        root.performTouchInput {
            down(from)
            advanceEventTime(600)
            moveTo(from + Offset(2f, 0f))
        }
        composeRule.waitForIdle()
        val steps = 40
        repeat(steps) { step ->
            val at = from + (to - from) * ((step + 1) / steps.toFloat())
            root.performTouchInput { moveTo(at, delayMillis = 16) }
            composeRule.waitForIdle()
        }
        var waited = 0L
        while (waited < holdMillis) {
            composeRule.mainClock.advanceTimeBy(16)
            root.performTouchInput { moveTo(to, delayMillis = 16) }
            waited += 16
        }
        composeRule.waitForIdle()
        root.performTouchInput { up() }
        composeRule.waitForIdle()
    }

    @Test
    fun aCardFromTheBottomCarriedUpSeveralLines_staysWhereItWasLetGo() {
        setScreen()
        val lifted = 1000L + CARDS - 2
        val columns = columns()
        bringIntoLowerHalf(lifted)
        val start = tileBounds(lifted)
        val to = Offset(start.center.x, start.center.y - start.height * 3.1f)
        val target = (CARDS - 2) - 3 * columns
        carry(lifted, to)
        assertEquals("lifted at ${CARDS - 2}, carried three lines up", target, positionOf(lifted))
    }

    @Test
    fun aCardFromTheTopCarriedDownSeveralLines_staysWhereItWasLetGo() {
        setScreen()
        val lifted = 1001L
        val start = tileBounds(lifted)
        val columns = columns()
        val to = Offset(start.center.x, start.center.y + start.height * 3.1f)
        carry(lifted, to)
        assertEquals("lifted at 1, carried three lines down", 1 + 3 * columns, positionOf(lifted))
    }

    private fun columns(): Int {
        val first = tileBounds(1000L)
        return (1..20).first { tileBounds(1000L + it).top > first.top + 1f }
    }

    /** Scrolls the board until [id]'s line sits in the lower half of the rows. */
    private fun bringIntoLowerHalf(id: Long) {
        val list = composeRule.onNodeWithTag(TierDetailTestTags.TIER_LIST)
        val viewport = list.fetchSemanticsNode().boundsInRoot
        repeat(200) {
            val y = runCatching { tileBounds(id).center.y }.getOrNull()
            if (y != null && y in viewport.center.y..(viewport.bottom - viewport.height * .1f)) return
            val step = if (y != null && y < viewport.center.y) -viewport.height * .2f else viewport.height * .4f
            list.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, step) }
        }
        error("card $id never reached the lower half")
    }

    @Test
    fun aCardCarriedToTheTopEdge_ridesTheAutoscrollAndLandsUpThere() {
        setScreen()
        val lifted = 1000L + CARDS - 2
        bringIntoLowerHalf(lifted)
        val viewport = composeRule.onNodeWithTag(TierDetailTestTags.TIER_LIST).fetchSemanticsNode().boundsInRoot
        carry(lifted, Offset(tileBounds(lifted).center.x, viewport.top + 6f), holdMillis = 1500)
        val landed = placeOnBoard(lifted)
        assertTrue("the autoscroll carried it well above where it was lifted: $landed", landed in 0 until CARDS - 40)
    }

    @Test
    fun aCardCarriedToTheBottomEdge_ridesTheAutoscrollAndLandsDownThere() {
        setScreen()
        val lifted = 1001L
        val viewport = composeRule.onNodeWithTag(TierDetailTestTags.TIER_LIST).fetchSemanticsNode().boundsInRoot
        carry(lifted, Offset(tileBounds(lifted).center.x, viewport.bottom - 6f), holdMillis = 1500)
        val landed = placeOnBoard(lifted)
        assertTrue("the autoscroll carried it well below where it was lifted: $landed", landed > 40)
    }

    private companion object {
        const val CARDS = 228
    }
}
