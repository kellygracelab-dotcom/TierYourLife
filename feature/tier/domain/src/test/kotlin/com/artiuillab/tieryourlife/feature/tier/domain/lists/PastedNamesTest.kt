package com.artiuillab.tieryourlife.feature.tier.domain.lists

import org.junit.Assert.assertEquals
import org.junit.Test

/** The site's rules for a pasted list (its paste.ts), line by line. */
class PastedNamesTest {

    @Test
    fun oneCardToALine_withoutTheListsOwnMarks() {
        assertEquals(listOf("Tea", "Coffee", "Cocoa", "7 Up", "Milk"), names("1. Tea\r", "- Coffee", "", "   ", "* Cocoa", "7 Up", "3) Milk"))
    }

    @Test
    fun eachNameOnce_whateverItsCase() {
        assertEquals(listOf("Tea", "Coffee"), names("Tea", "coffee", " TEA ", "Coffee").map { it.replaceFirstChar(Char::uppercase) })
    }

    @Test
    fun aYearInBrackets_goesFromTheName_andTellsTwoApart() {
        assertEquals(listOf("Dune", "Dune", "Orange", "Alien (director's cut)"), names("Dune (1984)", "Dune (2021)", "Dune (2021)", "Orange (Q13191)", "Alien (director's cut)"))
    }

    @Test
    fun anAddressAfterTheName_isItsPicture_andASecondOneItsPage() {
        assertEquals(
            listOf(
                PastedName("Tea", "https://a.org/tea.jpg"),
                PastedName("Green tea", "https://a.org/green.jpg", "https://a.org/green"),
                PastedName("", "https://a.org/only.jpg"),
                PastedName("Oolong", "https://a.org/o.jpg"),
            ),
            pasted(
                "Tea https://a.org/tea.jpg",
                "Green tea https://a.org/green.jpg https://a.org/green",
                "https://a.org/only.jpg",
                "Oolong https://a.org/o.jpg http://a.org/o",
            ),
        )
    }

    private fun pasted(vararg lines: String) = pastedNames(lines.joinToString("\n"))

    private fun names(vararg lines: String) = pasted(*lines).map { it.title }
}
