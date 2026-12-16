package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import androidx.lifecycle.SavedStateHandle
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.domain.model.BoardFull
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft
import com.artiuillab.tieryourlife.feature.tier.domain.model.RemovedTierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItemSource
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListDisplayMode
import com.artiuillab.tieryourlife.feature.tier.domain.model.TrashEntry
import com.artiuillab.tieryourlife.feature.tier.domain.repository.PublishedStanding
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val AWAIT_TIMEOUT_MILLIS = 5_000L

class TierDetailViewModelErrorsTest {

    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun aFailingMoveRollsTheOptimisticChangeBackAndReportsIt() = runBlocking {
        val repository = FailingTierRepository(twoTiers())
        val viewModel = testTierDetailViewModel(repository, FakeCommunityRepositoryForDetail(), FakeAccountRepository(), savedStateHandle())
        awaitSuccess(viewModel)

        viewModel.moveItem(itemId = 1L, toTierId = 20L, toPosition = 0)

        val message = withTimeout(AWAIT_TIMEOUT_MILLIS) { viewModel.userMessages.first() }
        assertEquals(UserMessage.ActionFailed, message)

        val state = withTimeout(AWAIT_TIMEOUT_MILLIS) {
            viewModel.board.firstWithin { it is TierDetailUiState.Success && it.list == repository.stored }
        } as TierDetailUiState.Success
        assertEquals(listOf(1L), state.list.tiers.first { it.id == 10L }.items.map { it.id })
        assertTrue(state.list.tiers.first { it.id == 20L }.items.isEmpty())
    }

    @Test
    fun aFailingMutationDoesNotTakeTheScreenDown() = runBlocking {
        val repository = FailingTierRepository(twoTiers())
        val viewModel = testTierDetailViewModel(repository, FakeCommunityRepositoryForDetail(), FakeAccountRepository(), savedStateHandle())
        awaitSuccess(viewModel)

        viewModel.renameTierList("New title")
        withTimeout(AWAIT_TIMEOUT_MILLIS) { viewModel.userMessages.first() }

        val state = withTimeout(AWAIT_TIMEOUT_MILLIS) { viewModel.board.firstWithin { it is TierDetailUiState.Success } }
        assertTrue(state is TierDetailUiState.Success)
    }

    @Test
    fun readErrorCanRetryWithoutClaimingBoardMissing() = runBlocking {
        val repository = FailingTierRepository(twoTiers(), failReads = true)
        val viewModel = testTierDetailViewModel(repository, FakeCommunityRepositoryForDetail(), FakeAccountRepository(), savedStateHandle())

        withTimeout(AWAIT_TIMEOUT_MILLIS) { viewModel.board.firstWithin { it == TierDetailUiState.ReadFailed } }

        repository.failReads = false
        viewModel.retryRead()
        val state = withTimeout(AWAIT_TIMEOUT_MILLIS) {
            viewModel.board.firstWithin { it is TierDetailUiState.Success }
        } as TierDetailUiState.Success
        assertEquals(repository.stored, state.list)
    }

    @Test
    fun aBoardThatIsNotThere_isNotFound_andNotOfferedAgain() = runBlocking {
        val repository = FailingTierRepository(twoTiers(), missing = true)
        val viewModel = testTierDetailViewModel(repository, FakeCommunityRepositoryForDetail(), FakeAccountRepository(), savedStateHandle())

        withTimeout(AWAIT_TIMEOUT_MILLIS) { viewModel.board.firstWithin { it == TierDetailUiState.NotFound } }
        viewModel.retryRead()
        assertEquals(TierDetailUiState.NotFound, viewModel.screen.value.board)
    }

    @Test
    fun aFullBoard_saysSo_andWhatToDo_ratherThanThatItFailed() = runBlocking {
        val some = testTierDetailViewModel(FailingTierRepository(twoTiers(), full = BoardFull(added = 1, firstAddedId = 33L)), FakeCommunityRepositoryForDetail(), FakeAccountRepository(), savedStateHandle())
        awaitSuccess(some)
        some.addItemsToPool(listOf(PoolItemDraft("Alien", null), PoolItemDraft("Arrival", null)))
        assertEquals(UserMessage.BoardFull(TierList.MAX_CARDS, someWentIn = true), withTimeout(AWAIT_TIMEOUT_MILLIS) { some.userMessages.first() })

        assertEquals(33L, some.screen.value.addedPoolCard)
        some.poolCardShown(33L)
        assertEquals(null, some.screen.value.addedPoolCard)

        val none = testTierDetailViewModel(FailingTierRepository(twoTiers(), full = BoardFull(added = 0)), FakeCommunityRepositoryForDetail(), FakeAccountRepository(), savedStateHandle())
        awaitSuccess(none)
        none.addItemToPool("Alien", imageUrl = null)
        assertEquals(UserMessage.BoardFull(TierList.MAX_CARDS, someWentIn = false), withTimeout(AWAIT_TIMEOUT_MILLIS) { none.userMessages.first() })
        assertEquals(null, none.screen.value.addedPoolCard)
    }

