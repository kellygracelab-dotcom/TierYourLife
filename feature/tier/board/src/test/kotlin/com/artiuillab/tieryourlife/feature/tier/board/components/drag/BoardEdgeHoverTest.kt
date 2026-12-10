package com.artiuillab.tieryourlife.feature.tier.board.components.drag

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * CT-006: a board from 100 to 1000 px with a 48 px scrolling band at each edge. S is the first row and
 * A the last; at the board's start and end the margin over S and under A is empty.
 */
class BoardEdgeHoverTest {

    private val s = 1L
    private val a = 2L

    private fun controller(sRow: Rect, aRow: Rect) = TierDragController().apply {
        setValidTargets(listOf(s, a), listOf(10L, 20L))
        registerBoardViewport(Rect(0f, 100f, 400f, 1000f), rowGap = 10f, pool = null, autoscrollEdge = 48f)
        registerRowBounds(s, sRow)
        registerRowBounds(a, aRow)
    }

    private fun payload() = DragPayload(10L, "Gattaca", null, s, 100.dp, 100.dp)

    @Test
    fun overTheFirstRow_inTheTopScrollingBand_isTheFirstTier() {
        val board = controller(sRow = Rect(0f, 120f, 400f, 500f), aRow = Rect(0f, 510f, 400f, 900f))

        board.beginDrag(payload(), Offset(50f, 104f))

        assertEquals(s, board.hoveredTierId)
    }

    @Test
    fun underTheLastRow_inTheBottomScrollingBand_isTheLastTier() {
        val board = controller(sRow = Rect(0f, 120f, 400f, 500f), aRow = Rect(0f, 510f, 400f, 940f))

        board.beginDrag(payload(), Offset(50f, 996f))

        assertEquals(a, board.hoveredTierId)
    }

    @Test
    fun theEmptyBoardUnderAShortLastRow_outsideTheBand_isNoTier() {
        val board = controller(sRow = Rect(0f, 120f, 400f, 300f), aRow = Rect(0f, 310f, 400f, 500f))

        board.beginDrag(payload(), Offset(50f, 800f))

        assertNull(board.hoveredTierId)
    }

    @Test
    fun outsideTheBoard_isNoTier() {
        val board = controller(sRow = Rect(0f, 120f, 400f, 500f), aRow = Rect(0f, 510f, 400f, 940f))

        board.beginDrag(payload(), Offset(50f, 1010f))

        assertNull(board.hoveredTierId)
    }
}
