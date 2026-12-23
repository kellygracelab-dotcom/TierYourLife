package com.artiuillab.tieryourlife.feature.play.presentation

import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.feature.play.domain.FakeSavedGames
import com.artiuillab.tieryourlife.feature.play.domain.GameKind
import com.artiuillab.tieryourlife.feature.tier.board.play.PlayRequest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** "Place into" (design brief of 22.12): the run of tiers a result goes into, and what happens to the rest. */
class PlaceIntoTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val unranked = board(1L to emptyList(), 2L to emptyList(), 3L to emptyList(), 4L to emptyList(), POOL to (1L..12L).toList())
    private val boards = MovingTierRepository(unranked)
    private val vm = testPlayViewModel(FakeSavedGames(), boards).apply {
        clock = { 1_800_000_000_000L }
        seeds = { 7 }
        offer(PlayRequest.ownBoard(unranked))
    }

    private val picker get() = (vm.state.value.stage as PlayStage.Picking).picker

    @Test
    fun aTapMovesTheNearerEdge_andATapOnAnEdgeLeavesThatTierAlone() {
        val into = PlaceInto(destinationsOf(unranked))
        assertEquals(0..2, into.tapped(2, 0..3).range)
        assertEquals(1..3, into.tapped(1, 0..3).range)
        assertEquals(0..0, into.tapped(0, 0..3).range)
        assertEquals(3..3, into.tapped(3, 0..3).range)
        assertEquals(0..2, into.tapped(2, 0..0).range)
        assertEquals(1..3, into.tapped(1, 3..3).range)
    }

    @Test
    fun everyTierIsTheDefault_andTheGameKeepsNoChoice() {
        vm.open()
        assertTrue(picker.intoAll)
        assertFalse(picker.canLeaveRest)
        vm.picker.start()
        vm.duel.pick(first = true)
        val saved = runBlocking { boards.keptGame() }
        assertFalse("into" in saved)
        assertFalse("leaveRest" in saved)
    }

    @Test
    fun aShorterRun_leavesTheRestInThePool() = runBlocking {
        vm.open()
        vm.picker.choose(GameKind.Swiss)
        vm.picker.tapInto(0)
        vm.picker.tapInto(1)
        assertEquals(listOf(1L, 2L), picker.into.map { it.tierId })
        assertTrue(picker.leaveRest)
        vm.picker.start()
        vm.duel.pick(first = true)
        val saved = boards.keptGame()
        assertTrue(saved, """"into":[""" in saved && """"leaveRest":true""" in saved)
        vm.playToTheEnd()

        val board = (vm.events.firstWithin { it is PlayEvent.Arranged } as PlayEvent.Arranged).board
        val cards = board.tiers.associate { it.id to it.items.map { item -> item.id } }
        assertTrue(cards.getValue(1L).isNotEmpty())
        assertTrue(cards.getValue(POOL).isNotEmpty())
        assertTrue(cards.getValue(3L).isEmpty())
        assertTrue(cards.getValue(4L).isEmpty())
        assertEquals((1L..12L).toSet(), cards.values.flatten().toSet())
        val ready = (vm.state.firstWithin { it.stage is PlayStage.Ready }.stage as PlayStage.Ready).ready
        assertEquals(12 - cards.getValue(POOL).size, ready.cards)
        assertEquals(cards.getValue(POOL).size, ready.left)
    }

    /** QA 23.12: a game was saved in S–C, and the letters of a new one said S–D; the website shows the saved run. */
    @Test
    fun aNewGameOfTheSavedKind_opensWithItsLetters_untilTheCardsOrTheGameChange() = runBlocking {
        vm.open()
        vm.picker.choose(GameKind.Swiss)
        vm.picker.tapInto(2)
        vm.picker.leaveRest(false)
        vm.picker.start()
        vm.duel.pick(first = true)
        vm.duel.quit()

        vm.open()
        vm.state.firstWithin { (it.stage as? PlayStage.Picking)?.picker?.resume != null }
        vm.picker.choose(GameKind.Swiss)
        assertEquals(0..2, picker.intoRange)
        assertFalse(picker.leaveRest)
        vm.picker.choose(GameKind.Hill)
        assertTrue(picker.intoAll)
        vm.picker.choose(GameKind.Swiss)
        vm.picker.tapInto(1)
        assertEquals(0..1, picker.intoRange)
        assertTrue(picker.leaveRest)
    }

    /** "Paused" and the saved game count what the pool will hold: the cards that did not make the tiers, and those not played yet. */
    @Test
    fun stoppedPartWay_theCountIsWhatThePoolHoldsOnceItIsPutOnTheList() = runBlocking {
        vm.open()
        vm.picker.tapInto(2)
        assertTrue(picker.leaveRest)
        vm.picker.start()
        repeat(3) { vm.duel.pick(first = true) }
        vm.duel.stop()
        val paused = checkNotNull((vm.state.value.stage as PlayStage.Dueling).paused)
        vm.duel.putOnList()

        val board = (vm.events.firstWithin { it is PlayEvent.Arranged } as PlayEvent.Arranged).board
        val pool = board.tiers.first { it.isPool }.items.size
        assertEquals(pool, paused.left)
        assertEquals(12, paused.tiers.sumOf { it.cards.size } + paused.left)
        vm.offer(PlayRequest.ownBoard(board))
        vm.open()
        val offer = vm.state.firstWithin { (it.stage as? PlayStage.Picking)?.picker?.resume != null }.let { (it.stage as PlayStage.Picking).picker.resume!! }
        assertEquals(pool, offer.left)
    }

    /** The cards not chosen for the game stay there too. */
    @Test
    fun aGameOfSomeCards_countsTheOthersAtItsEnd() = runBlocking {
        vm.open()
        vm.selection.pickOnList()
        (1L..8L).forEach(vm.selection::toggleCard)
        vm.selection.usePicked()
        vm.picker.tapInto(2)
        assertTrue(picker.leaveRest)
        vm.picker.start()
        vm.playToTheEnd()

        val ready = (vm.state.firstWithin { it.stage is PlayStage.Ready }.stage as PlayStage.Ready).ready
        val pool = ready.board.tiers.first { it.isPool }.items.size
        // Four were not chosen, and some of the eight fell short.
        assertTrue("$pool in the pool", pool > 4)
        assertEquals(pool, ready.left)
    }

    @Test
    fun withTheRestNotLeft_everyCardGoesIntoTheRun() = runBlocking {
        vm.open()
        vm.picker.choose(GameKind.Swiss)
        vm.picker.tapInto(0)
        vm.picker.tapInto(1)
        vm.picker.leaveRest(false)
        vm.picker.start()
        vm.playToTheEnd()

        val board = (vm.events.firstWithin { it is PlayEvent.Arranged } as PlayEvent.Arranged).board
        assertTrue(board.tiers.first { it.isPool }.items.isEmpty())
        assertEquals(12, board.tiers.filter { it.id in setOf(1L, 2L) }.sumOf { it.items.size })
    }

    /** "Only S" takes the best cards, not all of them, until the person says so (design brief, 23.12). */
    @Test
    fun oneTier_leavesTheRest_untilToldNotTo() {
        vm.open()
        vm.picker.tapInto(0)
        assertEquals(1, picker.into.size)
        assertTrue(picker.leaveRest)
        assertFalse(picker.keepsTier)
        vm.picker.leaveRest(false)
        assertFalse(picker.leaveRest)
    }

    @Test
    fun aTierPlayedIntoItself_isOnlyOrdered_unlessTheRestIsLeft() {
        vm.offer(PlayRequest.ownBoard(board(1L to (1L..6L).toList(), 2L to listOf(7L), POOL to listOf(8L))))
        vm.open()
        listOf(2L, POOL).forEach(vm.picker::toggle)
        assertTrue(picker.canLeaveRest)
        assertFalse(picker.leaveRest)
        assertTrue(picker.keepsTier)
        vm.picker.leaveRest(true)
        assertTrue(picker.leaveRest)
        assertFalse(picker.keepsTier)
    }

    /** Every card in one tier and none waiting: the game spreads them over the board, unless that tier alone is chosen. */
    @Test
    fun aBoardWithAllItsCardsInOneTier_isSpread() {
        val heap = board(1L to (1L..6L).toList(), 2L to emptyList(), 3L to emptyList(), POOL to emptyList())
        vm.offer(PlayRequest.ownBoard(heap))
        vm.open()
        assertTrue(picker.intoAll)
        assertFalse(picker.keepsTier)
        vm.picker.tapInto(0)
        assertTrue(picker.keepsTier)
    }

    /** Playing one tier's cards still only orders that tier, until another is chosen. */
    @Test
    fun playingOneTier_goesBackIntoIt_andCanBeWidened() {
        val placed = board(1L to (1L..6L).toList(), 2L to emptyList(), 3L to emptyList(), POOL to listOf(7L))
        vm.offer(PlayRequest.ownBoard(placed))
        vm.open()
        vm.picker.toggle(POOL)
        assertEquals(listOf(1L), picker.into.map { it.tierId })
        assertTrue(picker.keepsTier)
        vm.picker.tapInto(2)
        assertTrue(picker.intoAll)
        assertFalse(picker.keepsTier)
        assertNull(picker.placeInto.leaves)
    }
}
