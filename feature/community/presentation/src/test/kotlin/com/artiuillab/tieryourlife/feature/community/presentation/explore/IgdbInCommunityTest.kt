package com.artiuillab.tieryourlife.feature.community.presentation.explore

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.ui.IGDB_NOTICE_TAG
import com.artiuillab.tieryourlife.feature.community.domain.model.FollowedSection
import com.artiuillab.tieryourlife.feature.community.domain.model.Following
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.presentation.followfeed.FollowingFeedUiState
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** IGDB's line at the end of every feed and search of lists, whatever is in them. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-xhdpi")
class IgdbInCommunityTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val lists = List(5) {
        PublishedListSummary("l$it", "List $it", authorUid = "u", authorName = "mariia", category = "food", itemCount = 12, tierColors = listOf("#B03A32", "#3C6E99"), updatedAtMillis = 0)
    }
    private val ready = FeedPane(phase = FeedPhase.Ready, lists = lists)

    private fun home(feed: FeedPane = ready, following: FollowingFeedUiState = FollowingFeedUiState()) = composeRule.setContent {
        TierYourLifeTheme { CommunityHomeContent(explore = ExploreUiState(feed = feed), following = following) }
    }

    private fun search(results: SearchResults) = composeRule.setContent {
        TierYourLifeTheme {
            SearchResultsGrid(results, "ga", HomeLayout.Portrait, CardActions(), onRetry = {}, onOpenTopic = {})
        }
    }

    private fun lineEnds(tag: String) {
        composeRule.onNodeWithTag(tag).performScrollToNode(hasTestTag(IGDB_NOTICE_TAG))
        composeRule.onNodeWithText("Games metadata is powered by IGDB.com").assertIsDisplayed()
    }

    @Test
    fun popular_endsWithIt() {
        home()
        lineEnds(ExploreTestTags.SCREEN)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/community_igdb_foot.png", roborazziOptions = OPTIONS)
    }

    @Test
    fun following_endsWithIt() {
        home(following = FollowingFeedUiState(following = Following(emptyList(), emptyList(), listOf(FollowedSection("food"))), feed = ready))
        composeRule.onNodeWithTag(ExploreTestTags.chip(HomeChip.Following)).performClick()
        lineEnds(ExploreTestTags.FOLLOWING_FEED)
    }

    @Test
    fun aFeedThatIsNotThere_saysNothing() {
        home(feed = FeedPane(phase = FeedPhase.Failed))
        composeRule.onNodeWithTag(IGDB_NOTICE_TAG).assertDoesNotExist()
    }

    @Test
    fun aSearch_endsWithIt() {
        search(SearchResults(lists = lists))
        lineEnds(ExploreTestTags.SEARCH_RESULTS)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/search_igdb_foot.png", roborazziOptions = OPTIONS)
    }

    @Test
    fun aSearchThatFoundNothing_saysNothing() {
        search(SearchResults())
        composeRule.onNodeWithTag(IGDB_NOTICE_TAG).assertDoesNotExist()
    }

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))
    }
}
