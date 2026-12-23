package com.artiuillab.tieryourlife.feature.play.presentation

import com.artiuillab.tieryourlife.feature.play.domain.GameKind
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmartTiersTest {

    private fun board(ranked: Int) = TierList(
        id = 1,
        title = "Films",
        tiers = List(ranked) { Tier(id = it + 1L, label = "T$it", colorLight = "#000000", colorDark = "#000000", items = emptyList()) } +
            Tier(id = 99, label = "Pool", colorLight = "#000000", colorDark = "#000000", items = emptyList(), isPool = true),
    )

    @Test
    fun aSmartGame_takesTheBoardsRankedTiers_notThePool() {
        assertEquals(5, smartTiers(GameKind.Smart, board(ranked = 5), GamePlan(), count = 12))
    }

    @Test
    fun oneTierBeingOrdered_givesEveryCardItsOwnPlace() {
        assertEquals(7, smartTiers(GameKind.Smart, board(ranked = 5), GamePlan(keepTier = true), count = 7))
    }

    @Test
    fun theTiersAreHeldBetweenOneAndTheCards() {
        assertEquals(3, smartTiers(GameKind.Smart, board(ranked = 6), GamePlan(), count = 3))
        assertEquals(1, smartTiers(GameKind.Smart, board(ranked = 0), GamePlan(), count = 4))
    }

    /** Place into (design brief of 22.12): as many as chosen, one more where the rest is left. */
    @Test
    fun chosenTiers_areTheCut_andTheRestOneMore() {
        val into = listOf(1L, 2L, 3L)
        assertEquals(3, smartTiers(GameKind.Smart, board(ranked = 5), GamePlan(into = into), count = 12))
        assertEquals(4, smartTiers(GameKind.Smart, board(ranked = 5), GamePlan(into = into, leaveRest = true), count = 12))
        assertEquals(3, smartTiers(GameKind.Smart, board(ranked = 5), GamePlan(into = into, leaveRest = true), count = 3))
    }

    @Test
    fun oneChosenTier_isPutInOrder_orCutFromTheRest() {
        assertEquals(12, smartTiers(GameKind.Smart, board(ranked = 5), GamePlan(into = listOf(1L)), count = 12))
        assertEquals(2, smartTiers(GameKind.Smart, board(ranked = 5), GamePlan(into = listOf(1L), leaveRest = true), count = 12))
    }

    @Test
    fun theOtherGames_needNone() {
        assertNull(smartTiers(GameKind.Swiss, board(ranked = 5), GamePlan(), count = 12))
    }
}
