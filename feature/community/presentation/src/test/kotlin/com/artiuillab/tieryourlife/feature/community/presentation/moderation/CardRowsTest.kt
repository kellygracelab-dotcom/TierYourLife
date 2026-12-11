package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import org.junit.Assert.assertEquals
import org.junit.Test

class CardRowsTest {
    private val summary = PublishedListSummary("a", "Films", "author", "Ann", category = "other", itemCount = 3, updatedAtMillis = 1)

    private fun tier(label: String) = Tier(0, label, "#fff", "#000", emptyList())

    private fun item(title: String) = TierItem(id = 0, title = title, imageUrl = null)

    @Test
    fun cardsGoUnderTheirTiers_andTheLooseOnesLast_emptyTiersLeftOut() {
        val list = PublishedList(
            summary,
            tiers = listOf(tier("S"), tier("A"), tier("B")),
            items = listOf(item("Alien"), item("Heat"), item("Up"), item("Jaws")),
            arrangement = listOf(0, null, 0, 2),
        )

        assertEquals(listOf("S" to listOf("Alien", "Up"), "B" to listOf("Jaws"), "" to listOf("Heat")), cardRows(list))
    }

    @Test
    fun aSnapshotWithNoArrangement_showsEveryCardLoose() {
        val list = PublishedList(summary, listOf(tier("S")), listOf(item("Alien")))

        assertEquals(listOf("" to listOf("Alien")), cardRows(list))
    }
}
