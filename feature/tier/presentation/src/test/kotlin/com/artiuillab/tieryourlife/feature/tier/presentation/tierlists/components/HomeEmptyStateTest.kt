package com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.HomeTab
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.STATUS_BAR_DP
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.THREE_BUTTON_BAR_DP
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.TierListsScreenContent
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.TierListsTestTags
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.TierListsUiState
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.fakeSystemBars
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private val CARD = listOf(TierListsTestTags.READY_LIST_TRY, TierListsTestTags.READY_LIST_MORE)
private val STARTERS = (0..4).map(TierListsTestTags::suggestion)
private val ON_THE_SCREEN = CARD + STARTERS

private const val SWIPES = 12

/** Your lists with none yet, the first thing a newcomer sees. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w320dp-h640dp")
class HomeEmptyStateTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun show(fontScale: Float = 1f, content: @Composable () -> Unit) = composeRule.setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) { TierYourLifeTheme(content = content) }
    }

    @Test
    fun eachStarter_namesItsSection() {
        val created = mutableListOf<Pair<String, String>>()
        show { HomeEmptyState(onCreateNamedList = { title, section -> created += title to section }, offline = false) }

        (0..4).forEach { composeRule.onNodeWithTag(TierListsTestTags.suggestion(it)).performScrollTo().performClick() }

        composeRule.runOnIdle {
            assertEquals(
                listOf("Films" to "film_tv", "Games" to "games", "Restaurants" to "food", "Albums" to "music", "Books" to "books"),
                created,
            )
        }
    }

    // Danylo, 24.12: New list lay over Try it, even scrolled to the end.
    @Test
    fun onTheSmallestPhone_newListLiesOverNothing() = newListLiesOverNothing()

    @Test
    fun onTheSmallestPhone_withALargeFont_newListLiesOverNothing() = newListLiesOverNothing(fontScale = 1.3f)

    @Test
    fun onTheSmallestPhone_withTheLargestFont_newListLiesOverNothing() = newListLiesOverNothing(fontScale = 2f)

    @Test
    @Config(qualifiers = "ru-w360dp-h640dp")
    fun onASmallPhone_newListLiesOverNothing() = newListLiesOverNothing()

    @Test
    @Config(qualifiers = "ru-w360dp-h640dp")
    fun onASmallPhone_withTheLargestFont_newListLiesOverNothing() = newListLiesOverNothing(fontScale = 2f)

    @Test
    @Config(qualifiers = "ru-w360dp-h880dp")
    fun onATallPhone_newListLiesOverNothing() = newListLiesOverNothing()

    @Test
    @Config(qualifiers = "ar-w360dp-h640dp")
    fun inArabic_withALargeFont_newListLiesOverNothing() = newListLiesOverNothing(fontScale = 1.3f)

    @Test
    @Config(qualifiers = "w880dp-h360dp-land")
    fun onAPhoneHeldSideways_newListLiesOverNothing() = newListLiesOverNothing()

    /** Under a bar of three buttons, as the screen opens and scrolled to its end. */
    private fun newListLiesOverNothing(fontScale: Float = 1f) {
        show(fontScale) {
            TierListsScreenContent(
                TierListsUiState.Success(emptyList(), 0, 0),
                onTierListClick = {},
                tabs = { HomeTabs(HomeTab.Mine, onSelect = {}) },
            )
        }
        composeRule.runOnUiThread { composeRule.activity.fakeSystemBars(STATUS_BAR_DP, THREE_BUTTON_BAR_DP) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(TierListsTestTags.FAB).assertIsDisplayed()

        nothingUnderNewList()
        reached(CARD)
        repeat(SWIPES) { composeRule.onNodeWithTag(TierListsTestTags.EMPTY_STATE).performTouchInput { swipeUp() } }
        composeRule.waitForIdle()
        nothingUnderNewList()
        // In one row they scroll sideways, and that is all a scroll to one of them does.
        reached(STARTERS)
        nothingUnderAnother()
    }

    private fun reached(tags: List<String>) = tags.forEach { tag ->
        composeRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
        nothingUnderNewList()
    }

    private fun nothingUnderNewList() {
        val newList = composeRule.onNodeWithTag(TierListsTestTags.FAB).getBoundsInRoot()
        // Clipped to the screen that scrolls: what is out of it is neither seen nor tapped.
        ON_THE_SCREEN.forEach { tag ->
            val place = composeRule.onNodeWithTag(tag).getBoundsInRoot()
            assertTrue("New list $newList lies over $tag $place", place.isEmpty() || place apartFrom newList)
        }
    }

    private fun nothingUnderAnother() {
        val places = ON_THE_SCREEN.map { it to composeRule.onNodeWithTag(it).getUnclippedBoundsInRoot() }
        places.forEachIndexed { index, (tag, place) ->
            places.drop(index + 1).forEach { (other, its) -> assertTrue("$tag lies over $other", place apartFrom its) }
        }
    }

    private fun DpRect.isEmpty() = right <= left || bottom <= top

    private infix fun DpRect.apartFrom(other: DpRect) = bottom <= other.top || other.bottom <= top || right <= other.left || other.right <= left

    @Test
    fun theReadyList_isThereWithNoAnswerFromAnybody_andOpensUnderItsName() {
        var tried: Triple<String, String, Int>? = null
        var community = 0
        show {
            HomeEmptyState(
                onCreateNamedList = { _, _ -> },
                onTryReadyList = { id, title, cards -> tried = Triple(id, title, cards) },
                onMoreLists = { community++ },
                offline = false,
            )
        }

        composeRule.onNodeWithTag(TierListsTestTags.READY_LIST_TRY).performClick()
        composeRule.onNodeWithTag(TierListsTestTags.READY_LIST_MORE).performClick()

        assertEquals(Triple("SLRvjTyE8kBzfYKTRpiy", "Best pets", 31), tried)
        assertEquals(1, community)
        // What was measured to choose the layout is not on the screen a second time.
        composeRule.onAllNodesWithText("Best pets").fetchSemanticsNodes().let { assertEquals(1, it.size) }
    }

    @Test
    fun withNoNetwork_theListIsNotOffered_andWaysToStartOneStillAre() {
        var created = 0
        show { HomeEmptyState(onCreateNamedList = { _, _ -> }, onCreateList = { created++ }, offline = true) }

        composeRule.onNodeWithTag(TierListsTestTags.READY_LIST_TRY).assertDoesNotExist()
        composeRule.onNodeWithTag(TierListsTestTags.READY_LIST_MORE).assertDoesNotExist()
        composeRule.onNodeWithText("NEW HERE?").assertDoesNotExist()
        composeRule.onNodeWithTag(TierListsTestTags.suggestion(0)).assertIsDisplayed()
        composeRule.onNodeWithTag(TierListsTestTags.FAB).performClick()
        assertEquals(1, created)
    }
}
