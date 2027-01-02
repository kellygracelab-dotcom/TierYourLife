package com.artiuillab.tieryourlife.feature.tier.board.components.note

import com.artiuillab.tieryourlife.feature.community.domain.model.ListNotes
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The line under the words: who reads them, never more sure than the server was. */
class WhoReadsTest {

    private val card = TierItem(1, "Arrival", null, uid = "a")
    private val list = TierList(1, "Films", listOf(Tier(1, "S", "#000000", "#FFFFFF", listOf(card))), publishedId = "p-1")

    private fun line(text: String, notes: ListNotes?, change: CardChange? = null, on: TierList = list) =
        whoReads(on, card, text, Thoughts(ThoughtsState(notes = notes, card = change), NoCalls))

    private val shown = ListNotes(version = 1, show = true, out = mapOf("a" to "Words"))

    @Test
    fun aListNotOut_saysOnlyYou_withNothingToDo() {
        assertEquals(WhoReads(WhoReads.Mark.Lock, R.string.note_only_you), line("Words", null, on = list.copy(publishedId = null)))
    }

    @Test
    fun aListOut_whoseChoiceNobodyToldYet_claimsNothing() = assertNull(line("Words", null))

    @Test
    fun notShown_offersToShow_onlyWhereThereAreWords() {
        assertEquals(WhoReads.Press.ShowOthers, line("Words", ListNotes())?.press)
        assertNull(line("", ListNotes())?.press)
    }

    @Test
    fun aRankingOfAnothersList_offersNothing() {
        assertNull(line("Words", shown, on = list.copy(rankingOf = "theirs"))?.press)
    }

    @Test
    fun eachState_inItsOwnWords() {
        val waiting = ListNotes(version = 1, show = true, out = mapOf("a" to "Old"), waiting = mapOf("a" to "Words"))
        assertEquals(R.string.thoughts_everyone, line("Words", shown)?.words)
        assertEquals(R.string.thoughts_older, line("Other words", shown)?.words)
        assertEquals(R.string.thoughts_erased, line("", shown)?.words)
        assertEquals(R.string.thoughts_after_update, line("Words", shown.copy(out = emptyMap()))?.words)
        assertEquals(R.string.thoughts_after_check, line("Words", waiting.copy(out = emptyMap()))?.words)
        assertEquals(R.string.thoughts_older_check, line("Words", waiting)?.words)
        assertEquals(R.string.thoughts_hidden, line("Words", shown.copy(out = emptyMap(), hidden = setOf("a")))?.words)
    }

    @Test
    fun anEmptyCard_whileShownToAll_saysItWillBeRead_beforeTheFirstWord() {
        val who = line("", shown.copy(out = emptyMap()))
        assertEquals(R.string.thoughts_after_update, who?.words)
        assertNull(who?.press)
    }

    @Test
    fun whileHiding_theWordsStayAsTheyWere() {
        val who = line("Words", shown, CardChange("a", hiding = true))
        assertEquals(WhoReads(WhoReads.Mark.Busy, R.string.thoughts_everyone), who)
    }

    @Test
    fun hidingThatFailed_saysEveryoneStillReadsIt() {
        val who = line("Words", shown, CardChange("a", hiding = true, ThoughtsTrouble.NotSaved))
        assertEquals(WhoReads(WhoReads.Mark.Failed, R.string.thoughts_hide_failed, WhoReads.Press.HideAgain), who)
    }

    @Test
    fun aChangeThatFailedOtherwise_keepsTheLine_andSaysSoUnderIt() {
        val hidden = shown.copy(out = emptyMap(), hidden = setOf("a"))
        assertEquals(R.string.thoughts_not_saved, line("Words", hidden, CardChange("a", hiding = false, ThoughtsTrouble.NotSaved))?.trouble)
        assertEquals(R.string.thoughts_changed, line("Words", shown, CardChange("a", hiding = true, ThoughtsTrouble.ChangedElsewhere))?.trouble)
    }
}

internal object NoCalls : ThoughtsCalls {
    override fun turn(on: Boolean) = Unit
    override fun hide(card: TierItem) = Unit
    override fun showAgain(card: TierItem) = Unit
    override fun showOthers(card: TierItem) = Unit
    override fun answer(show: Boolean) = Unit
    override fun closeAsk() = Unit
}
