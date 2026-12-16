package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import androidx.lifecycle.SavedStateHandle
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.community.domain.repository.Carried
import com.artiuillab.tieryourlife.feature.community.domain.repository.CarryRequest
import com.artiuillab.tieryourlife.feature.community.domain.repository.Carrying
import com.artiuillab.tieryourlife.feature.community.domain.repository.PublishCarrier
import com.artiuillab.tieryourlife.feature.community.domain.repository.Published
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.UpdateDone
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.coroutines.EmptyCoroutineContext

/** Designer, approved by Danylo 26.11.2026: Update goes on in the background; the board stays open, and says how it went. */
class BackgroundUpdateTest {

    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun update_isHandedOn_andTheSlotSaysUpdatingUntilItIsOut() = runBlocking<Unit> {
        val h = harness()

        h.update()
        assertEquals("Films", h.carrier.sent.single().board.title)

        h.carrier.end(Carried.Out(BOARD, h.carrier.sent.single().board, Published("p-1", "sent")))

        // Designer 14.12: said on the button, for a moment, rather than in a snackbar.
        h.viewModel.screen.firstWithin { !it.publish.publishing && it.publish.done == UpdateDone.Updated }
    }

    @Test
    fun anUpdateTheListAlreadyHad_saysUpToDate() = runBlocking<Unit> {
        val h = harness()
        h.update()

        h.carrier.end(Carried.Out(BOARD, h.carrier.sent.single().board, Published("p-1", "sent", unchanged = true)))

        h.viewModel.screen.firstWithin { it.publish.done == UpdateDone.UpToDate }
    }

    @Test
    fun withNoConnectionToCheck_saysTheChangesAreSafe() = runBlocking<Unit> {
        val h = harness()
        h.update()
        val said = async { h.viewModel.userMessages.firstWithin { true } }

        h.carrier.end(Carried.Refused(BOARD, update = true, reason = PublishError.Offline))

        assertEquals(UserMessage.CouldNotCheck, said.await())
    }

    @Test
    fun withNoConnection_theSlotSaysItWaitsForOne() = runBlocking<Unit> {
        val h = harness()
        h.update()

        h.carrier.going.update { it + (BOARD to Carrying(update = true, offline = true)) }

        h.viewModel.screen.firstWithin { it.publish.waitingForConnection && it.publish.publishing }
    }

    @Test
    fun overAMinute_saysOnceThatOneCanKeepGoing() = runBlocking<Unit> {
        val h = harness()
        h.update()
        val said = async { h.viewModel.userMessages.first() }

        h.carrier.going.update { it + (BOARD to Carrying(update = true, slow = true)) }

        assertEquals(UserMessage.StillUpdating, said.await())
    }

    @Test
    fun anUpdateTurnedDown_saysTheChangesAreSafe_andOffersToTryAgain() = runBlocking<Unit> {
        val h = harness()
        h.update()
        val said = async { h.viewModel.userMessages.first() }

        h.carrier.end(Carried.Refused(BOARD, update = true, reason = PublishError.Unknown))

        assertEquals(UserMessage.CouldNotUpdate, said.await())
        h.viewModel.screen.firstWithin { !it.publish.publishing }
        assertEquals(null, h.viewModel.screen.value.publish.error)
    }

    @Test
    fun aRefusalWithAReason_isSaidAsBefore() = runBlocking<Unit> {
        val h = harness()
        h.update()

        h.carrier.end(Carried.Refused(BOARD, update = true, reason = PublishError.TooLarge))

        h.viewModel.screen.firstWithin { it.publish.error == PublishError.TooLarge && !it.publish.publishing }
    }

    @Test
    fun takeItDown_duringAnUpdate_stopsItFirst() = runBlocking<Unit> {
        val h = harness()
        h.update()

        h.viewModel.setPublic(false)
        h.viewModel.board.firstWithin { (it as? TierDetailUiState.Success)?.list?.publishedId == null }

        assertEquals(listOf(BOARD), h.carrier.stopped)
    }

    /**
     * The trip is over before the board heard it start: the carrier's going
     * goes back to what the board last saw, and nothing more comes from it.
     */
    @Test
    fun aTripOverBeforeTheBoardSawIt_stillFreesTheSlot() = runBlocking<Unit> {
        val h = harness(Carrier(endsAtOnce = true))

        h.viewModel.updatePublished()

        h.viewModel.screen.firstWithin { !it.publish.publishing }
        assertEquals(1, h.carrier.sent.size)
    }

    @Test
    fun aSecondTap_whileOneIsOnItsWay_sendsNothingMore() = runBlocking<Unit> {
        val h = harness()
        h.update()

        h.viewModel.updatePublished()

        assertEquals(1, h.carrier.sent.size)
        assertFalse(h.viewModel.screen.value.publish.error != null)
        assertTrue(h.viewModel.screen.value.publish.publishing)
    }

    private class Harness(val viewModel: TierDetailViewModel, val carrier: Carrier) {
        /** Tapped, and handed on: the slot can say Updating a moment before the carrier has it. */
        suspend fun update() {
            viewModel.updatePublished()
            viewModel.screen.firstWithin { it.publish.publishing }
            carrier.going.firstWithin { BOARD in it }
            // The hand-off ends on the main thread a moment after the carrier has it; a tap before then is ignored as a double tap.
            viewModel.publicationState.firstWithin { !it.busy }
        }
    }

    private suspend fun harness(carrier: Carrier = Carrier()): Harness {
        val viewModel = testTierDetailViewModel(
            FakeTierRepository(films(), publishedId = "p-1"),
            FakeCommunityRepositoryForDetail(),
            FakeAccountRepository(FakeAccountRepository.signedIn),
            SavedStateHandle(mapOf("tierListId" to BOARD, "startInTitleEdit" to false)),
            publishCarrier = carrier,
        )
        viewModel.board.firstWithin { it is TierDetailUiState.Success }
        return Harness(viewModel, carrier)
    }

    /** Holds each trip until the test ends it; [endsAtOnce], over before the board's next turn on Main. */
    private class Carrier(private val endsAtOnce: Boolean = false) : PublishCarrier {
        override val going = MutableStateFlow(emptyMap<Long, Carrying>())
        override val ended = MutableSharedFlow<Carried>(extraBufferCapacity = 8)
        val sent = mutableListOf<CarryRequest>()
        val stopped = mutableListOf<Long>()

        override fun send(request: CarryRequest) {
            if (request.board.id in going.value) return
            sent += request
            // Queued on Main ahead of the board's collector, which then finds going as it last saw it.
            if (endsAtOnce) Dispatchers.Main.dispatch(EmptyCoroutineContext, Runnable { going.update { it - request.board.id } })
            going.update { it + (request.board.id to Carrying(update = request.board.publishedId != null)) }
        }

        override suspend fun stop(boardId: Long): Boolean {
            stopped += boardId
            going.update { it - boardId }
            return true
        }

        suspend fun end(event: Carried) {
            // Nothing replays: an end said before the board listens would be lost, as it never is in the app.
            ended.subscriptionCount.firstWithin { it > 0 }
            ended.emit(event)
            going.update { it - event.boardId }
        }
    }

    private companion object {
        const val BOARD = 1L

        fun films() = TierList(
            id = BOARD,
            title = "Films",
            category = "films",
            tiers = listOf(
                Tier(id = 10, label = "S", colorLight = "#000000", colorDark = "#000000", items = listOf(TierItem(id = 100, title = "Alien", imageUrl = null))),
                Tier(id = 20, label = "Pool", colorLight = "#000000", colorDark = "#000000", items = emptyList(), isPool = true),
            ),
        )
    }
}
