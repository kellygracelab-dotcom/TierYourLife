package com.artiuillab.tieryourlife.feature.tier.presentation.cover

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.LocalWindowShape
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Codex AU12: neighbouring cards on the cover are told apart, each by its own tap, and the rest are behind "+N". */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w384dp-h399dp-300dpi")
class CoverCardTargetsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun coverCardsHaveDistinctReadableTargets() {
        val cards = (1..20).map { TierItem(id = 100L + it, title = "The Lord of the Rings part $it", imageUrl = null) }
        val list = TierList(id = 1, title = "Films", tiers = listOf(Tier(10, "S", "#C06A25", "#E9A867", cards)))
        composeRule.setContent {
            TierYourLifeTheme {
                CompositionLocalProvider(LocalWindowShape provides WindowShape.Cover) {
                    CoverListScreen(list = list, next = null, onBack = {}, onRankOnMain = {}, onCardOnMain = { _, _ -> }, onNext = {})
                }
            }
        }

        val shown = cards.filter { composeRule.onAllNodes(hasTestTag(CoverTestTags.card(it.id))).fetchSemanticsNodes().isNotEmpty() }
        assertTrue("a folded row shows some cards and keeps the rest behind +N", shown.size in 2 until cards.size)
        val bounds = shown.map { composeRule.onNodeWithTag(CoverTestTags.card(it.id)).fetchSemanticsNode().boundsInRoot }
        bounds.zipWithNext().forEach { (left, right) -> assertFalse("$left overlaps $right", left.overlaps(right)) }

        shown.forEach { card ->
            composeRule.onNodeWithTag(CoverTestTags.card(card.id)).performClick()
            composeRule.onNode(hasTestTag(CoverTestTags.PEEK)).assertExists()
            composeRule.onAllNodes(hasText(card.title), useUnmergedTree = true).fetchSemanticsNodes().let { assertTrue(card.title, it.isNotEmpty()) }
            composeRule.onRoot().performTouchInput { click(Offset(4f, 4f)) }
            composeRule.waitForIdle()
            composeRule.onNode(hasTestTag(CoverTestTags.PEEK)).assertDoesNotExist()
        }

        composeRule.onNodeWithTag(CoverTestTags.more(10)).performClick()
        cards.forEach { composeRule.onNodeWithTag(CoverTestTags.card(it.id)).assertExists() }
    }
}
