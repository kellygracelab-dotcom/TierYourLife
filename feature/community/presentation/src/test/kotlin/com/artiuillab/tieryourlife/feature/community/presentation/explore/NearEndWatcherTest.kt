package com.artiuillab.tieryourlife.feature.community.presentation.explore

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.presentation.components.CommunityFeedList
import com.artiuillab.tieryourlife.feature.community.presentation.feed.CommunityFeed
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Danylo 19.12: the next page came only after scrolling up and back down, when more became possible at the foot. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en")
class NearEndWatcherTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun summary(n: Int) = PublishedListSummary(
        id = "l-$n",
        title = "List $n",
        authorUid = "u",
        authorName = "Author",
        category = "food",
        itemCount = 3,
        updatedAtMillis = 0,
    )

    @Test
    fun somebodyAlreadyAtTheFoot_getsTheNextPageAsked_whenMoreBecomesPossible_withoutScrolling() {
        var pane by mutableStateOf(FeedPane(lists = (1..4).map(::summary), phase = FeedPhase.Ready, canLoadMore = false))
        var asked = 0
        composeRule.setContent {
            val grid = rememberLazyGridState()
            NearEndWatcher(grid, pane) { if (pane.canLoadMore && !pane.loadingMore) asked++ }
            LazyVerticalGrid(GridCells.Fixed(2), state = grid, modifier = Modifier.size(400.dp)) {
                items(pane.lists.size) { Box(Modifier.size(50.dp)) }
            }
        }
        composeRule.waitForIdle()
        assertEquals(0, asked)

        pane = pane.copy(canLoadMore = true)
        composeRule.waitForIdle()
        assertEquals(1, asked)
    }

    @Test
    fun anAuthorsFeed_alreadyAtTheFoot_asksForTheNextPage_whenMoreBecomesPossible_withoutScrolling() {
        var feed by mutableStateOf<CommunityFeed>(CommunityFeed.Ready(lists = (1..2).map(::summary), canLoadMore = false))
        var asked = 0
        composeRule.setContent {
            TierYourLifeTheme {
                CommunityFeedList(
                    feed = feed,
                    category = null,
                    onSelectCategory = {},
                    onOpen = {},
                    onRetry = {},
                    onNearEnd = { if ((feed as? CommunityFeed.Ready)?.canLoadMore == true) asked++ },
                )
            }
        }
        composeRule.waitForIdle()
        assertEquals(0, asked)

        feed = (feed as CommunityFeed.Ready).copy(canLoadMore = true)
        composeRule.waitForIdle()
        assertEquals(1, asked)
    }
}
