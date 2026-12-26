package com.artiuillab.tieryourlife.feature.community.domain.repository

import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import org.junit.Assert.assertEquals
import org.junit.Test

/** A reader's unsaved tiers on a list its author has changed since. */
class UnsavedRankingTest {

    private val before = listOf(card(0, "Dog", "dog.jpg"), card(1, "Cat", "cat.jpg"), card(2, "Cat", "cat2.jpg"), card(3, "Fox", null))
    private val mine = card(-2, "Mine", null)

    private val ranking = UnsavedRanking(
        version = 1,
        cards = before,
        tiers = listOf(tier(0, "Love", before[2], mine), tier(1, "A", before[0]), tier(-5, "Extra", before[1]), pool(before[3])),
    )

    @Test
    fun theSameVersion_isAsItWasLeft() {
        assertEquals(ranking.tiers, ranking.tiersOn(list(1, before)))
    }

    // A kept copy of the page may say other cards under the same time: the numbers of the rows are the new list's.
    @Test
    fun theSameVersionOfOtherCards_isMatchedAgain() {
        val tiers = ranking.tiersOn(list(1, before.drop(1).mapIndexed { index, card -> card.copy(id = index.toLong(), sourceIndex = index) }))

        assertEquals(listOf(listOf(1L, -2L), emptyList(), listOf(0L), listOf(2L)), tiers.map { row -> row.items.map { it.id } })
    }

    @Test
    fun cardsStayPut_byNameAndPicture_newOnesWait_andGoneOnesGo() {
        val now = listOf(card(0, "Owl", "owl.jpg"), card(1, "Cat", "cat2.jpg"), card(2, "Cat", "cat.jpg"), card(3, "Dog", "dog.jpg"))

        val tiers = ranking.tiersOn(list(2, now))

        assertEquals(listOf(listOf(1L, -2L), listOf(3L), listOf(2L), listOf(0L)), tiers.map { row -> row.items.map { it.id } })
        assertEquals(listOf("Love", "A", "Extra", "Unranked"), tiers.map { it.label })
    }

    @Test
    fun aRenamedCardOrANewPicture_isTheSameCard_asTheAuthorHasItNow() {
        val now = listOf(card(0, "Good dog", "dog.jpg"), card(1, "Cat", "cat.jpg"), card(2, "Cat", "cat2.jpg"), card(3, "Fox", "fox.jpg"))

        val tiers = ranking.tiersOn(list(2, now))

        assertEquals(listOf("Good dog"), tiers[1].items.map { it.title })
        assertEquals(listOf("fox.jpg"), tiers.last().items.map { it.imageUrl })
    }

    @Test
    fun aPictureAtAnotherOfItsAddresses_isTheSamePicture() {
        val stored = "https://firebasestorage.googleapis.com/v0/b/tieryourlife.firebasestorage.app/o/published%2Fabc%2Fdog?alt=media"
        val listed = "https://tieryourlife.com/img/original/published/abc/dog"
        val kept = card(0, "Dog", "file:///kept/dog")
        val ranking = UnsavedRanking(version = 1, cards = listOf(card(0, "Dog", stored)), tiers = listOf(tier(0, "Love", kept), pool()))

        val tiers = ranking.tiersOn(list(2, listOf(card(0, "Cat", "cat.jpg"), card(1, "Good dog", listed))))

        val dog = tiers.first().items.single()
        assertEquals(listOf(1L, "Good dog", "file:///kept/dog"), listOf(dog.id, dog.title, dog.imageUrl))
    }

    @Test
    fun aTierTheAuthorTookOff_staysTheReaders_underAnIdOfItsOwn() {
        val tiers = ranking.tiersOn(list(2, before, tiers = 1))

        assertEquals(listOf("Love", "A", "Extra", "Unranked"), tiers.map { it.label })
        assertEquals(4, tiers.map { it.id }.distinct().size)
        assertEquals(0L, tiers.first().id)
        assertEquals(true, tiers[1].id < 0)
        assertEquals(listOf("Dog"), tiers[1].items.map { it.title })
    }

    private fun card(id: Long, title: String, picture: String?) = TierItem(id, title, picture, sourceIndex = id.toInt().takeIf { it >= 0 })

    private fun tier(id: Long, label: String, vararg items: TierItem) = Tier(id, label, "#B03A32", "#F1948C", items.toList())

    private fun pool(vararg items: TierItem) = tier(-1, "Unranked", *items).copy(isPool = true)

    private fun list(version: Long, items: List<TierItem>, tiers: Int = 2) = PublishedList(
        summary = PublishedListSummary(
            id = "abc", title = "Pets", authorUid = "a", authorName = "Olena", category = "other", itemCount = items.size, updatedAtMillis = version,
        ),
        tiers = listOf(tier(0, "S"), tier(1, "A")).take(tiers),
        items = items,
    )
}
