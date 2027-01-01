package com.artiuillab.tieryourlife.feature.tier.board

import com.artiuillab.tieryourlife.core.settings.ReviewMoments
import com.artiuillab.tieryourlife.core.usage.RecordingUsage
import com.artiuillab.tieryourlife.core.usage.UsageStep
import com.artiuillab.tieryourlife.feature.tier.domain.lists.withItemMoved
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Danylo, 01.01: no review card in the middle of a list being put together card by card. */
@OptIn(ExperimentalCoroutinesApi::class)
class ListFinishingTest {

    private class Recorded : ReviewMoments {
        val finished = mutableListOf<Int>()

        override fun listFinished(cards: Int) {
            finished += cards
        }

        override val asks: Flow<Unit> = emptyFlow()
    }

    /** A list on screen, changed the way the screens change it. */
    private inner class Visit(private val scope: TestScope, cards: Int = 0, pool: Int = 0) {
        val moments = Recorded()
        val usage = RecordingUsage()
        var counted = 0
        private var nextId = 0L
        private var list = TierList(
            id = 1,
            title = "Films",
            tiers = listOf(
                Tier(id = S, label = "S", colorLight = "#000000", colorDark = "#000000", items = List(cards) { card() }),
                Tier(id = POOL, label = "Pool", colorLight = "#000000", colorDark = "#000000", items = List(pool) { card() }, isPool = true),
            ),
        )
        val finishing = ListFinishing(moments, usage, scope, countList = { counted++ }, shown = { list })

        private fun card() = TierItem(id = nextId++, title = "Card", imageUrl = null)

        private fun show(now: TierList) {
            list = now
            finishing.seen(now)
        }

        private fun pool(change: (List<TierItem>) -> List<TierItem>) =
            show(list.copy(tiers = list.tiers.map { if (it.isPool) it.copy(items = change(it.items)) else it }))

        private fun move(id: Long, to: Long) {
            val moved = list.withItemMoved(id, to, 0)
            finishing.moved(id, list, moved)
            show(moved)
        }

        fun add(cards: Int = 1) = pool { it + List(cards) { card() } }

        fun deletePool() = pool { emptyList() }

        fun place(cards: Int = 1) = repeat(cards) { move(list.tiers.first { it.isPool }.items.first().id, S) }

        fun takeBack() = move(list.tiers.first { !it.isPool }.items.first().id, POOL)

        fun pause() = scope.advanceUntilIdle()
    }

    @Test
    fun fiveCardsPlacedTogether_finishTheList_aMomentLater_onlyOnce() = runTest {
        val visit = Visit(this, pool = 5)

        visit.place(5)
        advanceTimeBy(ReviewMoments.FINISHED_PAUSE_MS - 1)
        assertEquals("not before the pause", emptyList<Int>(), visit.moments.finished)
        visit.pause()

        assertEquals(listOf(5), visit.moments.finished)
        assertEquals(1, visit.counted)
        assertEquals(listOf(UsageStep.FullList), visit.usage.steps)
    }

    @Test
    fun cardByCard_nothingIsAskedOnTheList_andOnceOnTheWayOut() = runTest {
        val visit = Visit(this)

        repeat(8) {
            visit.add()
            visit.place()
            visit.pause()
        }
        assertEquals(emptyList<Int>(), visit.moments.finished)
        assertEquals(0, visit.counted)

        visit.finishing.leftByBack()
        assertEquals(listOf(8), visit.moments.finished)
        assertEquals(1, visit.counted)

        visit.finishing.leftByBack()
        assertEquals(listOf(8), visit.moments.finished)
        assertEquals(1, visit.counted)
    }

    @Test
    fun theAppClosedOverTheList_asksNothing_andCountsNothing() = runTest {
        val visit = Visit(this, cards = 5, pool = 1)

        visit.place()
        visit.pause()

        assertEquals(emptyList<Int>(), visit.moments.finished)
        assertEquals(0, visit.counted)
    }

    @Test
    fun fourCardsTogether_areFewerThanFive() = runTest {
        val visit = Visit(this, cards = 3, pool = 4)

        visit.place(4)
        visit.pause()
        assertEquals(emptyList<Int>(), visit.moments.finished)

        visit.finishing.leftByBack()
        assertEquals(listOf(7), visit.moments.finished)
    }

    @Test
    fun aListOfFourCards_isNotAskedAbout_onTheWayOutEither() = runTest {
        val visit = Visit(this, pool = 4)

        visit.place(4)
        visit.pause()
        visit.finishing.leftByBack()

        assertEquals(emptyList<Int>(), visit.moments.finished)
        assertEquals(0, visit.counted)
    }

    @Test
    fun oneCardTakenBackAndPlacedAgain_overAndOver_isStillOneCard() = runTest {
        val visit = Visit(this, cards = 5, pool = 2)

        repeat(5) {
            visit.place()
            visit.takeBack()
        }
        visit.place(2)
        visit.pause()

        assertEquals(emptyList<Int>(), visit.moments.finished)
    }

    @Test
    fun aCardLeftInThePool_onTheWayOut_isNotAFinishedList() = runTest {
        val visit = Visit(this, cards = 5, pool = 1)
        visit.place()
        visit.takeBack()
        visit.pause()

        visit.finishing.leftByBack()

        assertEquals(emptyList<Int>(), visit.moments.finished)
    }

    @Test
    fun aFinishedListOnlyLookedAt_isNotFinishedAgain() = runTest {
        val visit = Visit(this, cards = 9)

        visit.finishing.leftByBack()

        assertEquals(emptyList<Int>(), visit.moments.finished)
        assertEquals(0, visit.counted)
    }

    @Test
    fun twiceFinishedInOneVisit_isOneListForTheNotificationsCard() = runTest {
        val visit = Visit(this, pool = 5)
        visit.place(5)
        visit.pause()
        visit.add(5)
        visit.place(5)
        visit.pause()
        visit.finishing.leftByBack()

        assertEquals(1, visit.counted)
    }

    @Test
    fun thePoolEmptiedByDeletingItsLastCard_startsTheCountAgain() = runTest {
        val visit = Visit(this, pool = 4)
        visit.place(3)
        visit.deletePool()
        visit.add(2)
        visit.place(2)
        visit.pause()

        assertEquals(emptyList<Int>(), visit.moments.finished)
    }

    @Test
    fun deletedOrHidden_theWayOutAsksNothing() = runTest {
        val visit = Visit(this, cards = 5, pool = 1)
        visit.place()
        visit.finishing.forget()
        visit.pause()

        visit.finishing.leftByBack()

        assertEquals(emptyList<Int>(), visit.moments.finished)
    }

    private companion object {
        const val S = 10L
        const val POOL = 30L
    }
}
