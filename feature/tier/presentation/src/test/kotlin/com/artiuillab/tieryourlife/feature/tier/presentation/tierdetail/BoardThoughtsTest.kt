package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import com.artiuillab.tieryourlife.feature.community.domain.FakePublishedNotes
import com.artiuillab.tieryourlife.feature.community.domain.model.ListNotes
import com.artiuillab.tieryourlife.feature.community.domain.model.NotesSent
import com.artiuillab.tieryourlife.feature.community.domain.repository.NotesChange
import com.artiuillab.tieryourlife.feature.community.domain.repository.NotesChangedElsewhere
import com.artiuillab.tieryourlife.feature.tier.board.components.note.CardChange
import com.artiuillab.tieryourlife.feature.tier.board.components.note.ThoughtsAsk
import com.artiuillab.tieryourlife.feature.tier.board.components.note.ThoughtsTrouble
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardNote
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components.BoardThoughts
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** Nothing becomes public by accident: what is asked before an Update, and what then goes with it. */
@OptIn(ExperimentalCoroutinesApi::class)
class BoardThoughtsTest {

    private val scope = TestScope(UnconfinedTestDispatcher())
    private var board = list("a" to "First", "b" to "Second", "c" to "")
    private var account: String? = "me"
    private var updates = 0
    private var saidElsewhere = 0

    private fun thoughts(notes: FakePublishedNotes): BoardThoughts {
        lateinit var made: BoardThoughts
        made = BoardThoughts(notes, scope, board = { board }, owner = { account }, update = { made.gate { updates++ } }, onChosenElsewhere = { saidElsewhere++ })
        made.seen()
        return made
    }

    private fun BoardThoughts.tapUpdate() = gate { updates++ }

    private fun BoardThoughts.going() = toSend(board, first = null)

    private val BoardThoughts.asked get() = state.value.ask?.let { ask -> ask.kind to ask.cards.map { it.uid } }

    @Test
    fun theFirstUpdate_asks_andSendsNothingUntilAnswered() {
        val notes = FakePublishedNotes()
        val thoughts = thoughts(notes)

        thoughts.tapUpdate()

        assertEquals(ThoughtsAsk.Kind.First to listOf("a", "b"), thoughts.asked)
        assertEquals(0, updates)
        assertNull(thoughts.going())

        thoughts.closeAsk()
        assertEquals(0, updates)
        assertTrue(notes.changes.isEmpty())
        thoughts.tapUpdate()
        assertEquals(ThoughtsAsk.Kind.First, thoughts.asked?.first)
    }

    @Test
    fun shown_theWordsGoWithTheUpdate() {
        val notes = FakePublishedNotes()
        val thoughts = thoughts(notes)
        thoughts.tapUpdate()

        thoughts.answer(show = true)

        assertEquals(listOf<NotesChange>(NotesChange.Show(null)), notes.changes)
        assertEquals(1, updates)
        assertEquals(mapOf("a" to "First", "b" to "Second"), thoughts.going()?.cards)
        assertNull(thoughts.asked)
    }

    @Test
    fun keptToOneself_theListGoesWithoutThem_andIsNotAskedAboutAgain() {
        val notes = FakePublishedNotes()
        val thoughts = thoughts(notes)
        thoughts.tapUpdate()

        thoughts.answer(show = false)
        thoughts.answeredFor()
        thoughts.tapUpdate()

        assertEquals(listOf<NotesChange>(NotesChange.Stop), notes.changes)
        assertEquals(2, updates)
        assertNull(thoughts.going())
    }

    @Test
    fun theAnswerNotSaved_nothingGoes_andTheWindowSaysSo() {
        val notes = FakePublishedNotes()
        val thoughts = thoughts(notes)
        thoughts.tapUpdate()
        notes.failure = IOException("offline")

        thoughts.answer(show = true)

        assertEquals(0, updates)
        assertEquals(true, thoughts.state.value.ask?.failed)
        assertNull(thoughts.going())
    }

    @Test
    fun anotherDeviceChose_theWindowCloses_sayingSo_andNothingGoes() {
        val notes = FakePublishedNotes()
        val thoughts = thoughts(notes)
        thoughts.tapUpdate()
        notes.failure = NotesChangedElsewhere()

        thoughts.answer(show = true)

        assertEquals(0, updates)
        assertNull(thoughts.asked)
        assertEquals(1, saidElsewhere)
        assertNull(thoughts.state.value.card)
    }

