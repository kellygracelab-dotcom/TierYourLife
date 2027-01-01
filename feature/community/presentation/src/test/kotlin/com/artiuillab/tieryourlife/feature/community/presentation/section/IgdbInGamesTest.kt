package com.artiuillab.tieryourlife.feature.community.presentation.section

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.LocalWindowShape
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.core.theme.ui.IGDB_NOTICE_TAG
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.Section
import com.artiuillab.tieryourlife.feature.community.presentation.explore.FeedPane
import com.artiuillab.tieryourlife.feature.community.presentation.explore.FeedPhase
import com.artiuillab.tieryourlife.feature.community.presentation.feed.CommunityFeed
import com.artiuillab.tieryourlife.feature.community.presentation.topic.TopicScreenContent
import com.artiuillab.tieryourlife.feature.community.presentation.topic.TopicUiState
import com.artiuillab.tieryourlife.feature.tier.domain.model.ListCategory
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** IGDB's line, once, after the last list of the Games section. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-xhdpi")
class IgdbInGamesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val phone = WindowShape.of(411.dp, 891.dp)

    private fun summaries(category: ListCategory, count: Int) = List(count) {
        PublishedListSummary("l$it", "List $it", authorUid = "u", authorName = "mariia", category = category.id, itemCount = 12, tierColors = listOf("#B03A32", "#3C6E99"), updatedAtMillis = 0)
    }

    private fun show(category: ListCategory, lists: Int = 8, shape: WindowShape = phone) {
        val state = SectionUiState(
            sectionId = category.id,
            section = Section.builtIn(category),
            countsKnown = true,
            topicsKnown = true,
            feed = FeedPane(phase = FeedPhase.Ready, lists = summaries(category, lists)),
        )
        composeRule.setContent {
            TierYourLifeTheme { CompositionLocalProvider(LocalWindowShape provides shape) { SectionScreenContent(state, onBack = {}) } }
        }
    }

    private fun lineIsAtTheFoot() {
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(IGDB_NOTICE_TAG))
        composeRule.onNodeWithText("Games metadata is powered by IGDB.com").assertIsDisplayed()
    }

    @Test
    fun games_sayItAfterTheLastList() {
        show(ListCategory.Games)
        lineIsAtTheFoot()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/section_games_foot.png", roborazziOptions = OPTIONS)
    }

    @Test
    @Config(qualifiers = "en-w360dp-h380dp-xhdpi")
    fun games_onAFlipsCover_sayItToo() {
        show(ListCategory.Games, shape = WindowShape.of(360.dp, 380.dp))
        composeRule.onNodeWithTag(SectionTestTags.COVER).assertExists()
        lineIsAtTheFoot()
    }

    @Test
    fun anotherSection_doesNot() {
        show(ListCategory.Food, lists = 1)
        composeRule.onNodeWithTag(IGDB_NOTICE_TAG).assertDoesNotExist()
    }

    @Test
    fun gamesWithNoLists_doNot() {
        show(ListCategory.Games, lists = 0)
        composeRule.onNodeWithTag(IGDB_NOTICE_TAG).assertDoesNotExist()
    }

    private fun topic(section: ListCategory) = composeRule.setContent {
        TierYourLifeTheme {
            TopicScreenContent(
                state = TopicUiState(name = "Souls", section = section.id, feed = CommunityFeed.Ready(summaries(section, 3))),
                onBack = {},
            )
        }
    }

    @Test
    fun aTopicWithGames_saysItToo() {
        topic(ListCategory.Games)
        lineIsAtTheFoot()
    }

    @Test
    fun aTopicElsewhere_doesNot() {
        topic(ListCategory.Food)
        composeRule.onNodeWithTag(IGDB_NOTICE_TAG).assertDoesNotExist()
    }

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))
    }
}
