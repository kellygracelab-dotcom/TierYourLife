package com.artiuillab.tieryourlife.feature.tier.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListComparisonTest {

    private var nextId = 1L
    private fun card(name: String, picture: String? = null) = TierItem(nextId++, name, picture)
    private fun tier(label: String, vararg cards: TierItem) = Tier(label.hashCode().toLong(), label, "#B03A32", "#F1948C", cards.toList())
    private fun pool(vararg cards: TierItem) = Tier(-1, "", "#DAD7E0", "#DAD7E0", cards.toList(), isPool = true)
    private fun list(vararg tiers: Tier, title: String = "Sci-fi films") = TierList(1, title, tiers.toList())
    private val byName = NameAndPicture()

    @Test
    fun theSameList_isTheSame() {
        val published = list(tier("S", card("Dune"), card("Arrival")), tier("A", card("Her")))
        val yours = list(tier("S", card("Dune"), card("Arrival")), tier("A", card("Her")))

        val compared = compareLists(published, yours, byName)

        assertTrue(compared.same)
        assertEquals(Triple(0, 0, 0), Triple(compared.added, compared.removed, compared.moved))
    }

    @Test
    fun addedRemovedAndMovedBetweenTiers_areCountedFromYours() {
        val published = list(tier("S", card("Dune"), card("Gravity")), tier("B", card("The Matrix"), card("Moon")))
        val yours = list(tier("S", card("Dune"), card("The Matrix"), card("Interstellar")), tier("B", card("Moon"), card("Solaris")))

        val compared = compareLists(published, yours, byName)

        assertEquals(2, compared.added)
        assertEquals(1, compared.removed)
        assertEquals(1, compared.moved)
        val s = compared.tiers[0]
        assertEquals(CardMark.Removed, s.published.first { it.item.title == "Gravity" }.mark)
        assertEquals(CardMark.MovedFrom("B"), s.yours.first { it.item.title == "The Matrix" }.mark)
        assertEquals(CardMark.MovedTo("S"), compared.tiers[1].published.first { it.item.title == "The Matrix" }.mark)
        assertFalse(compared.same)
    }

    // QA 14.12 (D-A2): cards not placed are published too, so they are compared, as the website does.
    @Test
    fun cardsNotPlaced_areComparedInARowOfTheirOwn_last() {
        val published = list(tier("S", card("Dune")), pool(card("Moon")))
        val yours = list(tier("S", card("Dune")), pool(card("Moon"), card("Solaris")))

        val compared = compareLists(published, yours, byName)

        assertEquals(1, compared.added)
        assertFalse(compared.same)
        val row = compared.tiers.last()
        assertTrue(row.isPool)
        assertEquals(CardMark.Added, row.yours.first { it.item.title == "Solaris" }.mark)
        assertEquals(2, compared.tiers.size)
    }

    @Test
    fun aCardPlacedFromTheCardsLeft_movesFromNoTier() {
        val published = list(tier("S", card("Dune")), tier("A"), pool(card("Moon")))
        val yours = list(tier("S", card("Dune")), tier("A", card("Moon")), pool())

        val compared = compareLists(published, yours, byName)

        assertEquals(Triple(0, 0, 1), Triple(compared.added, compared.removed, compared.moved))
        assertEquals(CardMark.MovedFrom(null), compared.tiers[1].yours.single().mark)
        assertEquals(CardMark.MovedTo("A"), compared.tiers.last().published.single().mark)
    }

    @Test
    fun noCardsLeftOnEitherSide_isNoRow() {
        val published = list(tier("S", card("Dune")), pool())
        val yours = list(tier("S", card("Dune")))

        val compared = compareLists(published, yours, byName)

        assertTrue(compared.same)
        assertEquals(1, compared.tiers.size)
    }

    // One card taken out high up shifts every place below it; those cards did not move.
    @Test
    fun aCardTakenOut_doesNotMakeTheRestMove() {
        val published = list(tier("S", card("A"), card("B"), card("C"), card("D")))
        val yours = list(tier("S", card("B"), card("C"), card("D")))

        val compared = compareLists(published, yours, byName)

        assertEquals(1, compared.removed)
        assertEquals(0, compared.moved)
    }

    @Test
    fun oneCardDraggedToTheTop_isTheOnlyOneMoved() {
        val published = list(tier("S", card("A"), card("B"), card("C"), card("D")))
        val yours = list(tier("S", card("D"), card("A"), card("B"), card("C")))

        val compared = compareLists(published, yours, byName)

        assertEquals(1, compared.moved)
        assertEquals(CardMark.Reordered, compared.tiers[0].yours.first().mark)
    }

    // A poster refresh changes the address, not the card.
    @Test
    fun aPictureAtANewAddress_isTheSameCard_whenItsIdentityIsTheSame() {
        val poster = "https://image.tmdb.org/t/p/w500/dune.jpg"
        val copy = "https://firebasestorage.googleapis.com/v0/b/x/o/published%2Fabc%2F${PictureIdentity.of(poster)}.jpg?alt=media"
        val published = list(tier("S", card("Dune", copy)))
        val yours = list(tier("S", card("Dune", poster)))

        assertTrue(compareLists(published, yours, byName).same)
    }

    @Test
    fun twoCardsWithOneName_pairInOrder() {
        val published = list(tier("S", card("Untitled")), tier("A", card("Untitled")))
        val yours = list(tier("S", card("Untitled")), tier("A", card("Untitled"), card("Untitled")))

        val compared = compareLists(published, yours, byName)

        assertEquals(1, compared.added)
        assertEquals(0, compared.moved)
    }

    @Test
    fun theTitleAndATierMore_areListedAsFields() {
        val published = list(tier("S", card("Dune")))
        val yours = list(tier("S", card("Dune")), tier("A"), title = "Sci-fi films I love")

        val compared = compareLists(published, yours, byName)

        assertEquals(setOf(ListField.Title, ListField.Tiers), compared.fields)
        assertFalse(compared.same)
    }

    // The board keeps its cards left first; the published list has them last. Either way they are one row.
    @Test
    fun aCardLeftOnlyHere_isAdded_whereverTheBoardKeepsItsPool() {
        val published = list(tier("S", card("Dune")))
        val yours = TierList(1, "Sci-fi films", listOf(pool(card("Waiting")), tier("S", card("Dune"))))

        val compared = compareLists(published, yours, byName)

        assertEquals(1, compared.added)
        assertEquals(listOf(false, true), compared.tiers.map { it.isPool })
    }

    @Test
    fun twoThousandCards_areComparedQuickly() {
        val names = (1..2000).map { "Card $it" }
        val published = list(*names.chunked(400).mapIndexed { i, chunk -> tier("T$i", *chunk.map { card(it) }.toTypedArray()) }.toTypedArray())
        val shuffled = names.reversed()
        val yours = list(*shuffled.chunked(400).mapIndexed { i, chunk -> tier("T$i", *chunk.map { card(it) }.toTypedArray()) }.toTypedArray())

        val started = System.nanoTime()
        val compared = compareLists(published, yours, byName)
        val millis = (System.nanoTime() - started) / 1_000_000

        assertEquals(0, compared.added)
        assertTrue("took $millis ms", millis < 500)
    }
}
