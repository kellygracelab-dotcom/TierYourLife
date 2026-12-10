package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.community.domain.model.Ranking
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Codex BU05 and BU12 in the Rankings sheet: a read that failed, and an author with no name. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp")
class RankingsReadAndNamesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val list = CommunityListUiState.Success(
        list = TierList(id = 0, title = "Every A24 film", tiers = emptyList()),
        authorName = "Olena M.",
        authorUid = "author-1",
        knowsTheirs = true,
        rankingCount = 2,
    )

    private fun show(state: CommunityListUiState.Success, onRetry: () -> Unit = {}) {
        composeRule.setContent {
            TierYourLifeTheme {
                RankingsSheet(state = state, onDismiss = {}, onChoose = {}, onLoadMore = {}, onWithdraw = {}, onRetry = onRetry)
            }
        }
    }

    @Test
    fun rankingReadFailureOffersReadRetry() {
        var retries = 0
        show(list.copy(rankingsReadFailed = true), onRetry = { retries++ })

        composeRule.onNodeWithTag(CommunityListTestTags.RANKINGS_READ_FAILED)
            .assert(hasText("Couldn’t load the rankings."))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        composeRule.onNodeWithTag(CommunityListTestTags.RANKINGS_EMPTY).assertDoesNotExist()
        composeRule.onNodeWithTag(CommunityListTestTags.RANKINGS_RETRY).performClick()
        assertEquals(1, retries)
    }

    @Test
    fun nobodyRankedYet_isNotAReadThatFailed() {
        show(list.copy(knowsTheirs = false, rankingCount = 0))

        composeRule.onNodeWithTag(CommunityListTestTags.RANKINGS_EMPTY).assertExists()
        composeRule.onNodeWithTag(CommunityListTestTags.RANKINGS_READ_FAILED).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "ru-w411dp-h891dp")
    fun unnamedRankingLocalizesWithoutRenamingRealAuthor_inRussian() = namesRead(unnamed = "Кто-то")

    @Test
    @Config(qualifiers = "uk-w411dp-h891dp")
    fun unnamedRankingLocalizesWithoutRenamingRealAuthor_inUkrainian() = namesRead(unnamed = "Хтось")

    // The data layer blanks the service's stand-in (AuthorNameMissingTest); a person called Anonymous keeps the name.
    private fun namesRead(unnamed: String) {
        val nameless = Ranking("u1", "", null, emptyList(), listOf("S"), 1)
        val anonymous = Ranking("u2", "Anonymous", null, emptyList(), listOf("S"), 1)
        show(list.copy(rankings = listOf(nameless, anonymous)))

        composeRule.onNodeWithTag(CommunityListTestTags.ranking("u1")).assert(hasText(unnamed))
        composeRule.onNodeWithTag(CommunityListTestTags.ranking("u2")).assert(hasText("Anonymous"))
    }
}
