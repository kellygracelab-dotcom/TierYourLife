package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.community.domain.model.FollowState
import com.artiuillab.tieryourlife.feature.community.presentation.components.CommunityTestTags
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReaderLargeTextTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp")
    fun russianAt320dp() = checkReaderActions()

    @Test
    @Config(qualifiers = "uk-w360dp-h740dp")
    fun ukrainianAt360dp() = checkReaderActions()

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp")
    fun anOpenPoolLeavesAVisibleTierWithRoomTakenByNavigation() = checkReaderActions(520.dp)

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp")
    fun theSavedCopyActionIsFullyVisibleAtFirstOpen() {
        val cards = listOf(TierItem(1L, "One", null), TierItem(2L, "Two", null))
        val board = TierList(0, "A".repeat(80), tiers = listOf(Tier(1, "S", "#998877", "#998877", cards)))
        val state = CommunityListUiState.Success(list = board, authorName = "Olena", authorUid = "olena", follow = FollowState(false), savedId = 17, signedIn = true)
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                TierYourLifeTheme {
                    CommunityListScreenContent(state, onBack = {}, onMoveItem = { _, _, _ -> }, onSave = {}, onRetry = {}, onPlay = {})
                }
            }
        }
        val node = rule.onNodeWithTag(CommunityListTestTags.OPEN_SAVED).assertIsDisplayed().fetchSemanticsNode()
        assertTrue("The whole copy action must fit at first open", node.boundsInRoot.height >= node.size.height - 1f)
    }

    private fun checkReaderActions(boardHeight: Dp? = null) {
        val rows = (1L..24L).map { id ->
            Tier(id, "Festival $id", "#998877", "#998877", listOf(TierItem(id, "Film $id", null)))
        }
        val pool = Tier(-1, "Pool", "#887788", "#887788", isPool = true, items = List(4) { TierItem(100L + it, "Poster", null) })
        val board = TierList(id = 0, title = "QA Gesture Posters", tiers = rows + pool)
        val state = CommunityListUiState.Success(list = board, authorName = "Olena", authorUid = "olena", follow = FollowState(false))
        var saves = 0
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                TierYourLifeTheme {
                    CommunityListScreenContent(
                        state, onBack = {}, onMoveItem = { _, _, _ -> }, onSave = { saves++ }, onRetry = {}, onPlay = {},
                        modifier = boardHeight?.let { Modifier.height(it) } ?: Modifier,
                    )
                }
            }
        }
        val rowsNode = rule.onNodeWithTag(TierDetailTestTags.TIER_LIST)
        val viewport = rowsNode.fetchSemanticsNode().boundsInRoot
        val minimum = with(rule.density) { 64.dp.toPx() }
        assertTrue("There must be room to see and drag a card: $viewport", viewport.height >= minimum)
        rule.onNodeWithTag(TierDetailTestTags.POOL_ITEMS).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(TierDetailTestTags.OWN_BAR_COUNTS).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(CommunityListTestTags.SAVE).performScrollTo().assertIsDisplayed().performClick()
        rule.onNodeWithTag(CommunityListTestTags.SHARE_LINK).performScrollTo().assertIsDisplayed().assertHasClickAction()
        rowsNode.performTouchInput { swipeUp() }
        rowsNode.performScrollToIndex(12)
        rule.onNodeWithTag(CommunityListTestTags.MORE).performClick()
        listOf("reader_menu_save", "reader_menu_share", CommunityTestTags.ACTION_RANKINGS).forEach { tag ->
            rule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed().assertHasClickAction()
        }
        rule.onNodeWithTag("reader_menu_save").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(2, saves) }
    }
}
