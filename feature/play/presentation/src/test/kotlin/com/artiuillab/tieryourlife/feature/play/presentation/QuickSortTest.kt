package com.artiuillab.tieryourlife.feature.play.presentation

import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.feature.play.domain.FakeSavedGames
import com.artiuillab.tieryourlife.feature.play.domain.GameKind
import com.artiuillab.tieryourlife.feature.play.domain.QUICK_SKIPPED
import com.artiuillab.tieryourlife.feature.tier.board.play.PlayRequest
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Quick sort (design brief of 22.12): fifty cards and more, one tap a card, then duels inside the first tier. */
class QuickSortTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val cards = 60
    private val unranked = board(1L to emptyList(), 2L to emptyList(), 3L to emptyList(), POOL to (1L..cards).toList())
    private val boards = MovingTierRepository(unranked)

    private fun viewModel(board: TierList = unranked, repository: MovingTierRepository = boards) = testPlayViewModel(FakeSavedGames(), repository).apply {
        clock = { 1_800_000_000_000L }
        seeds = { 7 }
        offer(PlayRequest.ownBoard(board))
    }

    private val PlayViewModel.shown get() = (state.value.stage as PlayStage.Picking).picker
    private val PlayViewModel.sorting get() = state.value.stage as PlayStage.Sorting

    private fun PlayViewModel.begin() {
        open()
        picker.start()
    }

    /** Every fourth card on top, the next below it, the third lowest, the last skipped. */
    private fun PlayViewModel.sortEveryCard() {
        while (state.value.stage is PlayStage.Sorting) duel.sort(listOf(0, 1, 2, QUICK_SKIPPED)[(sorting.sort.number - 1) % 4])
    }

    private suspend fun PlayViewModel.arranged() = (events.firstWithin { it is PlayEvent.Arranged } as PlayEvent.Arranged).board

    @Test
    fun aBigBoard_offersQuickSortFirst_andStillFourGames() {
        val vm = viewModel()
        vm.open()
        assertEquals(listOf(GameKind.Quick, GameKind.Smart, GameKind.Swiss, GameKind.Hill), vm.shown.games)
        assertEquals(GameKind.Quick, vm.shown.game)
        vm.picker.choose(GameKind.Smart)
        assertEquals(GameKind.Smart, vm.shown.game)
    }

    @Test
    fun fewerThanFifty_orOneTierToGoInto_haveNoQuickSort() {
        val vm = viewModel()
        vm.open()
        vm.picker.tapInto(0)
        assertFalse(GameKind.Quick in vm.shown.games)

        val small = board(1L to emptyList(), 2L to emptyList(), POOL to (1L..49L).toList())
        val other = viewModel(small, MovingTierRepository(small))
        other.open()
        assertEquals(PlayGames, other.shown.games)
        assertEquals(GameKind.Smart, other.shown.game)
    }

    /** Until the server keeps them: nothing new is offered, and nothing new is written. */
    @Test
    fun switchedOff_theBigBoardIsOfferedTheFourGames() {
        val vm = testPlayViewModel(FakeSavedGames(), MovingTierRepository(unranked)).apply {
            offersNewGames = false
            offer(PlayRequest.ownBoard(unranked))
            open()
        }
        assertEquals(PlayGames, vm.shown.games)
        assertEquals(GameKind.Smart, vm.shown.game)
        assertNull(vm.shown.keeps)
        assertFalse(vm.shown.newGames)
    }

    @Test
    fun sorting_thenDuelsInsideTheFirstTier_thenTheBoard() = runBlocking {
        val vm = viewModel()
        vm.begin()
        assertEquals(listOf(1L, 2L, 3L), vm.sorting.sort.tiers.map { it.group.tierId })
        assertEquals(cards, vm.sorting.sort.total)

        vm.sortEveryCard()
        val duel = (vm.state.value.stage as PlayStage.Dueling).duel
        assertEquals("T1", duel.inside)
        assertTrue(duel.canUndo)
        val total = duel.total
        while (vm.state.value.stage is PlayStage.Dueling) {
            assertTrue((vm.state.value.stage as PlayStage.Dueling).duel.total <= total)
            vm.duel.pick(first = true)
        }

        val held = vm.arranged().tiers.associate { tier -> tier.id to tier.items.map { it.id } }
        assertEquals(listOf(15, 15, 15, 15), listOf(1L, 2L, 3L, POOL).map { held.getValue(it).size })
        assertEquals((1L..cards).toSet(), held.values.flatten().toSet())
        assertNotEquals("The duels put the first tier in order", held.getValue(1L).sorted(), held.getValue(1L))
        assertEquals(held.getValue(2L).sorted(), held.getValue(2L))
        val ready = (vm.state.firstWithin { it.stage is PlayStage.Ready }.stage as PlayStage.Ready).ready
        assertEquals(45, ready.cards)
        assertEquals(2L, ready.playNext?.tierId)
        assertFalse(ready.rough)
    }

    @Test
    fun undo_takesBackADuel_thenACard() {
        val vm = viewModel()
        vm.begin()
        assertFalse(vm.sorting.sort.canUndo)
        val first = vm.sorting.sort.card
        vm.duel.sort(0)
        assertEquals(1, vm.sorting.sort.tiers.first().count)
        assertNotEquals(first, vm.sorting.sort.card)
        vm.duel.undo()
        assertEquals(first, vm.sorting.sort.card)
        assertEquals(0, vm.sorting.sort.tiers.first().count)

        vm.sortEveryCard()
        vm.duel.undo()
        assertEquals(cards, vm.sorting.sort.number)
    }

    @Test
    fun stoppedPartWay_theTiersSoFarGoOnTheList_andTheGameStays() = runBlocking {
        val vm = viewModel()
        vm.begin()
        listOf(0, 1, QUICK_SKIPPED).forEach(vm.duel::sort)
        vm.duel.stop()
        assertEquals(listOf(1, 1, 0), vm.sorting.paused!!.tiers.map { it.cards.size })
        vm.duel.putOnList()

        val board = vm.arranged()
        assertEquals(listOf(1, 1, 0, cards - 2), listOf(1L, 2L, 3L, POOL).map { id -> board.tiers.first { it.id == id }.items.size })
        assertTrue("\"sorted\":[0,1,-1]" in boards.keptGame())

        vm.offer(PlayRequest.ownBoard(boards.getTierListById(1)!!))
        vm.open()
        val offer = vm.state.firstWithin { ((it.stage as? PlayStage.Picking)?.picker)?.resume != null }.let { (it.stage as PlayStage.Picking).picker.resume!! }
        assertEquals(SortingOffer(sorted = 3, cards = cards, top = "T1"), offer.sorting)
        assertEquals(3 to cards, offer.played to offer.total)
        vm.offers.resume()
        assertEquals(4, vm.sorting.sort.number)
    }

    @Test
    fun nothingSortedYet_theCrossJustCloses_andEverythingSkippedMovesNothing() = runBlocking {
        val vm = viewModel()
        vm.begin()
        vm.duel.stop()
        assertEquals(PlayStage.Closed, vm.state.value.stage)

        vm.begin()
        repeat(cards) { vm.duel.sort(QUICK_SKIPPED) }
        vm.events.firstWithin { it == PlayEvent.Said(PlayNotice.NothingAnswered) }
        assertEquals(cards, boards.getTierListById(1)!!.tiers.first { it.isPool }.items.size)
    }

    /** Two cards in the first tier have nothing to play for: the sorting alone is the result. */
    @Test
    fun aFirstTierTooSmallToPlay_endsWithTheSorting() = runBlocking {
        val vm = viewModel()
        vm.begin()
        repeat(cards) { vm.duel.sort(if (it < 2) 0 else 1) }
        val ready = (vm.state.firstWithin { it.stage is PlayStage.Ready }.stage as PlayStage.Ready).ready
        assertEquals(0, ready.duels)
        assertEquals(cards, ready.cards)
        assertEquals(2L, ready.playNext?.tierId)

        vm.offer(PlayRequest.ownBoard(vm.arranged()))
        vm.ready.playNext()
        val inside = (vm.state.value.stage as PlayStage.Dueling).duel
        assertEquals(GameKind.Smart, inside.kind)
        assertNull(inside.inside)
    }
}
