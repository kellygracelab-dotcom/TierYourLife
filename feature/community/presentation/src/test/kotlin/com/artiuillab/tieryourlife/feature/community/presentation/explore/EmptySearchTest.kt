package com.artiuillab.tieryourlife.feature.community.presentation.explore

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.presentation.followfeed.FollowingFeedUiState
import com.artiuillab.tieryourlife.feature.tier.domain.RecordingTierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

/** A search that found nothing is no dead end (UX review 23.12, item 11). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class EmptySearchTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val made = mutableListOf<String>()
    private val opened = mutableListOf<String>()

    @Test
    fun theButtonMakesTheListAskedFor_andThePopularOnesOpen() {
        show(SearchResults())

        composeRule.onNodeWithText("No lists for “sneakers” yet").assertIsDisplayed()
        composeRule.onNodeWithText("Make “Sneakers”").performClick()
        composeRule.onNodeWithText("Popular now").assertIsDisplayed()
        composeRule.onNodeWithText("Pizza styles").performClick()

        composeRule.runOnIdle {
            assertEquals(listOf("Sneakers"), made)
            assertEquals(listOf("pizza"), opened)
        }
    }

    @Test
    fun somethingFound_orStillAsked_offersNoList() {
        show(SearchResults(loading = true))
        composeRule.onNodeWithTag(ExploreTestTags.MAKE_SEARCHED).assertDoesNotExist()
        composeRule.onNodeWithText("Popular now").assertDoesNotExist()
    }

    @Test
    fun aName_hasNoSpacesAround_andACapitalFirst() {
        assertEquals("Gta 5 cars", searchedTitle("  gta 5 cars ", Locale.ENGLISH))
        assertEquals("İstanbul", searchedTitle("istanbul", Locale.forLanguageTag("tr")))
        assertEquals("80s films", searchedTitle("80s films", Locale.ENGLISH))
        assertEquals(80, searchedTitle("a".repeat(200), Locale.ENGLISH).length)
    }

    @Test
    fun twoQuickTaps_makeOneList() {
        val answer = CompletableDeferred<Long>()
        val titles = mutableListOf<String>()
        val repository = object : TierRepository by RecordingTierRepository() {
            override suspend fun createTierList(title: String, captions: List<String>): Long {
                titles += title
                return answer.await()
            }
        }
        val viewModel = MakeSearchedListViewModel(repository)
        val shown = mutableListOf<Long>()
        viewModel.make("Sneakers") { shown += it }
        viewModel.make("Sneakers") { shown += it }
        answer.complete(7)

        composeRule.waitUntil(5_000) { shown.isNotEmpty() }
        assertEquals(listOf("Sneakers"), titles)
        assertEquals(listOf(7L), shown)
    }

    private fun show(results: SearchResults) {
        val popular = PublishedListSummary(
            id = "pizza", title = "Pizza styles", authorUid = "u", authorName = "House",
            category = "food", itemCount = 22, tierColors = emptyList(), updatedAtMillis = 0,
        )
        composeRule.setContent {
            TierYourLifeTheme {
                CommunityHomeContent(
                    explore = ExploreUiState(query = "sneakers", results = results, feed = FeedPane(lists = listOf(popular), phase = FeedPhase.Ready)),
                    following = FollowingFeedUiState(),
                    destinations = CommunityDestinations(onOpenList = { opened += it.id }, onMakeList = { made += it }),
                )
            }
        }
    }
}
