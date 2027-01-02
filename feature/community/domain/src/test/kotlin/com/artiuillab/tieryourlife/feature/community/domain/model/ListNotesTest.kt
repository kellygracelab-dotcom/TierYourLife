package com.artiuillab.tieryourlife.feature.community.domain.model

import com.artiuillab.tieryourlife.feature.tier.domain.model.CardNote
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListNotesTest {

    private val shown = ListNotes(version = 3, show = true)

    @Test
    fun `off, or never chosen, nothing goes out and only the author reads`() {
        val list = board("a" to "Mine")
        for (notes in listOf(ListNotes(), ListNotes(version = 1, show = false))) {
            assertTrue(notes.toSend(list).isEmpty())
            assertFalse(notes.behind(list))
            assertEquals(NoteReaders.OnlyYou, notes.readersOf(list.card("a")))
        }
    }

    @Test
    fun `the first question is asked once, and only where there is something to show`() {
        assertTrue(ListNotes().askFirst(board("a" to "Mine")))
        assertFalse(ListNotes().askFirst(board("a" to "", "b" to "  \n")))
        assertFalse(ListNotes(version = 1, show = false).askFirst(board("a" to "Mine")))
        assertFalse(shown.askFirst(board("a" to "Mine")))
    }

    @Test
    fun `a ranking of somebody's list shows no words, a list out under its own id does`() {
        val list = board("a" to "Mine")
        for (ranking in listOf(list.copy(takenFrom = "x", publishedId = null), list.copy(rankingOf = "x"))) {
            assertTrue(shown.toSend(ranking).isEmpty())
            assertFalse(shown.behind(ranking))
            assertFalse(ListNotes().askFirst(ranking))
        }
        assertEquals(listOf("a"), shown.toSend(list.copy(takenFrom = "x")).map { it.uid })
    }

    @Test
    fun `new words are those nobody was sent, and not the hidden ones`() {
        val notes = shown.copy(hidden = setOf("c"), out = mapOf("a" to "Mine"))
        val list = board("a" to "Mine, changed", "b" to "New", "c" to "Secret", "d" to "")
        assertEquals(listOf("b"), notes.fresh(list).map { it.uid })
        assertEquals(listOf("a", "b"), notes.toSend(list).map { it.uid })
    }

    @Test
    fun `words waiting for a check were sent already`() {
        val notes = shown.copy(out = emptyMap(), waiting = mapOf("a" to "Mine"))
        assertTrue(notes.fresh(board("a" to "Mine")).isEmpty())
        assertFalse(notes.behind(board("a" to "Mine")))
    }

    @Test
    fun `new, changed and erased words make an Update, hidden ones do not`() {
        val notes = shown.copy(hidden = setOf("h"), out = mapOf("a" to "One", "b" to "Two"))
        assertFalse(notes.behind(board("a" to "One", "b" to "Two", "h" to "Secret")))
        assertTrue(notes.behind(board("a" to "One", "b" to "Two", "c" to "Three")))
        assertTrue(notes.behind(board("a" to "One!", "b" to "Two")))
        assertTrue(notes.behind(board("a" to "One", "b" to "")))
        assertTrue(notes.behind(board("a" to "One")))
    }

    @Test
    fun `the same words with other line breaks are the same`() {
        val notes = shown.copy(out = mapOf("a" to "One\r\nTwo "))
        assertFalse(notes.behind(board("a" to "One\nTwo")))
        assertEquals(NoteReaders.Everyone, notes.readersOf(board("a" to "One\nTwo").card("a")))
    }

    @Test
    fun `a card says who reads it`() {
        fun readers(words: String, out: String?, waiting: Map<String, String>? = null) =
            shown.copy(out = listOfNotNull(out?.let { "a" to it }).toMap(), waiting = waiting).readersOf(board("a" to words).card("a"))
        assertEquals(NoteReaders.AfterUpdate, readers("New", out = null))
        assertEquals(NoteReaders.AfterUpdate, readers("", out = null))
        assertEquals(NoteReaders.Everyone, readers("Out", out = "Out"))
        assertEquals(NoteReaders.Older, readers("Changed", out = "Out"))
        assertEquals(NoteReaders.Erased, readers("", out = "Out"))
        assertEquals(NoteReaders.AfterCheck, readers("New", out = null, waiting = mapOf("a" to "New")))
        assertEquals(NoteReaders.OlderUntilChecked, readers("Changed", out = "Out", waiting = mapOf("a" to "Changed")))
        assertEquals(NoteReaders.Older, readers("Changed again", out = "Out", waiting = mapOf("a" to "Changed")))
        assertEquals(NoteReaders.Hidden, shown.copy(hidden = setOf("a")).readersOf(board("a" to "Mine").card("a")))
    }

    @Test
    fun `the switch counts cards seen, going next, being checked and hidden`() {
        val notes = shown.copy(
            hidden = setOf("h"),
            out = mapOf("a" to "One", "b" to "Two"),
            waiting = mapOf("a" to "One", "b" to "Two!", "c" to "Three"),
        )
        val list = board("a" to "One", "b" to "Two!", "c" to "Three", "d" to "Four", "h" to "Secret", "e" to "")
        assertEquals(NoteCounts(written = 5, seen = 2, next = 1, checked = 2, hidden = 1), notes.counts(list))
    }

    @Test
    fun `words are never printed`() {
        val notes = shown.copy(hidden = setOf("h"), out = mapOf("a" to "Secret"), waiting = mapOf("a" to "Secret"))
        assertFalse("Secret" in notes.toString())
    }

    private fun board(vararg cards: Pair<String, String>) = TierList(
        id = 1,
        title = "Films",
        publishedId = "p",
        tiers = listOf(
            Tier(
                id = 1,
                label = "S",
                colorLight = "#FFFFFF",
                colorDark = "#000000",
                items = cards.mapIndexed { index, (uid, words) ->
                    TierItem(id = index + 1L, title = uid, imageUrl = null, uid = uid, note = words.takeIf { it.isNotEmpty() }?.let { CardNote(it, 0, 0) })
                },
            ),
        ),
    )

    private fun TierList.card(uid: String) = tiers.flatMap { it.items }.first { it.uid == uid }
}
