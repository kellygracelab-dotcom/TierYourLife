package com.artiuillab.tieryourlife.feature.tier.board.components.sheets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedTierColorsTest {
    @Test
    fun factoryAndPalettePairsRecognizeTheSameSwatchAndKeepBothStoredColors() {
        val factory = listOf("B03A32" to "F1948C", "C06A25" to "E9A867", "B88A00" to "D8C05A", "3F7F55" to "7FC393", "3C6E99" to "86B8DE")
        val previous = listOf(2 to ("A98B1F" to "D8C05A"), 3 to ("3F7F55" to "8FD3A3"), 4 to ("3C6E99" to "8FC3E8"))
        for ((index, pair) in factory.mapIndexed { index, pair -> index to pair } + previous) {
            val selection = tierColorSelectionFor("#${pair.first}", "#${pair.second}") as TierColorSelection.Preset
            assertEquals(index, selection.index)
            assertEquals(pair, selection.colorLight to selection.colorDark)
        }
        assertTrue(tierColorSelectionFor("#3F7F55", "#86B8DE") is TierColorSelection.Custom)
        assertTrue(tierColorSelectionFor("#A98B1F", "#7FC393") is TierColorSelection.Custom)
    }
}
