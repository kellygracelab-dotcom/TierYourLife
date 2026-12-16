package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import androidx.lifecycle.SavedStateHandle
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.repository.Carried
import com.artiuillab.tieryourlife.feature.community.domain.repository.CarryRequest
import com.artiuillab.tieryourlife.feature.community.domain.repository.Carrying
import com.artiuillab.tieryourlife.feature.community.domain.repository.PublishCarrier
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Codex AD04 (A03): Delete during a first publish takes down what that publish put out; nothing is left public alone. */
class DeleteDuringPublishTest {

    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun deleteDuringFirstPublishWithdrawsNewId() = runBlocking<Unit> {
        val repository = FakeTierRepository(films())
        val community = FakeCommunityRepositoryForDetail()
        // The publish lands while Delete waits for it, and writes its id onto the board.
        val viewModel = viewModel(repository, community, Stopping { repository.setPublished(BOARD, "p-new", "sent").let { true } })

        delete(viewModel)

        assertEquals(listOf("p-new"), community.unpublished)
        assertEquals(listOf(BOARD), repository.deletedLists)
    }

    @Test
    fun aFirstPublishWithNoAnswer_isLookedFor_andTakenDown() = runBlocking<Unit> {
        val repository = FakeTierRepository(films())
        val community = FakeCommunityRepositoryForDetail(myPublished = Result.success(listOf(mine("p-other", "another-board"), mine("p-lost", UID))))
        val viewModel = viewModel(repository, community, Stopping { false })

        delete(viewModel)

        assertEquals(listOf("p-lost"), community.unpublished)
        assertEquals(listOf(BOARD), repository.deletedLists)
    }

    @Test
    fun aFirstPublishWithNoAnswer_thatCannotBeLookedFor_keepsTheBoard() = runBlocking<Unit> {
        val repository = FakeTierRepository(films())
        val community = FakeCommunityRepositoryForDetail(myPublished = Result.failure(java.io.IOException("offline")))
        val viewModel = viewModel(repository, community, Stopping { false })

        val said = async { viewModel.userMessages.first() }
        viewModel.deleteList {}

        assertEquals(UserMessage.PublishedListStillPublic, withTimeout(TIMEOUT_MS) { said.await() })
        assertTrue(community.unpublished.isEmpty())
        assertTrue(repository.deletedLists.isEmpty())
    }

    private suspend fun delete(viewModel: TierDetailViewModel) {
        val gone = CompletableDeferred<Unit>()
        viewModel.deleteList { gone.complete(Unit) }
        withTimeout(TIMEOUT_MS) { gone.await() }
    }

    private suspend fun viewModel(repository: FakeTierRepository, community: FakeCommunityRepositoryForDetail, carrier: PublishCarrier): TierDetailViewModel {
        val viewModel = testTierDetailViewModel(
            repository,
            community,
            FakeAccountRepository(FakeAccountRepository.signedIn),
            SavedStateHandle(mapOf("tierListId" to BOARD, "startInTitleEdit" to false)),
            publishCarrier = carrier,
        )
        viewModel.board.firstWithin { it is TierDetailUiState.Success }
        return viewModel
    }

    /** A first publish on its way when Delete comes: [onStop] is how it ended, true when it was answered. */
    private class Stopping(private val onStop: suspend () -> Boolean) : PublishCarrier {
        override val going = MutableStateFlow(mapOf(BOARD to Carrying(update = false)))
        override val ended = MutableSharedFlow<Carried>()
        override fun send(request: CarryRequest) = Unit
        override suspend fun stop(boardId: Long): Boolean = onStop().also { going.value = emptyMap() }
    }

    private companion object {
        const val BOARD = 1L
        const val UID = "board-uid-1"
        const val TIMEOUT_MS = 5_000L

        fun mine(id: String, boardUid: String) = PublishedListSummary(
            id = id, title = "Films", authorUid = "me", authorName = "Me", category = "film_tv", itemCount = 1, updatedAtMillis = 0, boardUid = boardUid,
        )

        fun films() = TierList(
            id = BOARD,
            uid = UID,
            title = "Films",
            category = "films",
            tiers = listOf(
                Tier(id = 10, label = "S", colorLight = "#000000", colorDark = "#000000", items = listOf(TierItem(id = 100, title = "Alien", imageUrl = null))),
                Tier(id = 20, label = "Pool", colorLight = "#000000", colorDark = "#000000", items = emptyList(), isPool = true),
            ),
        )
    }
}
