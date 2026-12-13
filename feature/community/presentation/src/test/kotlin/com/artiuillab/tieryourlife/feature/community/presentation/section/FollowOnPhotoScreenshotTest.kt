package com.artiuillab.tieryourlife.feature.community.presentation.section

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import coil3.ColorImage
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.color.ThemeColour
import com.artiuillab.tieryourlife.core.theme.layout.LocalWindowShape
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.feature.community.domain.model.Section
import com.artiuillab.tieryourlife.feature.community.presentation.explore.ExploreTestTags
import com.artiuillab.tieryourlife.feature.community.presentation.explore.FeedPane
import com.artiuillab.tieryourlife.feature.community.presentation.explore.FeedPhase
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * CT-006 (a tester, 13.12): in the light theme Following lost its fill on the Animals photo and its dark
 * words vanished. Follow and Following over a section's photo, dark and bright, in each theme.
 */
@OptIn(ExperimentalCoilApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class FollowOnPhotoScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun header(name: String, following: Boolean, dark: Boolean = false, colour: ThemeColour = ThemeColour.Lavender, photo: Int = DARK_PHOTO) {
        val follows = mutableStateOf(following)
        val pictures = AsyncImagePreviewHandler { ColorImage(photo) }
        val animals = Section(id = "animals", name = "Animals", pictureUrl = "https://p/animals.webp")
        composeRule.setContent {
            val window = LocalWindowInfo.current.containerSize
            val shape = with(LocalDensity.current) { WindowShape.of(window.width.toDp(), window.height.toDp()) }
            TierYourLifeTheme(darkTheme = dark, colour = colour) {
                CompositionLocalProvider(
                    LocalWindowShape provides shape,
                    LocalInspectionMode provides true,
                    LocalAsyncImagePreviewHandler provides pictures,
                ) {
                    SectionScreenContent(
                        SectionUiState(
                            sectionId = animals.id,
                            section = animals.copy(following = follows.value),
                            countsKnown = true,
                            topicsKnown = true,
                            feed = FeedPane(phase = FeedPhase.Ready),
                        ),
                        onBack = {},
                        calls = SectionCallbacks(onToggleSectionFollow = { follows.value = !follows.value }),
                    )
                }
            }
        }
        composeRule.onNodeWithTag(SectionTestTags.HEADER).captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    @Test
    fun follow_light() = header("follow_on_photo_light", following = false)

    @Test
    fun follow_dark() = header("follow_on_photo_dark", following = false, dark = true)

    @Test
    fun following_light() = header("following_on_photo_light", following = true)

    @Test
    fun following_dark() = header("following_on_photo_dark", following = true, dark = true)

    @Test
    fun following_light_onABrightPhoto() = header("following_on_photo_light_bright", following = true, photo = BRIGHT_PHOTO)

    @Test
    fun following_inAColouredTheme() = header("following_on_photo_coloured", following = true, colour = ThemeColour.FromHue(ORANGE))

    @Test
    fun followThenFollowing_andBack() {
        header("follow_on_photo_light", following = false)
        composeRule.onNodeWithTag(ExploreTestTags.FOLLOW_BUTTON).performClick()
        composeRule.onNodeWithTag(ExploreTestTags.FOLLOWING_BUTTON).performClick()
        composeRule.onNodeWithTag(ExploreTestTags.FOLLOW_BUTTON).assertExists()
    }

    private companion object {
        /** About the tester's branch under the red panda. */
        const val DARK_PHOTO = 0xFF2B2A1E.toInt()
        const val BRIGHT_PHOTO = 0xFFF4F1EA.toInt()
        const val ORANGE = 30
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))
    }
}
