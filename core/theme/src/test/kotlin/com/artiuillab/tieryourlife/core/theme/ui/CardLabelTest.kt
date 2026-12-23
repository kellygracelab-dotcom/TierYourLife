package com.artiuillab.tieryourlife.core.theme.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class CardLabelTest {

    private fun cut(word: String, room: Int) = cutToFit(word) { it.length <= room }

    @Test
    fun aWordThatFits_isWhole_andALongerOneEndsInAnEllipsis() {
        assertEquals("Everything", cut("Everything", 10))
        assertEquals("Everythi…", cut("Everything", 9))
        assertEquals("E…", cut("Everything", 1))
    }
}
