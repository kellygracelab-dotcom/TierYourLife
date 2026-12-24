package com.artiuillab.tieryourlife.core.theme.tips

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Test

class TipPlacementTest {

    private val rest = Rect(100f, 500f, 400f, 600f)
    private val beside = Rect(100f, 100f, 400f, 200f)
    private val ring = Rect(300f, 40f, 400f, 90f)

    private fun stands(vararg cards: Rect, lap: Float = 30f) = leastCovering(rest, lap, beside, ring, cards.toList(), top = 12f, breath = 4f)

    private fun card(top: Float, bottom: Float, right: Float = 150f) = Rect(90f, top, right, bottom)

    @Test
    fun clearOfTheCards_itStaysWhereItRests() {
        assertEquals(rest, stands())
        assertEquals(rest, stands(card(400f, 500f)))
        assertEquals("a card beside it is not under it", rest, stands(Rect(0f, 500f, 100f, 600f)))
    }

    @Test
    fun aCardItTouches_movesItJustClear_ratherThanAway() {
        assertEquals(rest.translate(0f, 11f), stands(card(400f, 507f), card(100f, 200f)))
        assertEquals("no room for the breath", rest.translate(0f, 30f), stands(card(400f, 528f), card(100f, 200f)))
    }

    @Test
    fun aCardInTheWay_sendsItBesideItsAnchor() {
        assertEquals(beside, stands(card(480f, 580f)))
    }

    @Test
    fun withCardsInBothPlaces_itFindsTheEmptyTierBetween() {
        assertEquals(rest.translate(0f, -124f), stands(card(480f, 580f), card(100f, 200f)))
    }

    @Test
    fun withCardsEverywhere_itCoversTheLeast() {
        val cards = arrayOf(card(100f, 200f, right = 300f), card(210f, 310f, right = 300f), card(320f, 420f, right = 300f), card(430f, 560f, right = 300f))

        assertEquals("thirty pixels of the lowest, not a whole row", rest.translate(0f, 30f), stands(*cards))
    }
}