    @Test
    fun anotherDeviceChose_askedFromACard_itIsSaidOnThatCard() {
        val notes = FakePublishedNotes(ListNotes(version = 3, show = false, hidden = setOf("a")))
        val thoughts = thoughts(notes)
        val card = board.tiers.single().items.first()
        thoughts.showOthers(card)
        notes.failure = NotesChangedElsewhere()

        thoughts.answer(show = true)

        assertNull(thoughts.asked)
        assertEquals(CardChange("a", hiding = false, ThoughtsTrouble.ChangedElsewhere), thoughts.state.value.card)
        assertEquals(0, saidElsewhere)
        assertEquals(0, updates)

        // The next try starts clean.
        thoughts.showOthers(card)
        assertNull(thoughts.state.value.card)
    }

    @Test
    fun newThoughts_areAskedAbout_andTheOthersAreNot() {
        val thoughts = thoughts(shown("a" to "First"))
        assertTrue(thoughts.state.value.behind)

        thoughts.tapUpdate()
        assertEquals(ThoughtsAsk.Kind.New to listOf("b"), thoughts.asked)
        // Not asked about yet, the new one does not go even if something sends the list now.
        assertEquals(mapOf("a" to "First"), thoughts.going()?.cards)

        thoughts.answer(show = true)
        assertEquals(1, updates)
        assertEquals(mapOf("a" to "First", "b" to "Second"), thoughts.going()?.cards)
    }

    @Test
    fun newThoughtsKept_areHiddenWithTheUpdate() {
        val notes = shown("a" to "First")
        val thoughts = thoughts(notes)
        thoughts.tapUpdate()

        thoughts.answer(show = false)

        assertEquals(1, updates)
        assertEquals(mapOf("a" to "First"), thoughts.going()?.cards)
        assertEquals(setOf("b"), thoughts.going()?.hide)
        // The choice goes with the Update, not before it.
        assertTrue(notes.changes.isEmpty())
    }

    @Test
    fun aThoughtWrittenAfterTheAnswer_staysHomeUntilItIsAskedAbout() {
        val thoughts = thoughts(shown("a" to "First"))
        thoughts.tapUpdate()
        thoughts.answer(show = true)

        board = list("a" to "First", "b" to "Second", "c" to "Just now")

        assertEquals(setOf("a", "b"), thoughts.going()?.cards?.keys)
        thoughts.tapUpdate()
        assertEquals(ThoughtsAsk.Kind.New to listOf("c"), thoughts.asked)
    }

    @Test
    fun anUpdateThatFailed_triedAgain_doesNotAskAgain_andTheNextOneDoes() {
        val thoughts = thoughts(shown("a" to "First"))
        thoughts.tapUpdate()
        thoughts.answer(show = true)
        thoughts.tapUpdate()
        assertEquals(2, updates)

        thoughts.answeredFor()
        thoughts.tapUpdate()
        assertEquals(2, updates)
        assertEquals(listOf("b"), thoughts.asked?.second)
    }

    @Test
    fun aChangedText_goesWithoutAQuestion() {
        board = list("a" to "First, rewritten")
        val thoughts = thoughts(shown("a" to "First"))

        thoughts.tapUpdate()

        assertEquals(1, updates)
        assertEquals(mapOf("a" to "First, rewritten"), thoughts.going()?.cards)
    }

    @Test
    fun theServerNotHeard_theUpdateGoes_withoutAWord() {
        val notes = FakePublishedNotes().apply { failure = IOException("offline") }
        val thoughts = thoughts(notes)

        thoughts.tapUpdate()

        assertEquals(1, updates)
        assertNull(thoughts.going())
    }

    @Test
    fun aRankingOfSomebodysList_carriesNoWords_andAsksNothing() {
        board = board.copy(rankingOf = "theirs", publishedId = null)
        val thoughts = thoughts(shown("a" to "First"))

        thoughts.tapUpdate()

        assertEquals(1, updates)
        assertNull(thoughts.toSend(board, first = true))
    }

    @Test
    fun aFirstPublish_carriesTheSwitch_offToo() {
        board = board.copy(publishedId = null)
        val thoughts = thoughts(FakePublishedNotes())

        assertEquals(emptyMap<String, String>(), thoughts.toSend(board, first = false)?.cards)
        assertEquals(false, thoughts.toSend(board, first = false)?.show)
        assertEquals(setOf("a", "b"), thoughts.toSend(board, first = true)?.cards?.keys)
        // No switch stood in the window: nobody was told.
        assertNull(thoughts.toSend(board, first = null))
    }

