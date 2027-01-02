package com.artiuillab.tieryourlife.feature.tier.board.components.note

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardNote
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What is typed is kept, whatever comes from the database meanwhile. */
class NoteFieldTest {

    private val sent = mutableListOf<Pair<String, String>>()
    private var answer: suspend (String) -> String? = { it }

    private fun field(kept: String = "") = NoteField(kept, CoroutineScope(Dispatchers.Unconfined)) { text, seen ->
        sent += text to seen
        answer(text)
    }

    private fun NoteField.type(text: String) = typed(TextFieldValue(text, TextRange(text.length)))

    @Test
    fun everyLetterIsKeptAtOnce_andSaysSo() {
        val field = field()
        field.type("G")
        field.type("Go")
        assertEquals(listOf("G" to "", "Go" to "G"), sent)
        assertTrue(field.saved)
    }

    @Test
    fun movingTheCursor_keepsNothing() {
        val field = field("Good")
        field.cursorAt(2)
        field.typed(field.value.copy(selection = TextRange(1)))
        assertEquals(emptyList<Any>(), sent)
        assertFalse(field.saved)
    }

    @Test
    fun whatIsTypedWhileTheLastLettersAreKept_goesAfterThem() {
        val disk = CompletableDeferred<Unit>()
        answer = { text -> text.also { disk.await() } }
        val field = field()
        field.type("G")
        field.type("Go")
        field.type("Good")
        disk.complete(Unit)
        assertEquals(listOf("G" to "", "Good" to "G"), sent)
    }

    @Test
    fun theOtherDevicesWords_joinedOnSaving_standInTheField() {
        answer = { "$it\n\nFrom the tablet" }
        val field = field()
        field.type("Mine")
        assertEquals("Mine\n\nFrom the tablet", field.value.text)
        assertEquals(1, sent.size)
    }

    @Test
    fun theOtherDevicesWords_joinAlsoWhatWasTypedMeanwhile() {
        val disk = CompletableDeferred<Unit>()
        answer = { text -> if (sent.size == 1) "$text\n\nFrom the tablet".also { disk.await() } else text }
        val field = field()
        field.type("Min")
        field.type("Mine")
        disk.complete(Unit)
        val both = "Mine\n\nFrom the tablet"
        assertEquals(both, field.value.text)
        assertEquals(both to both.replace("Mine", "Min"), sent.last())
    }

    @Test
    fun aFailure_isCounted_andTheWordsGoWithTheNextLetter() {
        answer = { null }
        val field = field()
        field.type("G")
        assertEquals(1, field.failures)
        assertFalse(field.saved)
        assertEquals("G", field.value.text)

        answer = { it }
        field.type("Go")
        assertEquals("Go" to "", sent.last())
    }

    @Test
    fun afterAFailure_openingThePageAgainKeepsTheWords() {
        answer = { null }
        val field = field()
        field.type("G")
        answer = { it }
        field.opened()
        assertEquals("G" to "", sent.last())
    }

    @Test
    fun aFreshRead_isShown_butNotOverWordsNotKeptYet() {
        val field = field("Old")
        field.read("From the tablet")
        assertEquals("From the tablet", field.value.text)

        answer = { null }
        field.type("Mine")
        field.read("Older still")
        assertEquals("Mine", field.value.text)
    }

    @Test
    fun blank_isNoWordsAtAll() {
        val field = field("Good")
        field.type("  \n ")
        assertEquals("", sent.last().first)
        assertEquals("  \n ", field.value.text)
    }

    @Test
    fun spacesAroundTheWords_stayWhereTheyAreTyped_andAreNotKept() {
        val field = field()
        field.type("Good ")
        field.type("Good  ")
        assertEquals(listOf("Good" to ""), sent)
        assertEquals("Good  ", field.value.text)
    }

    @Test
    fun theAccountsWords_withSpacesAround_areNotKeptAgainForOpeningThem() {
        field(" Good\n").opened()
        assertEquals(emptyList<Any>(), sent)
    }

    @Test
    fun pastedBreaksOfOtherSystems_becomeOneKind() {
        val field = field()
        field.type("a\r\nb\rc")
        assertEquals("a\nb\nc", field.value.text)
        assertEquals(TextRange(5), field.value.selection)
    }

    @Test
    fun aLongPaste_isTakenAsFarAsItFits_whereTheCursorWas() {
        val before = TextFieldValue("ab", TextRange(1))
        val pasted = TextFieldValue("a12345b", TextRange(6)).within(before, most = 5)
        assertEquals("a123b", pasted.text)
        assertEquals(TextRange(4), pasted.selection)
    }

    @Test
    fun aPairOfSurrogates_isNotCutInTwo() {
        val smile = "\uD83D\uDE00"
        assertEquals("ab", TextFieldValue("ab$smile").within(TextFieldValue("ab"), most = 3).text)
        assertEquals("ab$smile", TextFieldValue("ab$smile").within(TextFieldValue("ab"), most = 4).text)
    }

    @Test
    fun wordsLongerThanTheLimit_onlyGetShorter() {
        val long = "x".repeat(CardNote.LONGEST + 50)
        val field = field(long)
        field.type(long + "y")
        assertEquals(long, field.value.text)
        field.type(long.dropLast(1))
        assertEquals(CardNote.LONGEST + 49, field.value.text.length)
    }

    @Test
    fun itsName_doesNotTellTheWords() {
        assertEquals("NoteField", field("Secret").toString())
    }

    @Test
    fun passages_standApartWhereALineIsEmpty_andKnowWhereTheyBegin() {
        val text = listOf("", " First", "same ", " ", "", "Second", "").joinToString("\n")
        val found = text.passages()
        assertEquals(listOf("First\nsame ", "Second"), found.map { it.text })
        found.forEach { assertTrue(text.startsWith(it.text, it.start)) }
        assertEquals(emptyList<Passage>(), " \n ".passages())
    }

    @Test
    fun theLook_goesByLengthAndLines() {
        assertEquals(NoteLook.Empty, NoteLook.of(" \n"))
        assertEquals(NoteLook.Short, NoteLook.of("x".repeat(100) + "\n\n"))
        assertEquals(NoteLook.Long, NoteLook.of("x".repeat(101)))
        assertEquals(NoteLook.Long, NoteLook.of("a\nb"))
    }

    @Test
    fun aPicturesColour_isTheMeanOfWhatHasOne() {
        val red = 0xFFC00000.toInt()
        val grey = 0xFF808080.toInt()
        assertEquals(Color(red), meanColour(intArrayOf(red, grey, 0xFF000000.toInt(), 0xFFFFFFFF.toInt())))
        assertNull(meanColour(IntArray(100) { if (it == 0) red else grey }))
        assertNull(meanColour(intArrayOf()))
    }
}
