package com.artiuillab.tieryourlife.feature.tier.board.share

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailActions
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailScreenContent
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.board.components.previewTierList
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.Publishing
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Share is in the bar, in the tray's last line or in the menu: always somewhere, never in two places. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-xhdpi")
class WhereShareStandsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val unplaced = previewTierList
    private val placed = previewTierList.copy(tiers = previewTierList.tiers.map { if (it.isPool) it.copy(items = emptyList()) else it })
    private val unranked = unplaced.copy(tiers = unplaced.tiers.map { if (it.isPool) it else it.copy(items = emptyList()) })
    private val published = mutableListOf<Publishing>()

    @Test
    fun notOut_everyCardPlaced_itIsInTheTray() {
        show(placed)
        composeRule.onNodeWithTag(TierDetailTestTags.TRAY_SHARE).assertIsDisplayed()
        assertPlaces(bar = false, tray = true, menu = false)
    }

    @Test
    fun notOut_everyCardPlaced_asItLooks() {
        show(placed)
        capture("share_in_the_tray")
    }

    @Test
    fun notOut_withCardsLeft_itIsFirstInTheMenu() {
        show(unplaced)
        assertPlaces(bar = false, tray = false, menu = true)
        capture("share_in_the_menu")
        composeRule.onNodeWithTag(TierDetailTestTags.MENU_SHARE).performClick()
        composeRule.onNodeWithTag(ShareTestTags.SHEET).assertExists()
    }

    @Test
    fun withNothingRanked_itIsNowhere() {
        show(unranked)
        assertPlaces(bar = false, tray = false, menu = false)
    }

    @Test
    fun outAndChanged_updateHasTheBar_andShareTheTray() {
        show(placed.copy(publishedId = "pub-1"), behind = true)
        assertPlaces(bar = false, tray = true, menu = false)
    }

    /** As when the last card is put back: what Update says is still of the board before it. */
    @Test
    fun whileUpdateSpeaksOfTheBoardBefore_shareDoesNotFlashInTheTray() {
        show(placed.copy(publishedId = "pub-1"), behind = true, updateFilled = false)
        assertPlaces(bar = false, tray = false, menu = true)
    }

    @Test
    fun outAndAsSent_itIsInTheBarAlone() {
        show(placed.copy(publishedId = "pub-1"))
        assertPlaces(bar = true, tray = false, menu = false)
    }

    @Test
    fun aCopy_hasItInTheBarAlone() {
        show(placed.copy(takenFrom = "source", authorName = "Ann"))
        assertPlaces(bar = true, tray = false, menu = false)
    }

    @Test
    @Config(qualifiers = "en-w1280dp-h800dp-land-mdpi")
    fun onATablet_wherePoolStandsBeside_itIsInTheMenu() {
        show(placed)
        assertPlaces(bar = false, tray = false, menu = true)
    }

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-xhdpi", fontScale = 1.3f)
    fun whereItsWordDoesNotFit_theTrayKeepsItsIcon() {
        show(placed)
        composeRule.onNodeWithTag(TierDetailTestTags.TRAY_SHARE).assertIsDisplayed()
        composeRule.onNodeWithTag(TierDetailTestTags.ADD_CHIP).assertIsDisplayed()
        capture("share_in_the_tray_320_ru_large")
    }

    @Test
    fun fromTheTray_publishing_isTheBarsOwn() {
        show(placed)
        composeRule.onNodeWithTag(TierDetailTestTags.TRAY_SHARE).performClick()
        composeRule.onNodeWithTag(ShareTestTags.PUBLISH).performScrollTo().performClick()
        assertEquals(listOf(Publishing.Publish), published)
        composeRule.waitUntil(5_000) { composeRule.onAllNodes(hasTestTag(ShareTestTags.SHEET)).fetchSemanticsNodes().isEmpty() }
    }

    private fun assertPlaces(bar: Boolean, tray: Boolean, menu: Boolean) {
        assertEquals("bar", bar, has(TierDetailTestTags.SHARE_LINK))
        assertEquals("tray", tray, has(TierDetailTestTags.TRAY_SHARE))
        composeRule.onNodeWithContentDescription("More options").performClick()
        assertEquals("menu", menu, has(TierDetailTestTags.MENU_SHARE))
    }

    private fun has(tag: String) = composeRule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun show(list: TierList, behind: Boolean = false, updateFilled: Boolean? = null) {
        composeRule.setContent {
            TierYourLifeTheme {
                TierDetailScreenContent(
                    state = TierDetailUiState.Success(list),
                    actions = TierDetailActions(onPlay = {}, onAddClick = {}, publishedIsBehind = behind, updateFilled = updateFilled, onPublish = { published += it }),
                )
            }
        }
    }

    private fun capture(name: String) = captureScreenRoboImage(
        "src/test/screenshots/$name.png",
        roborazziOptions = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F)),
    )
}
