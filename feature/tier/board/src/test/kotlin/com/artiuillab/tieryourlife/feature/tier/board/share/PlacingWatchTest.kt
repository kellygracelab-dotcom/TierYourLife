package com.artiuillab.tieryourlife.feature.tier.board.share

import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlacingWatchTest {

    private fun board(vararg cards: TierItem) = TierList(1, "Pizza", listOf(Tier(1, "Love", "#111111", "#EEEEEE", cards.toList())))
    private val a = TierItem(1, "A", null, sourceIndex = 0)
    private val b = TierItem(2, "B", null, sourceIndex = 1)
    private val watch = PlacingWatch(board(a, b), 0)

    @Test
    fun whatArrivesByItself_isNotThePersonsChange() {
        assertFalse(watch.changedHere(board(b, a), 0))
        assertFalse("nor once they do something that leaves it so", watch.changedHere(board(b, a), 1))
    }

    @Test
    fun aMoveCountedBeforeTheBoardIsReadAgain_isStillTheirs() {
        assertFalse(watch.changedHere(board(a, b), 1))
        assertTrue(watch.changedHere(board(b, a), 1))
        assertFalse("told once", watch.changedHere(board(b, a), 1))
    }

    @Test
    fun aCardGivenItsLastingName_isToldOnce() {
        val mine = TierItem(3, "Mine", null)
        val named = mine.copy(uid = "kept")
        val watch = PlacingWatch(board(a, mine), 0)
        assertEquals(listOf(mine to named), watch.renamed(board(a, named)))
        assertTrue(watch.renamed(board(a, named)).isEmpty())
    }

    @Test
    fun aCardWhoseNameAnotherCopyHas_isToldUnderItsNewOne() {
        val mine = TierItem(3, "Mine", null, uid = "taken")
        val watch = PlacingWatch(board(a, mine), 0)
        val again = mine.copy(uid = "free")
        assertEquals(listOf(mine to again), watch.renamed(board(a, again)))
    }
}
