package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.LayoutDirection
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** UX review 23.12, item 7: with the last card placed the tray is one line, and never a second Share. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-xhdpi")
class PlacedTrayTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val state = mutableStateOf(success(left = 0))
    private var undone = 0

    @Test
    fun allPlaced_isOneLine_withUndoAndThePlus() {
        capture("tray_placed")

        composeRule.onNodeWithText("All placed", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag(TierDetailTestTags.ADD_CHIP).assertIsDisplayed()
        composeRule.onNodeWithTag(TierDetailTestTags.TRAY_SHARE).assertDoesNotExist()
        composeRule.onNodeWithTag(CommunityListTestTags.GAME_STEP).performClick()
        composeRule.runOnIdle { assertEquals(1, undone) }
    }

    @Test
    fun theLastCardPlaced_foldsTheTray_andOneReturnedOpensIt() {
        state.value = success(left = 1)
        show()
        composeRule.onNodeWithTag(TierDetailTestTags.POOL_ITEMS).assertExists()

        state.value = success(left = 0)
        composeRule.onNodeWithTag(TierDetailTestTags.POOL_ITEMS).assertDoesNotExist()

        state.value = success(left = 1)
        composeRule.onNodeWithTag(TierDetailTestTags.POOL_ITEMS).assertExists()
    }

    @Test
    fun theHeadersShareScrolledAway_theTrayOffersIt() {
        show()
        composeRule.onNodeWithTag(TierDetailTestTags.tierBand(0)).performTouchInput { swipeUp(startY = bottom, endY = top - 900f) }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(TierDetailTestTags.TRAY_SHARE).assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/tray_placed_scrolled.png", roborazziOptions = OPTIONS)
    }

    @Test
    fun theAuthorsFullBoard_keepsItsHintInTheLine() {
        state.value = success(left = 0).copy(arranged = false, unsaved = false, showing = Showing.Theirs)
        capture("tray_placed_theirs")

        composeRule.onNodeWithText("Rank it yourself", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("All placed", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun pickedUp_keepsItsLineAbove() {
        state.value = success(left = 0).copy(pickedUp = true)
        capture("tray_placed_picked_up")

        composeRule.onNodeWithTag(CommunityListTestTags.PICKED_UP, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("All placed", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun dark() = capture("tray_placed_dark", dark = true)

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-mdpi", fontScale = 1.3f)
    fun inRussian_onTheSmallestPhone_inLargeType() = capture("tray_placed_320_ru_large")

    @Test
    @Config(qualifiers = "ar-w360dp-h800dp-mdpi")
    fun inArabic() = capture("tray_placed_ar", direction = LayoutDirection.Rtl)

    @Test
    @Config(qualifiers = "en-w800dp-h1280dp-mdpi")
    fun onATabletHeldUpright() = capture("tray_placed_800x1280")

    private fun show(dark: Boolean = false, direction: LayoutDirection = LayoutDirection.Ltr) = composeRule.setContent {
        TierYourLifeTheme(darkTheme = dark) {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                CommunityListScreenContent(
                    state = state.value,
                    onBack = {},
                    onMoveItem = { _, _, _ -> },
                    onSave = {},
                    onRetry = {},
                    onPlay = {},
                    onTurnGame = { undone++ },
                    onPersonalEdit = {},
                    cardPicker = { _, _, _, _, _ -> },
                )
            }
        }
    }

    private fun capture(name: String, dark: Boolean = false, direction: LayoutDirection = LayoutDirection.Ltr) {
        show(dark, direction)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f))
        val COLOURS = listOf("#B03A32" to "#F1948C", "#C06A25" to "#F2B27A", "#B58900" to "#E8C766", "#3E8056" to "#8FCBA3", "#3D6E9E" to "#8DB8E0")

        fun success(left: Int): CommunityListUiState.Success {
            val tiers = listOf(4, 6, 3, 6, 3).mapIndexed { at, cards ->
                val (light, dark) = COLOURS[at]
                Tier(at.toLong(), "SABCD"[at].toString(), light, dark, List(cards) { TierItem(10L * at + it, "Pizza ${at + 1}${it + 1}", null) })
            }
            val pool = Tier(-1, "Unranked", "#DAD7E0", "#46464F", isPool = true, items = List(left) { TierItem(100L + it, "Left $it", null) })
            return CommunityListUiState.Success(
                list = TierList(id = 0, title = "Pizza styles", tiers = tiers + pool),
                authorName = "Olena M.",
                authorUid = "olena",
                showing = Showing.Mine,
                arranged = true,
                unsaved = true,
            )
        }
    }
}
