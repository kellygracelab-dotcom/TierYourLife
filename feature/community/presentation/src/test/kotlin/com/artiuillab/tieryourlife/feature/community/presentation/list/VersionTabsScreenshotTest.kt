package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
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

    private fun capture(name: String, state: CommunityListUiState.Success, dark: Boolean = false) {
        composeRule.setContent {
            TierYourLifeTheme(darkTheme = dark) {
                CommunityListScreenContent(
                    state = state,
                    onBack = {},
                    onMoveItem = { _, _, _ -> },
                    onSave = {},
                    onRetry = {},
                    onShow = { shown += it },
                    onPlay = {},
                )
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
