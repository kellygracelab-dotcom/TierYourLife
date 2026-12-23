package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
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

/** Codex review 22.12, point 2: whose placing is on screen, and whether the reader's is saved, as two tabs. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-xhdpi")
class VersionTabsScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val board = TierList(
        id = 0,
        title = "Monster Energy",
        tiers = listOf(
            Tier(id = 0, label = "S", colorLight = "#B03A32", colorDark = "#F1948C", items = listOf(TierItem(1, "Ultra White", null), TierItem(3, "Juiced", null))),
            Tier(id = 1, label = "A", colorLight = "#C06A25", colorDark = "#F2B27A", items = listOf(TierItem(4, "Mango Loco", null))),
            Tier(id = -1, label = "Unranked", colorLight = "#DAD7E0", colorDark = "#46464F", isPool = true, items = listOf(TierItem(2, "Pipeline Punch", null))),
        ),
    )
    private val yours = CommunityListUiState.Success(
        list = board,
        authorName = "Olena M.",
        authorUid = "olena",
        showing = Showing.Mine,
        arranged = true,
        unsaved = true,
    )

    private val shown = mutableListOf<Showing>()

    private fun capture(name: String, state: CommunityListUiState.Success, dark: Boolean = false, direction: LayoutDirection = LayoutDirection.Ltr) {
        composeRule.setContent {
            TierYourLifeTheme(darkTheme = dark) {
                CompositionLocalProvider(LocalLayoutDirection provides direction) {
                CommunityListScreenContent(
                    state = state,
                    onBack = {},
                    onMoveItem = { _, _, _ -> },
                    onSave = {},
                    onRetry = {},
                    onShow = { shown += it },
                    onPlay = {},
                    onStartOver = { startedOver++ },
                )
                }
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    @Test
    fun yoursUnsaved_andTheAuthorsATapAway() {
        capture("version_tabs_unsaved", yours)
        composeRule.onNodeWithText("Yours · Unsaved").assertIsSelected()
        composeRule.onNodeWithText("Author’s ranking").performClick()
        composeRule.runOnIdle { assertEquals(listOf(Showing.Theirs), shown) }
    }

    @Test
    fun theirsOverYours_dark() {
        capture("version_tabs_theirs_dark", yours.copy(showing = Showing.Theirs), dark = true)
        composeRule.onNodeWithText("Yours · Unsaved").performClick()
        composeRule.runOnIdle { assertEquals(listOf(Showing.Mine), shown) }
    }

    private val pickedUp = yours.copy(pickedUp = true)
    private var startedOver = 0

    @Test
    fun pickedUp_saysSo_andOffersToStartOver() {
        capture("picked_up", pickedUp)
        composeRule.onNodeWithText("Picked up where you left off").assertIsDisplayed()
        composeRule.onNodeWithText("Start over").performClick()
        composeRule.runOnIdle { assertEquals(1, startedOver) }
    }

    @Test
    fun pickedUp_dark() = capture("picked_up_dark", pickedUp, dark = true)

    @Test
    @Config(qualifiers = "de-w320dp-h640dp-mdpi")
    fun pickedUp_inGerman_onTheSmallestPhone() = capture("picked_up_320_de", pickedUp)

    @Test
    @Config(qualifiers = "ru-w360dp-h800dp-mdpi", fontScale = 1.3f)
    fun pickedUp_inRussian_inLargeType() = capture("picked_up_360_ru_large", pickedUp)

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-mdpi")
    fun pickedUp_inArabic() = capture("picked_up_ar", pickedUp, direction = LayoutDirection.Rtl)

    @Test
    @Config(qualifiers = "en-w1280dp-h800dp-land-mdpi")
    fun pickedUp_onATablet() = capture("picked_up_tablet", pickedUp)

    @Test
    @Config(qualifiers = "en-w841dp-h673dp-land-mdpi")
    fun pickedUp_onAnOpenFold() = capture("picked_up_841x673", pickedUp)

    @Test
    @Config(qualifiers = "en-w320dp-h640dp-mdpi")
    fun saved_onTheSmallestPhone() = capture("version_tabs_saved_320x640", yours.copy(unsaved = false, savedId = 7L))

    @Test
    @Config(qualifiers = "en-w1280dp-h800dp-land-mdpi")
    fun unsaved_onATablet() = capture("version_tabs_unsaved_tablet", yours)

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f))
    }
}
