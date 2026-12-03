package com.artiuillab.tieryourlife.core.theme.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

/** Codex AD38: a number beside the words is in the same digits and grouping as they are. */
class NumbersTest {

    @Test fun theAppsLanguage_writesItsOwnDigits() {
        assertEquals("12", Locale.forLanguageTag("en").wholeNumber(12))
        assertEquals("١٢", Locale.forLanguageTag("ar-EG").wholeNumber(12))
    }

    @Test fun thousands_areGroupedAsTheLanguageGroupsThem() {
        assertEquals("2,000", Locale.forLanguageTag("en").wholeNumber(2000))
        assertEquals("2.000", Locale.forLanguageTag("de").wholeNumber(2000))
    }

    @Test fun counts_0_1_2_5_21_readTheSameInEnglish() {
        assertEquals(listOf("0", "1", "2", "5", "21"), listOf(0, 1, 2, 5, 21).map { Locale.forLanguageTag("en").wholeNumber(it) })
    }
}
