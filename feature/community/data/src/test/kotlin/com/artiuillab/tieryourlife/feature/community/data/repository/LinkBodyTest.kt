package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedItemDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedListDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedTierDto
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** One's own placing as the site's link takes it (CONTRACT.md, the ranking's link, part 2). */
class LinkBodyTest {

    private val source = PublishedListDto(
        id = "list", title = "Pizza", authorName = "Ann", updatedAt = 7,
        tiers = listOf(PublishedTierDto("Love", null, "#AA0000", "#FFAAAA"), PublishedTierDto("Meh", "fine", "#00AA00", "#AAFFAA")),
        items = (0..3).map { PublishedItemDto("Card $it") },
    )

    private fun card(id: Long, at: Int?, uid: String = "") = TierItem(id, "Card $id", null, uid = uid, sourceIndex = at)

    private fun board(love: List<TierItem>, meh: List<TierItem>, pool: List<TierItem>) = TierList(
        1, "Pizza",
        listOf(
            Tier(1, "Love", "#aa0000", "#ffaaaa", love),
            Tier(2, "Meh", "#00AA00", "#AAFFAA", meh, caption = "fine"),
            Tier(3, "Pool", "#111111", "#EEEEEE", pool, isPool = true),
        ),
    )

    @Test
    fun theListsOwnCards_travelByTheirPlaceInIt() {
        val linked = board(listOf(card(12, 2), card(10, 0)), listOf(card(13, 3)), listOf(card(11, 1))).linkedTo(source)

        assertEquals(listOf(listOf(2, 0), listOf(3)), linked.body.rows)
        assertEquals(listOf(1), linked.body.poolOrder)
        assertEquals(7L, linked.body.version)
        assertTrue(linked.ownCards.isEmpty())
        with(linked.body) { listOf(removed, tierLabels, tiers).forEach(::assertNull) }
    }

    @Test
    fun whatWasTakenOff_isSaid_andOnesOwnCardsFollowAtNPlusK() {
        val linked = board(listOf(card(20, null, "own-a"), card(10, 0)), listOf(card(13, 3)), listOf(card(21, null))).linkedTo(source)

        assertEquals(listOf(listOf(4, 0), listOf(3)), linked.body.rows)
        assertEquals(listOf(5), linked.body.poolOrder)
        assertEquals(listOf(1, 2), linked.body.removed)
        assertEquals(listOf("own-a", "card21"), linked.ownCards.keys.toList())
        assertEquals(listOf(20L, 21L), linked.ownCards.values.map { it.id })
    }

    @Test
    fun aCardFoundBySearch_isCalledAsTheWebsiteCallsIt() {
        fun keyOf(uid: String) = card(17, null, uid).linkKey
        listOf("wikidata:Q123", "tmdb:603", "a card", "\uD83C\uDF55", "x".repeat(100)).forEach { assertEquals(it, keyOf(it)) }
        listOf("", " tmdb:603", "tmdb:603 ", "a\tb", "a\u2028b", "a\uD83C", "x".repeat(101)).forEach { assertEquals("card17", keyOf(it)) }
    }

    @Test
    fun oneCardTwice_isTheListsOnce() {
        val linked = board(listOf(card(10, 0), card(30, 0)), emptyList(), listOf(card(11, 1), card(12, 2), card(13, 3))).linkedTo(source)
        assertEquals(listOf(listOf(0, 4), emptyList()), linked.body.rows)
    }

    @Test
    fun aCopyFromBeforePlacesWereKept_findsTheListsCardsByName() {
        val old = board(listOf(card(2, null), card(99, null)), emptyList(), listOf(card(0, null), card(1, null), card(3, null))).linkedTo(source)
        assertEquals(listOf(listOf(2, 4), emptyList()), old.body.rows)
        assertEquals(listOf(0, 1, 3), old.body.poolOrder)
        assertEquals(listOf(99L), old.ownCards.values.map { it.id })
    }

    @Test
    fun onlyNewWords_goAsWords_cutWhereTheSiteCutsThem() {
        val board = board(listOf(card(10, 0)), emptyList(), emptyList())
        fun named(label: String) = board.copy(tiers = board.tiers.map { if (it.id == 1L) it.copy(label = label) else it }).linkedTo(source).body

        assertEquals(listOf("Adore", null), named(" Adore ").tierLabels)
        assertNull(named("Adore").tiers)
        assertEquals("a".repeat(79), named("a".repeat(79) + "😀").tierLabels!!.first())
    }

    @Test
    fun aHouseListReadInAnotherLanguage_hasNoWordsOfItsOwn() {
        val house = source.copy(translations = mapOf("uk" to mapOf("Love" to "Обожнюю", "fine" to "нормально")))
        val board = board(listOf(card(10, 0)), emptyList(), emptyList())
        val ukrainian = board.copy(
            tiers = board.tiers.map { tier -> if (tier.id == 1L) tier.copy(label = "Обожнюю") else tier.copy(caption = tier.caption?.let { "нормально" }) },
        )

        with(ukrainian.linkedTo(house).body) {
            assertNull(tierLabels)
            assertNull(tiers)
        }
    }

    @Test
    fun tiersOfOnesOwn_goWhole() {
        val board = board(listOf(card(10, 0)), emptyList(), emptyList())
        val recoloured = board.copy(tiers = board.tiers.map { if (it.id == 2L) it.copy(colorLight = "#123456") else it }).linkedTo(source).body
        assertNull(recoloured.tierLabels)
        assertEquals(PublishedTierDto("Meh", "fine", "#123456", "#AAFFAA"), recoloured.tiers!![1])

        val fewer = board.copy(tiers = board.tiers.filterNot { it.id == 2L }).linkedTo(source).body
        assertEquals(1, fewer.rows.size)
        assertEquals(listOf("Love"), fewer.tiers!!.map { it.label })
    }
}
