package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.color.ThemeColour
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateReview
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.withReview
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Update says how it went on itself (Designer 14.12): Updating…, ✓ Updated,
 * Up to date, at one width; a list changed elsewhere puts a dot on it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class UpdateButtonTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val update = PublishButton(Publishing.Update, primary = true, narrow = true, busy = false, onClick = {})

    private val states = listOf(
        update.copy(changedElsewhere = true),
        update.copy(busy = true),
        update.copy(done = UpdateDone.Updated),
        update.copy(done = UpdateDone.UpToDate),
    )

    private fun show(dark: Boolean = false, colour: ThemeColour = ThemeColour.Lavender) {
        composeRule.setContent {
            TierYourLifeTheme(darkTheme = dark, colour = colour) {
                Surface {
                    Column {
                        states.forEach { publish ->
                            OwnBoardTopBar(
                                title = "Films",
                                counts = "31 cards",
                                state = rememberTopAppBarState(),
                                onBack = {},
                                onMoreClick = {},
                                onRenameList = null,
                                play = null,
                                publish = publish,
                                shareLink = null,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun capture(name: String) = composeRule.onRoot().captureRoboImage(
        "src/test/screenshots/$name.png",
        roborazziOptions = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F)),
    )

    @Test
    fun light_oneWidthThroughEveryState_andTheDotIsSaid() {
        show()
        capture("update_button_states")

        // Pressed, the dot goes; from then on the button keeps its width.
        val widths = composeRule.onAllNodes(hasTestTag(TierDetailTestTags.PUBLISH)).fetchSemanticsNodes().map { it.size.width }
        assertEquals(1, widths.drop(1).distinct().size)
        assertEquals(1, composeRule.onAllNodes(hasTestTag(TierDetailTestTags.PUBLISH_DOT), useUnmergedTree = true).fetchSemanticsNodes().size)
        composeRule.onNodeWithContentDescription("Update, This list was changed somewhere else").assertExists()
    }

    @Test
    fun dark() {
        show(dark = true)
        capture("update_button_states_dark")
    }

    @Test
    fun aColouredTheme() {
        show(colour = ThemeColour.FromHue(ORANGE))
        capture("update_button_states_coloured")
    }

    private companion object {
        const val ORANGE = 30
    }

    // QA 15.12 (N2): an Update waiting for a moderator says so beside the counts, as the website does.
    @Test
    fun anUpdateUnderReview_isSaidBesideTheCounts() {
        composeRule.setContent {
            TierYourLifeTheme {
                Column {
                    Text(withReview("31 cards", UpdateReview.Waiting))
                    Text(withReview("12 cards", null))
                }
            }
        }
        composeRule.onNodeWithText("31 cards · Update under review").assertExists()
        composeRule.onNodeWithText("12 cards").assertExists()
    }
}
