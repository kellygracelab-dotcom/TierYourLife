package com.artiuillab.tieryourlife.feature.tier.board

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.artiuillab.tieryourlife.feature.tier.domain.lists.withItemMoved
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * CT-006 as Danylo's board has it: S first and up to five lines short, about 260 cards under it. The
 * finger carrying a card comes to rest before it lets go, and the board stays where it was meanwhile.
 * S is cut to what the screen shows with A's first line under it, so a small screen holds it too.
 */
@RunWith(AndroidJUnit4::class)
class TopEdgeDragTest : TierDetailScreenTestBase() {

    private val state = mutableStateOf(board(sCards = MAX_S_CARDS))
    private var sCards = MAX_S_CARDS

    private fun board(sCards: Int) = (
        listOf("S" to sCards, "A" to 50, "B" to 50, "C" to 50, "D" to 50, "E" to 34).mapIndexed { index, (label, count) ->
            tier(index + 1L, label, List(count) { item((index + 1) * 1000L + it, "$label $it") })
        } + tier(100, "Pool", emptyList(), isPool = true)
        ).asTierList()

    private fun viewport(): Rect = composeRule.onNodeWithTag(TierDetailTestTags.TIER_LIST).fetchSemanticsNode().boundsInRoot

    private fun setScreen() {
        composeRule.setContent {
            BoardTestTheme {
                TierDetailScreenContent(
                    state = TierDetailUiState.Success(state.value),
                    actions = TierDetailActions(onMoveItem = { id, to, at -> state.value = state.value.withItemMoved(id, to, at) }),
                )
            }
        }
        val first = tileBounds(1000L)
        val perLine = (1001L until 1000L + MAX_S_CARDS).takeWhile { tileBounds(it).top == first.top }.size + 1
        val lineHeight = tileBounds(1000L + perLine).top - first.top
        val linesShown = ((viewport().bottom - first.top) / lineHeight).toInt()
        sCards = perLine * (linesShown - 2).coerceIn(1, MAX_S_LINES)
        state.value = board(sCards)
        composeRule.waitForIdle()
    }

    private val gattaca get() = 1000L + sCards - 1

    private fun tierOf(id: Long) = state.value.tiers.single { tier -> tier.items.any { it.id == id } }

    private fun placeIn(tierId: Long, id: Long) = state.value.tiers.single { it.id == tierId }.items.indexOfFirst { it.id == id }

    /** Lifts [id], walks the finger to [to] a frame at a time, rests it there for about a second, trembles and lets go. */
    private fun carryAndRest(id: Long, to: Offset) {
        val from = tileBounds(id).center
        val root = composeRule.onRoot()
        root.performTouchInput {
            down(from)
            advanceEventTime(600)
            moveTo(from + Offset(2f, 0f))
        }
        composeRule.waitForIdle()
        val steps = 30
        repeat(steps) { step ->
            root.performTouchInput { moveTo(from + (to - from) * ((step + 1) / steps.toFloat()), delayMillis = 16) }
            composeRule.waitForIdle()
        }
        repeat(60) {
            root.performTouchInput { moveTo(to, delayMillis = 16) }
            composeRule.waitForIdle()
        }
        // A finger at rest still trembles a little before it lifts.
        root.performTouchInput { moveTo(to + Offset(1f, 0f), delayMillis = 16) }
        composeRule.waitForIdle()
        root.performTouchInput { up() }
        composeRule.waitForIdle()
    }

    private fun carryTheLastOfSToTheTopEdge() {
        val lifted = gattaca
        carryAndRest(lifted, Offset(tileBounds(1000L).center.x, viewport().top + 6f))
        assertEquals("Gattaca let go over the first card of S", 0, placeIn(1L, lifted))
    }

    @Test
    fun theLastCardOfAShortFirstTier_restingAtTheTopEdge_landsFirst() {
        setScreen()
        carryTheLastOfSToTheTopEdge()
    }

    @Test
    fun withTheBarFolded_theLastCardOfAShortFirstTier_restingAtTheTopEdge_landsFirst() {
        setScreen()
        val list = composeRule.onNodeWithTag(TierDetailTestTags.TIER_LIST)
        list.performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        list.performScrollToIndex(0)
        composeRule.waitForIdle()
        carryTheLastOfSToTheTopEdge()
    }

    @Test
    fun theLastCardOfS_carriedDownAndRestingInA_landsUnderTheFinger() = carryDownIntoA(scrolledFirst = false)

    @Test
    fun onAScrolledBoard_theLastCardOfS_carriedDownAndRestingInA_landsUnderTheFinger() = carryDownIntoA(scrolledFirst = true)

    private fun carryDownIntoA(scrolledFirst: Boolean) {
        setScreen()
        if (scrolledFirst) {
            val list = composeRule.onNodeWithTag(TierDetailTestTags.TIER_LIST)
            list.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, tileBounds(1000L).height / 2) }
            composeRule.waitForIdle()
        }
        val lifted = gattaca
        carryAndRest(lifted, tileBounds(2001L).center)
        assertEquals("Gattaca let go in A", 2L, tierOf(lifted).id)
        assertEquals("Gattaca let go where A One was", 1, placeIn(2L, lifted))
    }

    private companion object {
        const val MAX_S_LINES = 5
        const val MAX_S_CARDS = 40
    }
}
