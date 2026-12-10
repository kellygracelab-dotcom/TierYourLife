package com.artiuillab.tieryourlife.feature.tier.board

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.artiuillab.tieryourlife.feature.tier.domain.lists.withItemMoved
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BoardDropAndTitleTest : TierDetailScreenTestBase() {
    @Test
    fun releasingInTheNextTierMovesTheCardOnAShortBoard() = dropBetweenTiers(2, 3, 4)

    @Test
    fun releasingInThePreviousTierAfterScrollMovesTheCardOnALongBoard() = dropBetweenTiers(12, 11, 24)

    private fun dropBetweenTiers(from: Int, to: Int, count: Int) {
        val initial = (1..count).map { row ->
            tier(row.toLong(), "Tier $row", listOf(item(row.toLong(), "Card $row")))
        }.asTierList()
        val saved = mutableStateOf(initial)
        composeRule.setContent {
            BoardTestTheme {
                TierDetailScreenContent(
                    state = TierDetailUiState.Success(saved.value),
                    actions = TierDetailActions(onMoveItem = { id, tier, at -> saved.value = saved.value.withItemMoved(id, tier, at) }),
                )
            }
        }
        val list = composeRule.onNodeWithTag(TierDetailTestTags.TIER_LIST)
        if (count > 4) list.performScrollToIndex(minOf(from, to) - 2)
        val source = tileBounds(from.toLong()).center
        val target = composeRule.onNodeWithTag(TierDetailTestTags.tierRow(to.toLong())).fetchSemanticsNode().boundsInRoot
        val edge = if (from < to) target.top else target.bottom
        val toward = if (from < to) 1f else -1f
        val before = list.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        val root = composeRule.onRoot()
        root.performTouchInput {
            down(source)
            advanceEventTime(600)
            moveTo(source + Offset(2f, 0f))
            moveTo(Offset(source.x, edge - 2f * toward))
            // MotionEvent.ACTION_UP can carry the last few pixels without an intervening MOVE.
            updatePointerTo(0, Offset(source.x, edge + 3f * toward))
            up()
        }
        composeRule.waitForIdle()
        assertEquals(to.toLong(), saved.value.tiers.single { row -> row.items.any { it.id == from.toLong() } }.id)
        assertEquals(initial.tiers.flatMap { it.items }.size, saved.value.tiers.sumOf { it.items.size })
        assertEquals(before, list.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value(), 1f)
        composeRule.onNodeWithTag(TierDetailTestTags.tile(from.toLong())).assertIsDisplayed()
    }

    @Test
    fun foldingTheBarCommitsTheTitleBeingTyped() {
        val initial = (1L..16L).map { tier(it, "Tier $it", emptyList()) }.asTierList().copy(title = "Untitled list")
        val saved = mutableStateOf(initial)
        composeRule.setContent {
            BoardTestTheme {
                TierDetailScreenContent(
                    state = TierDetailUiState.Success(saved.value),
                    actions = TierDetailActions(onRenameList = { saved.value = saved.value.copy(title = it) }),
                )
            }
        }
        val field = composeRule.onNodeWithTag(TierDetailTestTags.HEADER_TITLE)
        field.performClick()
        field.performTextReplacement("Autumn films")
        composeRule.onNodeWithTag(TierDetailTestTags.TIER_LIST).performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        assertEquals("Autumn films", saved.value.title)
        composeRule.onNode(hasText("Autumn films") and !hasTestTag(TierDetailTestTags.HEADER_TITLE)).assertIsDisplayed()
        val rows = composeRule.onNodeWithTag(TierDetailTestTags.TIER_LIST)
        rows.performScrollToIndex(0)
        rows.performTouchInput { swipeDown() }
        field.assertTextEquals("Autumn films").assertIsDisplayed()
    }
}
