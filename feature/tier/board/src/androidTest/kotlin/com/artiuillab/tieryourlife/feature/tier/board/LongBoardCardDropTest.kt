package com.artiuillab.tieryourlife.feature.tier.board

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.artiuillab.tieryourlife.feature.tier.domain.lists.withItemMoved
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LongBoardCardDropTest : TierDetailScreenTestBase() {
    @Test
    fun droppingFromCIntoDFullRowKeepsDInPlace() = moveAcrossVisibleTiers(downwards = true)

    @Test
    fun droppingFromDIntoCFullRowKeepsCInPlace() = moveAcrossVisibleTiers(downwards = false)

    private fun moveAcrossVisibleTiers(downwards: Boolean) {
        val labels = listOf("S", "A", "B", "C", "D", "E", "F", "G")
        fun board(c: Int, d: Int) = labels.mapIndexed { index, label ->
            val count = when (label) {
                "C" -> c
                "D" -> d
                else -> 20
            }
            tier(index.toLong(), label, List(count) { card -> item(index * 100L + card, "$label $card") })
        }.asTierList()
        val state = mutableStateOf(board(24, 24))
        composeRule.setContent {
            BoardTestTheme {
                TierDetailScreenContent(
                    state = TierDetailUiState.Success(state.value),
                    actions = TierDetailActions(onMoveItem = { id, to, at -> state.value = state.value.withItemMoved(id, to, at) }),
                )
            }
        }
        val rows = composeRule.onNodeWithTag(TierDetailTestTags.TIER_LIST)
        rows.performScrollToIndex(3)
        val first = tileBounds(300)
        val columns = (1..20).first { tileBounds(300L + it).top > first.top + 1f }
        val cSize = columns * 4 + if (downwards) 1 else 0
        val dSize = columns * 3 + if (downwards) 0 else 1
        composeRule.runOnIdle { state.value = board(cSize, dSize) }
        rows.performScrollToIndex(4)
        val viewport = rows.fetchSemanticsNode().boundsInRoot
        rows.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, -viewport.height * .48f) }
        val source = if (downwards) 300L + cSize - 1 else 400L
        val anchor = if (downwards) 400L else 300L + cSize - columns
        val destination = tileBounds(anchor + 1).center
        val sourceAt = tileBounds(source).center
        assertTrue("source=$sourceAt destination=$destination board=$viewport", viewport.contains(sourceAt) && viewport.contains(destination))
        val root = composeRule.onRoot()
        composeRule.mainClock.autoAdvance = false
        try {
            root.performTouchInput {
                down(sourceAt)
                advanceEventTime(600)
                moveTo(sourceAt + Offset(2f, 0f))
                moveTo(destination)
            }
            composeRule.mainClock.advanceTimeBy(450)
            val before = tileBounds(anchor).top
            root.performTouchInput { up() }
            composeRule.mainClock.advanceTimeByFrame()
            val firstFrame = tileBounds(anchor).top
            composeRule.mainClock.advanceTimeBy(700)
            val settled = tileBounds(anchor).top
            val target = if (downwards) 4L else 3L
            assertEquals(target, state.value.tiers.single { row -> row.items.any { it.id == source } }.id)
            val frames = "anchor=$anchor before=$before first=$firstFrame settled=$settled"
            android.util.Log.i("BoardDropTest", frames)
            assertEquals(frames, before, firstFrame, 2f)
            assertEquals(frames, before, settled, 2f)
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }
}
