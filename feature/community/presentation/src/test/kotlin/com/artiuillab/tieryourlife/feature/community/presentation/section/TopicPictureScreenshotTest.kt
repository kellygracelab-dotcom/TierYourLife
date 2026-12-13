package com.artiuillab.tieryourlife.feature.community.presentation.section

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import coil3.ColorImage
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.color.ThemeColour
import com.artiuillab.tieryourlife.core.theme.layout.LocalWindowShape
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.feature.community.domain.model.Section
import com.artiuillab.tieryourlife.feature.community.domain.model.Topic
import com.artiuillab.tieryourlife.feature.community.domain.model.TopicStatus
import com.artiuillab.tieryourlife.feature.community.presentation.explore.FeedPane
import com.artiuillab.tieryourlife.feature.community.presentation.explore.FeedPhase
import com.artiuillab.tieryourlife.feature.community.presentation.following.FollowingScreenContent
import com.artiuillab.tieryourlife.feature.community.presentation.following.FollowingUiState
import com.artiuillab.tieryourlife.feature.tier.domain.model.ListCategory
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val Pictured = listOf(
    Topic("t1", "Pokémon", ListCategory.Games.id, TopicStatus.Approved, followerCount = 210, pictureUrl = "https://p/t1.webp"),
    Topic("t2", "Zelda", ListCategory.Games.id, TopicStatus.Approved, followerCount = 120, pictureUrl = "https://p/t2.webp"),
    Topic("t3", "Souls-likes", ListCategory.Games.id, TopicStatus.Approved, followerCount = 90),
)

/** A colour per picture, so each one is seen where it lands. */
private val Paint = mapOf("https://p/t1.webp" to 0xFFE0A030.toInt(), "https://p/t2.webp" to 0xFF3A7D5C.toInt(), "https://p/birds.webp" to 0xFFF6F4EE.toInt())

/** Topics with a picture of their own show it, cropped, on their tiles and in Manage; one without keeps the section's art or the tinted square. */
@OptIn(ExperimentalCoilApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class TopicPictureScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val pictures = AsyncImagePreviewHandler { request -> ColorImage(Paint[request.data] ?: 0xFF000000.toInt()) }

    private fun capture(name: String, dark: Boolean = false, colour: ThemeColour = ThemeColour.Lavender, content: @Composable () -> Unit) {
        show(dark, colour, content)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    private fun show(dark: Boolean, colour: ThemeColour, content: @Composable () -> Unit) {
        composeRule.setContent {
            val window = LocalWindowInfo.current.containerSize
            val shape = with(LocalDensity.current) { WindowShape.of(window.width.toDp(), window.height.toDp()) }
            TierYourLifeTheme(darkTheme = dark, colour = colour) {
                CompositionLocalProvider(
                    LocalWindowShape provides shape,
                    LocalInspectionMode provides true,
                    LocalAsyncImagePreviewHandler provides pictures,
                ) { content() }
            }
        }
    }

    private val games = SectionUiState(
        sectionId = ListCategory.Games.id,
        section = Section.builtIn(ListCategory.Games).copy(listCount = 812),
        countsKnown = true,
        topicsKnown = true,
        topics = Pictured,
        feed = FeedPane(phase = FeedPhase.Ready),
    )

    @Test
    fun tiles_light() {
        capture("topic_picture_tiles_light") { SectionScreenContent(games, onBack = {}) }

        composeRule.onAllNodesWithTag(SectionTestTags.TOPIC_PICTURE, useUnmergedTree = true).assertCountEquals(2)
    }

    @Test
    fun tiles_dark() = capture("topic_picture_tiles_dark", dark = true) { SectionScreenContent(games, onBack = {}) }

    // Designer 13.12 (62): a soft shade from 30 % down, no hard strip; white reads on a white picture.
    private val birds = games.copy(topics = listOf(Topic("birds", "Birds", ListCategory.Games.id, TopicStatus.Approved, pictureUrl = "https://p/birds.webp")))

    private fun brightTile(name: String, dark: Boolean = false, colour: ThemeColour = ThemeColour.Lavender) {
        show(dark, colour) { SectionScreenContent(birds, onBack = {}) }
        composeRule.onNodeWithTag(SectionTestTags.topic("birds")).captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    @Test
    fun brightPicture_light() = brightTile("topic_tile_bright_light")

    @Test
    fun brightPicture_dark() = brightTile("topic_tile_bright_dark", dark = true)

    @Test
    fun brightPicture_coloured() = brightTile("topic_tile_bright_coloured", colour = ThemeColour.FromHue(ORANGE))

    @Test
    fun manage_showsEachTopicsPicture() = capture("topic_picture_manage") {
        FollowingScreenContent(
            FollowingUiState.Ready(authors = emptyList(), topics = Pictured),
            onBack = {},
            onOpenAuthor = { _, _, _ -> },
            onToggle = {},
            onRetry = {},
        )
    }

    private companion object {
        const val ORANGE = 30
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))
    }
}
