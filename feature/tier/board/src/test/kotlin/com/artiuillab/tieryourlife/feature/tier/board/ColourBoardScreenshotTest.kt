package com.artiuillab.tieryourlife.feature.tier.board

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.color.ReadyColours
import com.artiuillab.tieryourlife.core.theme.testing.TestPictures
import com.artiuillab.tieryourlife.feature.tier.board.components.previewTierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A board in the ready colours (artboard 58): the tiers keep their own colours, the rest is the theme's. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class ColourBoardScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun capture(name: String, colour: String, dark: Boolean, list: TierList = previewTierList) {
        composeRule.setContent {
            TierYourLifeTheme(darkTheme = dark, colour = ReadyColours.colourOf(colour, 0)) {
                TestPictures.Provide { TierDetailScreenContent(state = TierDetailUiState.Success(list)) }
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    @Test
    fun matcha_light() = capture("board_colour_matcha", ReadyColours.MATCHA, dark = false)

    @Test
    fun peach_light() = capture("board_colour_peach", ReadyColours.PEACH, dark = false)

    @Test
    fun sky_dark() = capture("board_colour_sky_dark", ReadyColours.SKY, dark = true)

    // Codex AU13: a two-line caption on every default colour. White under A and B fell short of 4.5 to 1.
    private val captioned = previewTierList.copy(
        tiers = previewTierList.tiers.map { if (it.isPool) it else it.copy(caption = "Would watch again") },
    )

    @Test
    fun captions_light() = capture("board_captions_light", ReadyColours.LAVENDER, dark = false, list = captioned)

    @Test
    fun captions_matcha() = capture("board_captions_matcha", ReadyColours.MATCHA, dark = false, list = captioned)

    @Test
    fun captions_dark() = capture("board_captions_dark", ReadyColours.LAVENDER, dark = true, list = captioned)

    // Codex D13: a real poster and a wide photo with a face at its edge, as the board crops them.
    private val photographed = previewTierList.copy(
        tiers = previewTierList.tiers.mapIndexed { at, tier ->
            if (at != 1) {
                tier
            } else {
                tier.copy(
                    items = listOf(
                        TierItem(id = 31, title = "Poster", imageUrl = TestPictures.POSTER),
                        TierItem(id = 32, title = "Face at the edge", imageUrl = TestPictures.FACE_AT_EDGE),
                    ) + tier.items,
                )
            }
        },
    )

    @Test
    fun photos_light() = capture("board_photos_light", ReadyColours.LAVENDER, dark = false, list = photographed)

    @Test
    fun photos_dark() = capture("board_photos_dark", ReadyColours.LAVENDER, dark = true, list = photographed)

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))
    }
}