    @Test
    fun theSwitch_sendsNothingByItself_andSaysWhenItCouldNotTurnOff() {
        val notes = shown("a" to "First")
        val thoughts = thoughts(notes)
        notes.failure = IOException("offline")

        thoughts.turn(on = false)
        assertEquals(ThoughtsTrouble.StillShown, thoughts.state.value.trouble)
        assertEquals(true, thoughts.state.value.notes?.show)

        notes.failure = null
        thoughts.turn(on = false)
        assertNull(thoughts.state.value.trouble)
        assertEquals(false, thoughts.state.value.notes?.show)
        assertFalse(thoughts.state.value.behind)

        notes.failure = IOException("offline")
        thoughts.turn(on = true)
        assertEquals(ThoughtsTrouble.NotSaved, thoughts.state.value.trouble)
        assertEquals(0, updates)
    }

    @Test
    fun hidingACard_takesItAwayAtOnce_orSaysItIsStillRead() {
        val notes = shown("a" to "First", "b" to "Second")
        val thoughts = thoughts(notes)
        val card = board.tiers.single().items.first()
        notes.failure = IOException("offline")

        thoughts.hide(card)
        assertEquals(ThoughtsTrouble.NotSaved, thoughts.state.value.card?.trouble)
        assertTrue("a" in thoughts.state.value.notes!!.out)

        notes.failure = null
        thoughts.hide(card)
        assertNull(thoughts.state.value.card)
        assertFalse("a" in thoughts.state.value.notes!!.out)
        assertEquals(setOf("b"), thoughts.going()?.cards?.keys)
        assertEquals(0, updates)
    }

    @Test
    fun shownAgain_aCardIsAskedAboutAsANewOne() {
        val notes = shown("b" to "Second").apply { server = server.copy(hidden = setOf("a")) }
        val thoughts = thoughts(notes)
        thoughts.tapUpdate()
        assertEquals(1, updates)

        thoughts.showAgain(board.tiers.single().items.first())
        thoughts.tapUpdate()

        assertEquals(1, updates)
        assertEquals(ThoughtsAsk.Kind.New to listOf("a"), thoughts.asked)
    }

    @Test
    fun showToOthers_fromACard_asksForTheWholeList_andCancelChangesNothing() {
        val notes = FakePublishedNotes(ListNotes(version = 3, show = false, hidden = setOf("a")))
        val thoughts = thoughts(notes)
        val card = board.tiers.single().items.first()

        thoughts.showOthers(card)
        assertEquals(ThoughtsAsk.Kind.FromCard to listOf("a", "b"), thoughts.asked)
        thoughts.answer(show = false)
        assertTrue(notes.changes.isEmpty())
        assertEquals(0, updates)

        thoughts.showOthers(card)
        thoughts.answer(show = true)
        assertEquals(listOf<NotesChange>(NotesChange.Show(unhide = "a")), notes.changes)
        assertEquals(1, updates)
        assertEquals(setOf("a", "b"), thoughts.going()?.cards?.keys)
    }

    @Test
    fun anotherAccount_isToldNothingOfTheFirst() {
        val thoughts = thoughts(shown("a" to "First"))
        account = null
        thoughts.seen()

        assertNull(thoughts.state.value.notes)
        assertFalse(thoughts.state.value.behind)
        assertNull(thoughts.going())
    }

    @Test
    fun onceOut_theWordsAreNoLongerBehind() = runBlocking<Unit> {
        val notes = shown("a" to "First")
        val thoughts = thoughts(notes)

        notes.sent("p-1", NotesSent(8, true, emptySet(), mapOf("a" to "First", "b" to "Second"), underReview = false))

        assertFalse(thoughts.state.value.behind)
    }

    private fun shown(vararg out: Pair<String, String>) = FakePublishedNotes(ListNotes(version = 7, show = true, out = out.toMap()))

    private fun list(vararg cards: Pair<String, String>) = TierList(
        id = 1,
        title = "Films",
        publishedId = "p-1",
        tiers = listOf(
            Tier(
                1, "S", "#000000", "#FFFFFF",
                cards.mapIndexed { at, (uid, words) ->
                    TierItem(id = at.toLong(), title = uid, imageUrl = null, uid = uid, note = words.takeIf { it.isNotEmpty() }?.let { CardNote(it, 1, 1) })
                },
            ),
        ),
    )
}
