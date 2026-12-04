package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import org.junit.Assert.assertEquals
import org.junit.Test

class TierScrollMapTest {
    // 90 px posters, 10 px between poster rows, 4 px vertical padding, 6 px between tiers.
    private val map = TierScrollMap(listOf(1, 3, 1), listOf(98, 298, 98), padding = 4, pitch = 100, gap = 6)

    @Test
    fun tierBoundariesIncludeTheGapButNoTrailingGap() {
        assertEquals(506, map.height)
        assertEquals(0, map.tierAt(103))
        assertEquals(1, map.tierAt(104))
        assertEquals(1, map.tierAt(407))
        assertEquals(2, map.tierAt(408))
        assertEquals(2, map.tierAt(505))
    }

    @Test
    fun offsetsRoundTripInsideTheTierAndCaptionUsesTheActualPosterRow() {
        for (offset in listOf(0, 3, 4, 103, 104, 203, 204, 297)) {
            val pixel = map.offset(1, offset)
            assertEquals(1, map.tierAt(pixel))
            assertEquals(offset, map.within(1, pixel))
        }
        assertEquals(1, map.lineAt(1, 207))
        assertEquals(2, map.lineAt(1, 208))
        assertEquals(3, map.lineAt(1, 308))
        assertEquals(3, map.lineAt(1, 407))
        assertEquals(3, map.linesIn(1))
    }
}
