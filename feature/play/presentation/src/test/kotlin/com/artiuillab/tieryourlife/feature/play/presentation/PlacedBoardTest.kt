package com.artiuillab.tieryourlife.feature.play.presentation

import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.feature.play.domain.FakeSavedGames
import com.artiuillab.tieryourlife.feature.play.domain.GameKind
import com.artiuillab.tieryourlife.feature.tier.board.play.PlayRequest
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** A board already placed (design brief of 22.12): the new cards find their places and the edges are checked, and nothing else moves. */
class PlacedBoardTest {

    @get:Rule
    val main = MainDispatcherRule()

    /** Lower numbers are better: every tier is in order, and 25 and 45 are new. */
    private val placed = board(
        1L to listOf(10L, 20L, 30L),
        2L to listOf(40L, 50L, 60L),
        3L to emptyList(),
        4L to listOf(70L, 80L, 90L),
        POOL to listOf(25L, 45L, 95L),
    )

    private fun viewModel(board: TierList) = testPlayViewModel(FakeSavedGames(), MovingTierRepository(board)).apply {
        clock = { 1_800_000_000_000L }
        seeds = { 7 }
        offer(PlayRequest.ownBoard(board))
        open()
    }

    private val PlayViewModel.dueling get() = (state.value.stage as? PlayStage.Dueling)?.duel

    /** Answers as somebody who always likes the lower number. */
    private fun PlayViewModel.playByNumber(): Int {
        var duels = 0
        while (true) {
            val duel = dueling ?: return duels
            this.duel.pick(first = duel.first.id < duel.second.id)
            duels++
        }
    }

    private suspend fun PlayViewModel.arranged(): Map<Long, List<Long>> =
        (events.firstWithin { it is PlayEvent.Arranged } as PlayEvent.Arranged).board.tiers.associate { tier -> tier.id to tier.items.map { it.id } }

    private suspend fun PlayViewModel.result() = (state.firstWithin { it.stage is PlayStage.Ready }.stage as PlayStage.Ready).ready

    @Test
    fun theOffer_countsWhatIsPlacedAndWhatWaits() {
        val offer = (viewModel(placed).state.value.stage as PlayStage.Picking).picker.keeps
        assertEquals(PlacedOffer(placed = 9, fresh = 3, placeDuels = 6, edgeDuels = 6), offer)
    }

    @Test
    fun aBoardHardlyPlaced_orWithOneTierFilled_hasNoOffer() {
        assertNull(placedOffer(board(1L to listOf(1L), 2L to listOf(2L), POOL to listOf(3L, 4L, 5L))))
        assertNull(placedOffer(board(1L to listOf(1L, 2L, 3L), 2L to emptyList(), POOL to listOf(4L))))
    }

    @Test
    fun newCards_findTheirTiers_andNothingElseMoves() = runBlocking {
        val vm = viewModel(placed)
        vm.offers.placeNew()
        assertEquals(3, vm.dueling!!.cards)
        assertTrue(vm.playByNumber() <= 6)

        val held = vm.arranged()
        assertEquals(listOf(10L, 20L, 25L, 30L), held[1L])
        assertEquals(listOf(40L, 50L, 45L, 60L), held[2L])
        assertEquals(emptyList<Long>(), held[3L])
        assertEquals(listOf(70L, 80L, 90L, 95L), held[4L])
        assertEquals(emptyList<Long>(), held[POOL])
        assertEquals(3, vm.result().cards)
    }

    @Test
    fun aSkippedNewCard_staysInCardsLeft() = runBlocking {
        val vm = viewModel(placed)
        vm.offers.placeNew()
        vm.duel.skip()
        vm.playByNumber()
        assertEquals(listOf(25L), vm.arranged()[POOL])
        assertEquals(2, vm.result().cards)
    }

    @Test
    fun edgesInOrder_moveNothing_andLeaveNothingToUndo() = runBlocking {
        val vm = viewModel(placed)
        vm.offers.checkEdges()
        vm.playByNumber()
        val ready = vm.result()
        assertEquals(GameKind.Edges to 0, ready.kind to ready.cards)
        assertEquals(placed.tiers, ready.board.tiers)
        vm.ready.dismiss()
        val events = mutableListOf<PlayEvent>()
        withTimeoutOrNull(200) { vm.events.first { !events.add(it) } }
        assertEquals(listOf<PlayEvent>(PlayEvent.Closed), events)
    }

    @Test
    fun edgesHeldSoFar_haveNothingToPutOnTheList() {
        val vm = viewModel(placed)
        vm.offers.checkEdges()
        vm.duel.pick(first = vm.dueling!!.first.id < vm.dueling!!.second.id)
        vm.duel.stop()
        assertFalse((vm.state.value.stage as PlayStage.Dueling).paused!!.canApply)
    }

    @Test
    fun aCardThatLosesAtItsEdge_dropsUnderTheOnesItLostTo() = runBlocking {
        val vm = viewModel(board(1L to listOf(10L, 20L, 99L), 2L to listOf(40L, 50L, 60L), POOL to emptyList()))
        vm.offers.checkEdges()
        vm.playByNumber()
        val held = vm.arranged()
        assertEquals(listOf(10L, 20L), held[1L])
        assertEquals(listOf(40L, 50L, 99L, 60L), held[2L])
        assertEquals(1, vm.result().cards)
    }

    @Test
    fun theNewCardsPutOnTheListPartWay_andTheGamePlayedOn_endTheSame() = runBlocking {
        val repository = MovingTierRepository(placed)
        val vm = testPlayViewModel(FakeSavedGames(), repository).apply {
            clock = { 1_800_000_000_000L }
            seeds = { 7 }
            offer(PlayRequest.ownBoard(placed))
            open()
        }
        vm.offers.placeNew()
        repeat(2) { vm.duel.pick(first = vm.dueling!!.first.id < vm.dueling!!.second.id) }
        vm.duel.stop()
        vm.duel.putOnList()
        assertEquals(listOf(10L, 20L, 25L, 30L), vm.arranged()[1L])

        vm.offer(PlayRequest.ownBoard(repository.getTierListById(1)!!))
        vm.open()
        vm.state.firstWithin { (it.stage as? PlayStage.Picking)?.picker?.resume != null }
        vm.offers.resume()
        vm.playByNumber()
        assertEquals(listOf(70L, 80L, 90L, 95L), vm.arranged()[4L])
        assertEquals(listOf(10L, 20L, 25L, 30L), repository.getTierListById(1)!!.tiers.first { it.id == 1L }.items.map { it.id })
    }
}
