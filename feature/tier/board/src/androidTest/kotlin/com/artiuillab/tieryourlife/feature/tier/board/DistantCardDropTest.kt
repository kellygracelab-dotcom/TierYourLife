package com.artiuillab.tieryourlife.feature.tier.board

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.artiuillab.tieryourlife.feature.tier.domain.lists.withItemMoved
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DistantCardDropTest : TierDetailScreenTestBase() {
    @Test
    fun autoscrollingDownToADistantTierKeepsTheDropInView() = move(3, 15)

    @Test
    fun autoscrollingUpToADistantTierKeepsTheDropInView() = move(19, 7)

    private fun move(from: Int, to: Int) {
        val initial = (0..24).map { row ->
            tier(row.toLong(), "Film festival $row", (0..2).map { item(row * 10L + it, "Poster $row/$it") })
        }.asTierList()
        val board = mutableStateOf(initial)
        composeRule.setContent {
            BoardTestTheme {
                TierDetailScreenContent(
                    state = TierDetailUiState.Success(board.value),
                    actions = TierDetailActions(onMoveItem = { id, tier, at -> board.value = board.value.withItemMoved(id, tier, at) }),
                )
            }
        }
        val rows = composeRule.onNodeWithTag(TierDetailTestTags.TIER_LIST)
        rows.performScrollToIndex(from - 1)
        val viewport = rows.fetchSemanticsNode().boundsInRoot
        val source = from * 10L
        val anchor = to * 10L
        val start = tileBounds(source).center
        val target = composeRule.onAllNodesWithTag(TierDetailTestTags.tile(anchor + 1))
        fun reached() = target.fetchSemanticsNodes().firstOrNull()?.boundsInRoot?.takeIf {
            it.height > 0 && it.center.y in (viewport.top + viewport.height * .18f)..(viewport.bottom - viewport.height * .18f)
        }
        assertNull("Destination must start off screen", reached())
        val root = composeRule.onRoot()
        composeRule.mainClock.autoAdvance = false
        try {
            root.performTouchInput {
                down(start)
                advanceEventTime(600)
                moveTo(start + Offset(2f, 0f))
                moveTo(Offset(viewport.center.x, if (to > from) viewport.bottom - 10f else viewport.top + 10f))
            }
            composeRule.mainClock.advanceTimeUntil(timeoutMillis = 20_000) { reached() != null }
            val bounds = checkNotNull(reached())
            root.performTouchInput { moveTo(Offset(bounds.left + bounds.width * .2f, bounds.center.y)) }
            composeRule.mainClock.advanceTimeBy(320)
            val before = tileBounds(anchor).top
            root.performTouchInput { up() }
            composeRule.mainClock.advanceTimeByFrame()
            val first = tileBounds(anchor).top
            composeRule.mainClock.advanceTimeBy(700)
            val settled = tileBounds(anchor).top
            assertEquals(initial.withItemMoved(source, to.toLong(), 1), board.value)
            val frames = "$from to $to, anchor=$anchor before=$before first=$first settled=$settled"
            android.util.Log.i("BoardDropTest", frames)
            assertEquals(frames, before, first, 2f)
            assertEquals(frames, before, settled, 2f)
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }
}
