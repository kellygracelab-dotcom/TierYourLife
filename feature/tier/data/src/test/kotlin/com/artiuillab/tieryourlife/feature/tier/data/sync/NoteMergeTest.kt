package com.artiuillab.tieryourlife.feature.tier.data.sync

import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierItemEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierListEntity
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The words on a card, changed on two devices (CONTRACT.md of 02.01.2027, 5): none are ever lost without a word. */
class NoteMergeTest {

    private val merge = ThreeWayMerge { null }
    private val board = TierListEntity(id = 7, title = "Films", uid = "board")
    private val tiers = listOf(TierEntity(id = 1, tierListId = 7, position = 0, label = "S", colorLight = "#111111", colorDark = "#EEEEEE", uid = "s"))

    private fun side(text: String?, at: Long? = null, title: String = "Alien", created: Long? = at) = BoardSide(
        board, tiers,
        listOf(TierItemEntity(tierId = 1, position = 0, title = title, imageUrl = null, uid = "alien", note = text, noteCreatedAt = created.takeIf { text != null }, noteChangedAt = at)),
    )

    private val agreed = merge.agreedOf("agreed", side("Good", at = 100))

    private fun MergedBoard?.card() = this!!.tiers.single().items.single()
    private fun merged(ours: BoardSide, theirs: BoardSide, base: LastAgreed = agreed) = merge.merge(base, ours, theirs).card()

    @Test
    fun changedOnOneSideAlone_isTaken() {
        assertEquals("Great", merged(side("Good", 100), side("Great", 200)).note)
        assertEquals("Great", merged(side("Great", 200), side("Good", 100)).note)
    }

    @Test
    fun takenAwayOnOneSideAlone_isGone() {
        assertNull(merged(side("Good", 100), side(null)).note)
        assertNull(merged(side(null, 200), side("Good", 100)).note)
    }

    @Test
    fun takenAwayOnOneSide_andChangedOnTheOther_stays() {
        assertEquals("Great", merged(side(null, 900), side("Great", 200)).note)
        assertEquals("Great", merged(side("Great", 200), side(null)).note)
    }

    @Test
    fun changedOnBothSides_bothStay_theNewerFirst_whicheverDeviceMerges() {
        val phone = side("On the phone", at = 300, created = 50)
        val site = side("On the site", at = 200, created = 100)

        val here = merged(phone, site)

        assertEquals("On the phone\n\nOn the site", here.note)
        assertEquals(50L, here.noteCreatedAt)
        assertEquals(300L, here.noteChangedAt)
        assertEquals(here.note, merged(site, phone).note)
    }

    @Test
    fun changedAtTheSameMoment_theAccountsGoesFirst() {
        assertEquals("Theirs\n\nOurs", merged(side("Ours", 300), side("Theirs", 300)).note)
    }

    @Test
    fun oneThatHoldsTheOther_isNotDoubled() {
        assertEquals("Good, and long", merged(side("Good, and long", 200), side("and long", 300)).note)
        assertEquals("Good, and long", merged(side("and long", 300), side("Good, and long", 200)).note)
    }

    @Test
    fun theSameWordsOnBothSides_keepTheEarliestAndTheLatestTime() {
        val card = merged(side("Same", at = 200, created = 150), side("Same", at = 300, created = 180))

        assertEquals("Same", card.note)
        assertEquals(150L, card.noteCreatedAt)
        assertEquals(300L, card.noteChangedAt)
    }

    @Test
    fun anAgreementFromBeforeThereWereWords_losesNone() {
        val old = agreed.copy(cards = agreed.cards.mapValues { (_, card) -> card.copy(fields = card.fields - "note") })

        assertEquals("Mine", merged(side("Mine", 300), side(null), old).note)
        assertEquals("Theirs", merged(side(null), side("Theirs", 300), old).note)
        assertEquals("Mine\n\nTheirs", merged(side("Mine", 300), side("Theirs", 200), old).note)
    }

    @Test
    fun withNoAgreement_boardsDifferingOnlyInWords_areOneBoardWithThemAll() {
        val one = merge.mergeWithoutBase(side("Mine", 300), side("Theirs", 200)).card()

        assertEquals("Mine\n\nTheirs", one.note)
        assertEquals("Mine", merge.mergeWithoutBase(side("Mine", 300), side(null)).card().note)
        assertNull("another title is another board", merge.mergeWithoutBase(side("Mine", 300), side("Theirs", 200, title = "Aliens")))
    }

    @Test
    fun moreThanTheAccountTakes_keepsBothBoards() {
        val half = CardNote.LONGEST_JOINED / 2

        assertNull(merge.merge(agreed, side("a".repeat(half), 300), side("b".repeat(half), 200)))
    }

    @Test
    fun wordsBesideAnotherChange_areBothTaken() {
        val card = merged(side("Great", 200), side("Good", 100, title = "Alien (1979)"))

        assertEquals("Great", card.note)
        assertEquals("Alien (1979)", card.title)
    }

    @Test
    fun aCardGoneThere_butWrittenAboutHere_keepsBothBoards() {
        assertNull(merge.merge(agreed, side("Great", 200), BoardSide(board, tiers, emptyList())))
    }
}
