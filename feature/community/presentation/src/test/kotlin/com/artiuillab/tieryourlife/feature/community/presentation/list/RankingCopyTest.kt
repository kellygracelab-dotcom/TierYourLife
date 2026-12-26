package com.artiuillab.tieryourlife.feature.community.presentation.list

import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.presentation.list.components.isCopyOf
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RankingCopyTest {

    private val dune = TierItem(0, "Dune", "https://tieryourlife.com/img/original/published/films/dune")
    private val source = PublishedList(
        summary = PublishedListSummary(
            id = "films", title = "Films", authorUid = "house", authorName = "TierYourLife", category = "film_tv", itemCount = 1, updatedAtMillis = 5,
        ),
        tiers = emptyList(),
        items = listOf(dune),
    )

    private fun board(picture: String) = TierList(
        id = 7, title = "Films", takenFrom = "films", originVersion = 5,
        tiers = listOf(Tier(1, "Pool", "#1", "#1", listOf(dune.copy(imageUrl = picture, sourceIndex = 0)), isPool = true)),
    )

    @Test
    fun aCopyWithItsPicturesAtTheirOldAddresses_isStillACopy() {
        val empty = board(requireNotNull(dune.imageUrl))
        val stored = "https://firebasestorage.googleapis.com/v0/b/tieryourlife.firebasestorage.app/o/published%2Ffilms%2Fdune?alt=media"
        assertTrue(board(stored).isCopyOf(source, empty))
        assertFalse(board("https://elsewhere.com/dune.jpg").isCopyOf(source, empty))
    }
}
