package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import androidx.lifecycle.SavedStateHandle
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.everyCardPlaced
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The bar of a list that is out, one change at a time. Danylo, 01.01.2027: a card put back in its place lit Update up
 * for a moment before Share, as the board was ahead of the answer about what is published.
 */
class UpdateButtonSteadyTest {

    @get:Rule
    val main = MainDispatcherRule()

    private enum class Bar { Share, Update, FilledUpdate }

    private val published = TierList(
        id = 1,
        title = "Films",
        publishedId = "p-1",
        tiers = listOf(
            Tier(1, "S", "#000000", "#000000", listOf(card(1), card(2))),
            Tier(2, "A", "#000000", "#000000", listOf(card(3))),
            Tier(3, "Pool", "#000000", "#000000", emptyList(), isPool = true),
        ),
    )

    private val repository = FakeTierRepository(published, publishedId = "p-1").apply {
        comparedWith = published
        releaseMoves()
    }
    private val asked = MutableStateFlow<List<TierList>>(emptyList())
    private val seen = CopyOnWriteArrayList<Bar>()
    private val watching = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    @After
    fun stop() = watching.cancel()

    private fun card(id: Long) = TierItem(id, "Card $id", null)

    private fun barOf(screen: TierDetailScreenState): Bar? {
        val list = (screen.board as? TierDetailUiState.Success)?.list ?: return null
        return when {
            !screen.publish.publishedIsBehind -> Bar.Share
            screen.publish.updateFilled ?: everyCardPlaced(list) -> Bar.FilledUpdate
            else -> Bar.Update
        }
    }

    private suspend fun open(): TierDetailViewModel {
        answering {}
        val viewModel = testTierDetailViewModel(
            repository,
            FakeCommunityRepositoryForDetail(),
            FakeAccountRepository(FakeAccountRepository.signedIn),
            SavedStateHandle(mapOf("tierListId" to 1L, "startInTitleEdit" to false)),
        )
        watching.launch { viewModel.screen.collect { screen -> barOf(screen)?.let { if (seen.lastOrNull() != it) seen += it } } }
        asked.firstWithin { it.isNotEmpty() }
        settled()
        return viewModel
    }

    /** Each question about the published copy is noted, then waits for [answer]. */
    private fun answering(answer: suspend (TierList) -> Unit) {
        repository.beforeAnswer = { board ->
            asked.value += board
            answer(board)
        }
    }

    private suspend fun TierDetailViewModel.move(card: Long, tier: Long, position: Int) =
        withContext(Dispatchers.Main) { moveItem(card, tier, position) }

    private suspend fun TierDetailViewModel.showing(bar: Bar) = screen.firstWithin { barOf(it) == bar }

    private suspend fun askedAbout(what: (TierList) -> Boolean) = asked.firstWithin { boards -> boards.any(what) }

    /** Whatever Main still had to do is done. */
    private suspend fun settled() = repeat(3) { withContext(Dispatchers.Main) {} }

    private val inPlace: (TierList) -> Boolean = { it.tiers == published.tiers }

    @Test
    fun aCardPutBackInItsPlace_goesFromUpdateStraightToShare() = runBlocking<Unit> {
        val viewModel = open()
        viewModel.move(card = 2, tier = 3, position = 0)
        viewModel.showing(Bar.Update)

        val answer = CompletableDeferred<Unit>()
        asked.value = emptyList()
        answering { answer.await() }
        viewModel.move(card = 2, tier = 1, position = 1)
        askedAbout(inPlace)
        settled()
        assertEquals("as it was until the answer", Bar.Update, barOf(viewModel.screen.value))

        answer.complete(Unit)
        viewModel.showing(Bar.Share)
        settled()

        assertEquals(listOf(Bar.Share, Bar.Update, Bar.Share), seen)
    }

    @Test
    fun aCardPutElsewhere_fillsUpdateOnce() = runBlocking<Unit> {
        val viewModel = open()
        viewModel.move(card = 2, tier = 3, position = 0)
        viewModel.showing(Bar.Update)
        viewModel.move(card = 2, tier = 2, position = 0)
        viewModel.showing(Bar.FilledUpdate)
        settled()

        assertEquals(listOf(Bar.Share, Bar.Update, Bar.FilledUpdate), seen)
    }

    @Test
    fun anAnswerAboutABoardMovedOnSince_isNotShown() = runBlocking<Unit> {
        val viewModel = open()
        viewModel.move(card = 2, tier = 3, position = 0)
        viewModel.showing(Bar.Update)

        val late = CompletableDeferred<Unit>()
        asked.value = emptyList()
        answering { if (inPlace(it)) late.await() }
        viewModel.move(card = 2, tier = 1, position = 1)
        askedAbout(inPlace)
        // On Main in one go: the next move is made, and only then the answer about the board before it comes.
        withContext(Dispatchers.Main) {
            viewModel.moveItem(3, 1, 0)
            late.complete(Unit)
        }
        viewModel.showing(Bar.FilledUpdate)
        settled()

        assertEquals(listOf(Bar.Share, Bar.Update, Bar.FilledUpdate), seen)
    }

    @Test
    fun aRemovedCardUndone_isBackToShareAtOnce() = runBlocking<Unit> {
        val viewModel = open()
        withContext(Dispatchers.Main) { viewModel.deleteItem(2) }
        viewModel.showing(Bar.FilledUpdate)
        withContext(Dispatchers.Main) { viewModel.restoreItem(2) }
        viewModel.showing(Bar.Share)
        settled()

        assertEquals(listOf(Bar.Share, Bar.FilledUpdate, Bar.Share), seen)
    }
}
