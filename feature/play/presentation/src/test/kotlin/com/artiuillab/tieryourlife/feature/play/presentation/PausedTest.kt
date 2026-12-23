package com.artiuillab.tieryourlife.feature.play.presentation

import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.feature.play.domain.FakeSavedGames
import com.artiuillab.tieryourlife.feature.play.domain.GameKind
import com.artiuillab.tieryourlife.feature.tier.board.play.PlayRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val KEY = "board:1"
private const val SETTLE_MS = 100L

/** ✕ during a game opens "Paused" (design brief of 22.12): the tiers so far, Put on my list, Keep playing, Continue later. */
class PausedTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val unranked = board(1L to emptyList(), 2L to emptyList(), 3L to emptyList(), POOL to (1L..6L).toList())
    private val games = FakeSavedGames()
    private val boards = MovingTierRepository(unranked)
    private val vm = testPlayViewModel(games, boards).apply {
        clock = { 1_800_000_000_000L }
        seeds = { 7 }
        offer(PlayRequest.ownBoard(unranked))
    }

    private val dueling get() = vm.state.value.stage as? PlayStage.Dueling

    @Test
    fun beforeTheFirstAnswer_theCrossCloses_asBackDoes() = runBlocking {
        vm.open()
        vm.picker.start()

        vm.duel.stop()

        vm.events.firstWithin { it == PlayEvent.Closed }
        assertEquals(PlayStage.Closed, vm.state.value.stage)
    }

    @Test
    fun afterAnAnswer_theCrossPauses_withOnlyThePlayedCardsInTheTiers() {
        vm.open()
        vm.picker.start()
        val first = dueling!!.duel
        vm.duel.pick(first = true)
        val number = dueling!!.duel.number

        vm.duel.stop()

        val paused = dueling?.paused
        assertNotNull(paused)
        paused!!
        val shown = paused.tiers.flatMap { tier -> tier.cards.map { it.item.id } }
        assertEquals(setOf(first.first.id, first.second.id), shown.toSet())
        assertTrue(paused.canApply)

        vm.duel.keepPlaying()

        assertNull(dueling!!.paused)
        assertEquals(number, dueling!!.duel.number)
    }

    @Test
    fun putOnMyList_placesWhatWasPlayed_leavesTheRestInThePool_andKeepsTheGame() = runBlocking {
        vm.open()
        vm.picker.start()
        val first = dueling!!.duel
        vm.duel.pick(first = true)
        vm.duel.stop()

        vm.duel.putOnList()

        val arranged = vm.events.firstWithin { it is PlayEvent.Arranged } as PlayEvent.Arranged
        val pool = arranged.board.tiers.single { it.isPool }.items.map { it.id }.toSet()
        val placed = arranged.board.tiers.filterNot { it.isPool }.flatMap { it.items }.map { it.id }.toSet()
        assertEquals(setOf(first.first.id, first.second.id), placed)
        assertEquals((1L..6L).toSet() - placed, pool)
        val said = vm.events.firstWithin { it is PlayEvent.Said } as PlayEvent.Said
        assertEquals(PlayNotice.BoardArranged(1), said.notice)
        eventually { games.games[KEY]?.history?.size == 1 }
        assertTrue(KEY in vm.state.value.saved)
    }

    @Test
    fun continueLater_keepsTheGame_asTheCrossDidBefore() = runBlocking {
        vm.open()
        vm.picker.start()
        vm.duel.pick(first = true)
        vm.duel.stop()

        vm.duel.quit()

        val said = vm.events.firstWithin { it is PlayEvent.Said } as PlayEvent.Said
        assertEquals(PlayNotice.GameSaved(1, 15), said.notice)
        assertEquals(PlayStage.Closed, vm.state.value.stage)
    }

    /** The message's Discard, tapped once the game is played on, is about nothing any more. */
    @Test
    fun discardAfterTheGameIsPlayedOn_leavesItsSavedCopy() = runBlocking {
        vm.open()
        vm.picker.start()
        vm.duel.pick(first = true)
        vm.duel.quit()
        vm.events.firstWithin { it is PlayEvent.Said }
        assertNotNull(games.games[KEY])

        vm.open()
        vm.state.firstWithin { (it.stage as? PlayStage.Picking)?.picker?.resume != null }
        vm.offers.resume()
        vm.notices.discardSaved()
        delay(SETTLE_MS)

        assertNotNull(games.games[KEY])
        assertNotNull(dueling)
    }

    /** A bracket's end names its winner and says its tiers are rough (design brief of 22.12). */
    @Test
    fun aBracketsEnd_namesItsWinner_andSaysItsTiersAreRough() = runBlocking {
        vm.open()
        vm.picker.choose(GameKind.Bracket)
        vm.picker.start()
        while (dueling != null) vm.duel.pick(first = true)

        eventually { vm.state.value.stage is PlayStage.Ready }
        val ready = (vm.state.value.stage as PlayStage.Ready).ready
        assertNotNull(ready.winner)
        assertTrue(ready.rough)
        assertTrue(ready.dashed.isNotEmpty())
    }

    private suspend fun eventually(condition: () -> Boolean) {
        withTimeout(5_000) {
            while (!condition()) delay(10)
        }
    }
}
