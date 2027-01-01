package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import androidx.lifecycle.SavedStateHandle
import com.artiuillab.tieryourlife.core.settings.ReviewMoments
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.push.domain.FakePushAsks
import com.artiuillab.tieryourlife.feature.push.domain.PushAsks
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Five cards placed one after another finish the board, a moment later; its last card alone does on the way out. */
class TierDetailReviewMomentTest {

    @get:Rule
    val main = MainDispatcherRule()

    private class Recorded : ReviewMoments {
        val finished = mutableListOf<Int>()

        override fun listFinished(cards: Int) {
            finished += cards
        }

        override val asks: Flow<Unit> = emptyFlow()
    }

    @Test
    fun theLastCardPlaced_finishesTheList_onlyOnce() = runBlocking {
        val moments = Recorded()
        val viewModel = opened(moments, placed = 0, pool = 5)

        withContext(Dispatchers.Main) { (100L..104L).forEach { viewModel.moveItem(it, toTierId = 10, toPosition = 0) } }
        assertEquals("not before the pause", emptyList<Int>(), moments.finished)
        withTimeoutOrNull(3_000) { while (moments.finished.isEmpty()) delay(20) }
        assertEquals(listOf(5), moments.finished)

        withContext(Dispatchers.Main) { viewModel.moveItem(103, toTierId = 10, toPosition = 4) }
        delay(ReviewMoments.FINISHED_PAUSE_MS + 300)

        assertEquals(listOf(5), moments.finished)
    }

    @Test
    fun theLastCardAlone_finishesTheList_onlyOnTheWayOut() = runBlocking {
        val moments = Recorded()
        val asks = FakePushAsks()
        val viewModel = opened(moments, placed = 4, pool = 1, asks)

        withContext(Dispatchers.Main) { viewModel.moveItem(104, toTierId = 10, toPosition = 0) }
        delay(ReviewMoments.FINISHED_PAUSE_MS + 300)
        assertEquals(emptyList<Int>(), moments.finished)
        assertEquals(0, asks.record.finished)

        withContext(Dispatchers.Main) { viewModel.finishing.leftByBack() }
        assertEquals(listOf(5), moments.finished)
        assertEquals(1, asks.record.finished)
    }

    private suspend fun opened(moments: ReviewMoments, placed: Int, pool: Int, asks: PushAsks = PushAsks.None): TierDetailViewModel {
        val viewModel = testTierDetailViewModel(
            FakeTierRepository(board(placed, pool)),
            FakeCommunityRepositoryForDetail(),
            FakeAccountRepository(),
            SavedStateHandle(mapOf("tierListId" to 1L, "startInTitleEdit" to false)),
            reviewMoments = moments,
            pushAsks = asks,
        )
        viewModel.board.firstWithin { it is TierDetailUiState.Success }
        return viewModel
    }

    private fun cards(from: Int, count: Int) = List(count) { TierItem(id = 100L + from + it, title = "Card", imageUrl = null) }

    private fun board(placed: Int, pool: Int): TierList = TierList(
        id = 1,
        title = "Sci-fi films",
        tiers = listOf(
            Tier(
                id = 10,
                label = "S",
                colorLight = "#000000",
                colorDark = "#000000",
                items = cards(0, placed),
            ),
            Tier(
                id = 30,
                label = "Pool",
                colorLight = "#000000",
                colorDark = "#000000",
                items = cards(placed, pool),
                isPool = true,
            ),
        ),
    )
}