    private suspend fun awaitSuccess(viewModel: TierDetailViewModel) {
        withTimeout(AWAIT_TIMEOUT_MILLIS) { viewModel.board.firstWithin { it is TierDetailUiState.Success } }
    }

    private fun savedStateHandle(startInTitleEdit: Boolean = false) = SavedStateHandle(
        mapOf("tierListId" to 1L, "startInTitleEdit" to startInTitleEdit),
    )

    private fun twoTiers() = TierList(
        id = 1L,
        title = "List",
        displayMode = TierListDisplayMode.WRAP,
        tiers = listOf(
            Tier(
                id = 10L,
                label = "S",
                caption = null,
                colorLight = "#FFFFFF",
                colorDark = "#000000",
                isPool = false,
                items = listOf(TierItem(id = 1L, title = "Dune", imageUrl = null, source = TierItemSource.MANUAL)),
            ),
            Tier(
                id = 20L,
                label = "Pool",
                caption = null,
                colorLight = "#FFFFFF",
                colorDark = "#000000",
                isPool = true,
                items = emptyList(),
            ),
        ),
    )
}

private class FailingTierRepository(
    val stored: TierList,
    @Volatile var failReads: Boolean = false,
    private val full: BoardFull? = null,
    private val missing: Boolean = false,
) : TierRepository {

    override suspend fun createFromTemplate(
        title: String,
        authorName: String,
        tiers: List<Tier>,
        items: List<TierItem>,
        takenFrom: String?,
    ): Long = 0

    override suspend fun setRankingOf(id: Long, listId: String?) = Unit

    override suspend fun setPublished(id: Long, publishedId: String?, fingerprint: String?) = Unit

    override suspend fun publishedStanding(): PublishedStanding = PublishedStanding()

    override suspend fun boardPublishedAs(publishedId: String): TierList? = null

    override suspend fun setFavouritedAt(id: Long, at: Long?) = Unit

    override suspend fun setCategory(id: Long, category: String?) = Unit

    override suspend fun setAnonymous(id: Long, anonymous: Boolean) = Unit
    override suspend fun setPlay(id: Long, play: String?) = Unit

    override suspend fun setCover(id: Long, pictures: List<String>) = Unit
    override suspend fun setCoverFocus(id: Long, focus: CoverFocus?) = Unit
    override suspend fun setTopic(id: Long, topicId: String?, topicName: String?, newTopicName: String?) = Unit

    override suspend fun getTierListById(id: Long): TierList? {
        if (failReads) throw IllegalStateException("read failed")
        return stored.takeUnless { missing }
    }

    override suspend fun moveItem(itemId: Long, toTierId: Long, toPosition: Int) = fail()

    override suspend fun renameTierList(id: Long, title: String) = fail()

    override suspend fun deleteTierListPermanently(id: Long) = fail()

    override suspend fun getAllTierLists(): List<TierList> = fail()

    override suspend fun createTierList(title: String, captions: List<String>): Long = fail()

    override suspend fun setTierListDisplayMode(id: Long, displayMode: TierListDisplayMode) = fail()

    override suspend fun addItemToPool(
        tierListId: Long,
        title: String,
        imageUrl: String?,
        source: TierItemSource,
    ): Long = throw full ?: fail()

    override suspend fun addItemsToPool(tierListId: Long, items: List<PoolItemDraft>) = throw full ?: fail()

    override suspend fun attachImageToItem(itemId: Long, sourceUri: String) = fail()

    override suspend fun addTier(
        tierListId: Long,
        label: String,
        caption: String?,
        colorLight: String,
        colorDark: String,
    ): Long = fail()

    override suspend fun renameTier(id: Long, label: String, caption: String?) = fail()

    override suspend fun updateTierColors(id: Long, colorLight: String, colorDark: String) = fail()

    override suspend fun deleteTierToPool(id: Long) = fail()

    override suspend fun restoreTier(
        tierListId: Long,
        label: String,
        caption: String?,
        colorLight: String,
        colorDark: String,
        position: Int,
        itemIds: List<Long>,
    ) = fail()

    override suspend fun reorderTiers(orderedTierIds: List<Long>) = fail()

    override suspend fun deleteTierLists(ids: List<Long>) = fail()

    override suspend fun restoreTierLists(ids: List<Long>) = fail()

    override suspend fun deleteTierItem(id: Long): RemovedTierItem? = fail()

    override suspend fun restoreTierItem(removed: RemovedTierItem) = fail()
    override suspend fun forgetRemovedTierItem(removed: RemovedTierItem) = fail()

    override suspend fun deleteTierItemPermanently(id: Long) = fail()

    override suspend fun emptyTrash(keepingListIds: Set<Long>) = fail()

    override suspend fun getTrashEntries(): List<TrashEntry> = fail()

    private fun fail(): Nothing = throw IllegalStateException("storage failed")
}
