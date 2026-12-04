package com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.TierListsTestTags
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Codex AD22: the starters name their section, and a ready list arriving late moves none of them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w320dp-h640dp")
class HomeEmptyStateTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun eachStarter_namesItsSection() {
        val created = mutableListOf<Pair<String, String>>()
        composeRule.setContent { TierYourLifeTheme { HomeEmptyState(onCreateNamedList = { title, section -> created += title to section }) } }

        (0..4).forEach { composeRule.onNodeWithTag(TierListsTestTags.suggestion(it)).performClick() }

        composeRule.runOnIdle {
            assertEquals(
                listOf("Films" to "film_tv", "Games" to "games", "Restaurants" to "food", "Albums" to "music", "Books" to "books"),
                created,
            )
        }
    }

    @Test
    fun readyListArrivalKeepsStarterActionsStable() {
        var ready by mutableStateOf<PublishedListSummary?>(null)
        composeRule.setContent { TierYourLifeTheme { HomeEmptyState(onCreateNamedList = { _, _ -> }, readyList = ready) } }
        val before = (0..4).map { composeRule.onNodeWithTag(TierListsTestTags.suggestion(it)).getUnclippedBoundsInRoot() }

        ready = PublishedListSummary(
            id = "ready",
            title = "Eurovision winners since 2000",
            authorUid = "uid",
            authorName = "Ann",
            category = "music",
            itemCount = 25,
            updatedAtMillis = 0L,
        )
        composeRule.waitForIdle()

        val after = (0..4).map { composeRule.onNodeWithTag(TierListsTestTags.suggestion(it)).getUnclippedBoundsInRoot() }
        assertEquals(before, after)
    }
}
