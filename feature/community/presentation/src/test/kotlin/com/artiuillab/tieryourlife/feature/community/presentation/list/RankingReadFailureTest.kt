package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.FakeOpenedLists
import com.artiuillab.tieryourlife.feature.community.domain.model.Ranking
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingDrafts
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowAfterSignIn
import com.artiuillab.tieryourlife.feature.tier.domain.RecordingTierRepository
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Codex BU05: rankings that could not be read are a read to try again, not a change that was not saved. */
class RankingReadFailureTest {

    @get:Rule
    val main = MainDispatcherRule()

    private var made: CommunityListViewModel? = null

    @After
    fun clear() {
        made?.viewModelScope?.cancel()
    }

    @Test
    fun rankingReadFailureOffersReadRetry(): Unit = runBlocking {
        val kyle = Ranking("r1", "Kyle H.", null, arrangement = listOf(1, 0), tierLabels = listOf("Top", "Next"), updatedAtMillis = 0)
        val community = TestCommunity(rankings = listOf(kyle)).apply { rankingsFail = true }
        val accounts = FakeAccountRepository()
        val viewModel = testCommunityListViewModel(
            community = community,
            tiers = RecordingTierRepository(),
            preferences = FakeAppPreferences(),
            savedStateHandle = SavedStateHandle(mapOf("publishedId" to "abc")),
            accounts = accounts,
            openedLists = FakeOpenedLists(),
            afterSignIn = FollowAfterSignIn(accounts),
            drafts = RankingDrafts.None,
        ).also { made = it }
        val opened = viewModel.state.firstWithin { it is CommunityListUiState.Success && !it.arriving } as CommunityListUiState.Success

        viewModel.rankings.load()
        val failed = viewModel.state.firstWithin { (it as? CommunityListUiState.Success)?.rankingsReadFailed == true } as CommunityListUiState.Success
        assertTrue(failed.rankings.isEmpty())
        assertFalse(failed.rankingsLoading)

        viewModel.rankings.loadMore()
        community.rankingsFail = false
        viewModel.rankings.retry()
        val read = viewModel.state.firstWithin { (it as? CommunityListUiState.Success)?.rankings?.isNotEmpty() == true } as CommunityListUiState.Success

        assertEquals(listOf("r1"), read.rankings.map { it.uid })
        assertFalse(read.rankingsReadFailed)
        assertEquals(opened.list, read.list)
    }
}
