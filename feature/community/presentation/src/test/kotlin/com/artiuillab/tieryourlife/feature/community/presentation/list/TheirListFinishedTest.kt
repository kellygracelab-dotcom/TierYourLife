package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.core.settings.ReviewMoments
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.core.testing.onMain
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.FakeOpenedLists
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowAfterSignIn
import com.artiuillab.tieryourlife.feature.tier.domain.RecordingTierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** When someone else's list, ranked by hand, counts as finished: the same rule as on one's own board. */
class TheirListFinishedTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val made = mutableListOf<CommunityListViewModel>()

    @After
    fun clear() {
        made.forEach { it.viewModelScope.cancel() }
    }

    private class RecordedMoments : ReviewMoments {
        val finished = mutableListOf<Int>()

        override fun listFinished(cards: Int) {
            finished += cards
        }

        override val asks: Flow<Unit> = emptyFlow()
    }

    private suspend fun rankedToTheLastCard(cards: Int, moments: ReviewMoments): CommunityListViewModel {
        val community = TestCommunity(cards = List(cards) { TierItem(it.toLong(), "Card $it", null) })
        val accounts = FakeAccountRepository()
        val viewModel = testCommunityListViewModel(
            community = community,
            tiers = RecordingTierRepository(),
            preferences = FakeAppPreferences(),
            savedStateHandle = SavedStateHandle(mapOf("publishedId" to "abc")),
            accounts = accounts,
            openedLists = FakeOpenedLists(),
            afterSignIn = FollowAfterSignIn(accounts),
            reviewMoments = moments,
        ).also { made += it }
        val loaded = viewModel.state.firstWithin { it is CommunityListUiState.Success } as CommunityListUiState.Success
        viewModel.show(Showing.Mine)
        val target = loaded.mine.tiers.first { !it.isPool }
        loaded.mine.tiers.first { it.isPool }.items.forEach { viewModel.moveItem(it.id, target.id, 0) }
        return viewModel
    }

    // Someone else's list ranked to its last card is a finished list too (Marketing 18.11), a moment after the drop.
    @Test
    fun rankingTheirListToTheLastCard_finishesIt() = onMain {
        val moments = RecordedMoments()
        rankedToTheLastCard(5, moments)
        withTimeoutOrNull(3_000) { while (moments.finished.isEmpty()) delay(20) }

        assertEquals(listOf(5), moments.finished)
    }

    // A card taken back and placed again is fewer than five: it waits for the way out (Danylo, 01.01).
    @Test
    fun theirListFinishedAgainByOneCard_isToldOnTheWayOut() = onMain {
        val moments = RecordedMoments()
        val viewModel = rankedToTheLastCard(5, moments)
        withTimeoutOrNull(3_000) { while (moments.finished.isEmpty()) delay(20) }
        val mine = (viewModel.state.value as CommunityListUiState.Success).mine
        val tier = mine.tiers.first { !it.isPool }

        viewModel.moveItem(tier.items.first().id, mine.tiers.first { it.isPool }.id, 0)
        viewModel.moveItem(tier.items.first().id, tier.id, 0)
        delay(ReviewMoments.FINISHED_PAUSE_MS + 300)
        assertEquals(listOf(5), moments.finished)

        viewModel.finishing.leftByBack()
        assertEquals(listOf(5, 5), moments.finished)
    }

    @Test
    fun hidingTheirFinishedList_isNoMomentToAsk() = onMain {
        val moments = RecordedMoments()
        val viewModel = rankedToTheLastCard(5, moments)

        viewModel.hide()
        viewModel.finishing.leftByBack()

        assertEquals(emptyList<Int>(), moments.finished)
    }
}
