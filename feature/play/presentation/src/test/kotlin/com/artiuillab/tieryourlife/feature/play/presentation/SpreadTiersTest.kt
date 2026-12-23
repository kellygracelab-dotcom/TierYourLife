package com.artiuillab.tieryourlife.feature.play.presentation

import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.feature.play.domain.FakeSavedGames
import com.artiuillab.tieryourlife.feature.tier.board.play.PlayRequest
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** A board of one tier is placed into S–D (design brief of 22.12): the tiers come with the game and go with its Undo. */
class SpreadTiersTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val films = board(1L to (1L..12L).toList(), POOL to emptyList())
    private val boards = MovingTierRepository(films)

    private fun viewModel(board: TierList = films) = testPlayViewModel(FakeSavedGames(), boards).apply {
        clock = { 1_800_000_000_000L }
        seeds = { 7 }
        offer(PlayRequest.ownBoard(board))
        open()
    }

    private val PlayViewModel.shown get() = (state.value.stage as PlayStage.Picking).picker
    private val labels get() = boards.board.tiers.map { it.label }

    private suspend fun PlayViewModel.said() = (events.firstWithin { it is PlayEvent.Said } as PlayEvent.Said).notice

    /** The tiers are written to the board first, so the first duel comes a moment later. */
    private suspend fun PlayViewModel.startSpread() {
        picker.spread()
        picker.start()
        state.firstWithin { it.stage is PlayStage.Dueling }
    }

    private fun oneTier(label: String) = films.copy(tiers = films.tiers.map { if (it.isPool) it else it.copy(label = label) })

    @Test
    fun onlyABoardOfOneTier_isOfferedTheLetters() {
        assertEquals(listOf("S", "A", "B", "C", "D", "T1"), spreadOf(films)!!.tiers.map { it.label })
        assertNull(spreadOf(board(1L to listOf(1L, 2L), 2L to emptyList(), POOL to emptyList())))
        assertNull(spreadOf(board(POOL to listOf(1L, 2L))))
    }

    @Test
    fun aTierNamedByALetter_standsForIt() {
        val tiers = spreadOf(oneTier("a"))!!.tiers
        assertEquals(listOf("S", "a", "B", "C", "D"), tiers.map { it.label })
        assertEquals(1L, tiers[1].tierId)
    }

    @Test
    fun theLettersAreChosen_andTheBoardWaitsForTheGame() {
        val vm = viewModel()
        vm.picker.spread()
        assertEquals(listOf("S", "A", "B", "C", "D"), vm.shown.into.map { it.label })
        assertFalse(vm.shown.leaveRest)
        assertNull(vm.shown.spread)
        vm.picker.dismiss()
        assertEquals(films, boards.board)
    }

    @Test
    fun theGameFillsTheNewTiers_andUndoTakesThemBack() = runBlocking {
        val vm = viewModel()
        vm.startSpread()
        assertEquals(listOf("S", "A", "B", "C", "D", "T1", "Pool"), labels)
        vm.playToTheEnd()
        vm.state.firstWithin { it.stage is PlayStage.Ready }
        assertEquals(12, boards.board.tiers.take(5).sumOf { it.items.size })
        assertEquals(0, boards.board.tiers.single { it.id == 1L }.items.size)

        vm.ready.dismiss()
        val duels = (vm.said() as PlayNotice.BoardArranged).duels
        vm.notices.undoArrange()
        assertEquals(PlayNotice.GameUndone(duels, canRedo = false), vm.said())
        assertEquals(films.ids(), boards.board.ids())
    }

    @Test
    fun aGameLeftBeforeItsFirstAnswer_leavesNoTiers() = runBlocking {
        val vm = viewModel()
        vm.startSpread()
        assertEquals(7, labels.size)
        vm.duel.quit()
        vm.events.firstWithin { it is PlayEvent.Arranged && it.undone }
        assertEquals(films.ids(), boards.board.ids())
    }

    /** The game knows its new tiers from the moment it is shown, not a line later. */
    @Test
    fun aGameLeftAsItAppears_leavesNoTiers() = runBlocking {
        val vm = viewModel()
        val leaving = launch(Dispatchers.Unconfined) {
            vm.state.first { it.stage is PlayStage.Dueling }
            vm.duel.quit()
        }
        vm.picker.spread()
        vm.picker.start()
        vm.events.firstWithin { it is PlayEvent.Arranged && it.undone }
        leaving.join()
        assertEquals(films.ids(), boards.board.ids())
    }

    @Test
    fun aGamePutDown_keepsItsTiers_untilItIsDiscarded() = runBlocking {
        val vm = viewModel()
        vm.startSpread()
        vm.duel.pick(first = true)
        vm.duel.quit()
        vm.said()
        assertEquals(7, labels.size)
        vm.notices.discardSaved()
        vm.events.firstWithin { it is PlayEvent.Arranged && it.undone }
        assertEquals(films.ids(), boards.board.ids())
    }
}
