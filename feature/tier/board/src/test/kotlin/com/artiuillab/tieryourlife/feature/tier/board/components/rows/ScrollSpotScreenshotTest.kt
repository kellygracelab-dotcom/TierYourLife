package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Codex review 22.12, point 1: the bar while the grip moves, the letter on the tier's own colour, a light one too. */
@OptIn(ExperimentalMaterial3Api::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h120dp-xhdpi")
class ScrollSpotScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val s = Tier(id = 1, label = "S", colorLight = "#F28B82", colorDark = "#F28B82", items = emptyList())
    private val pale = Tier(id = 2, label = "Must watch", colorLight = "#FFF4B8", colorDark = "#FFF4B8", items = emptyList())

    private fun capture(name: String, tier: Tier, dark: Boolean) {
        val spot = mutableStateOf<BoardScrollSpot?>(BoardScrollSpot(tier, line = 1, lines = 6))
        composeRule.setContent {
            TierYourLifeTheme(darkTheme = dark) {
                CompositionLocalProvider(LocalBoardScrollSpot provides spot) {
                    OwnBoardTopBar(
                        title = "Movies I've watched: my tier list",
                        counts = "265 cards",
                        state = TopAppBarState(-1000f, -1000f, 0f),
                        onBack = {},
                        onMoreClick = {},
                        onRenameList = {},
                        play = PlayButton(cards = 265, saved = false, onClick = {}),
                        publish = null,
                        share = ShareButton(ranking = false, primary = false, onClick = {}),
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    @Test
    fun light() = capture("bar_scroll_spot", s, dark = false)

    @Test
    fun dark() = capture("bar_scroll_spot_dark", s, dark = true)

    @Test
    fun aPaleLongTier() = capture("bar_scroll_spot_pale", pale, dark = false)

    @Test
    @Config(qualifiers = "en-w320dp-h120dp-mdpi")
    fun aPaleLongTier_onTheSmallestPhone() = capture("bar_scroll_spot_pale_320", pale, dark = true)

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f))
    }
}
