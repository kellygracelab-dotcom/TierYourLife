package com.artiuillab.tieryourlife.feature.tier.domain.lists

import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MainCopyTest {
    /** Each has less of what is asked first than the one after it, and more of all that is asked later. */
    private val byUid = copy("a", placed = 1, inPool = 1, editedAt = 1)
    private val editedLast = copy("b", placed = 1, inPool = 1, editedAt = 9)
    private val moreCards = copy("c", placed = 1, inPool = 2, editedAt = 1)
    private val morePlaced = copy("d", placed = 2, inPool = 0, editedAt = 0)
    private val inRankings = copy("e", placed = 0, inPool = 0, editedAt = null).copy(rankingOf = "list")

    @Test
    fun eachSignIsAskedOnlyWhereTheOneBeforeItIsEqual() {
        val worstFirst = listOf(copy("z", placed = 1, inPool = 1, editedAt = 1), byUid, editedLast, moreCards, morePlaced, inRankings)
        for (last in 1..worstFirst.size) {
            val some = worstFirst.take(last)
            assertEquals(some.last().uid, some.mainCopy()?.uid)
            assertEquals("whatever order they come in", some.last().uid, some.reversed().mainCopy()?.uid)
        }
    }

    @Test
    fun aBoardOutAsAListOfItsOwn_isNoCopy() {
        val published = inRankings.copy(publishedId = "mine")
        assertEquals(byUid, listOf(published, byUid).mainCopy())
        assertNull(listOf(published).mainCopy())
        assertNull(emptyList<TierList>().mainCopy())
    }

    private fun copy(uid: String, placed: Int, inPool: Int, editedAt: Long?) = TierList(
        id = uid.hashCode().toLong(),
        title = "Films",
        tiers = listOf(tier(1, placed), tier(2, inPool).copy(isPool = true)),
        takenFrom = "list",
        editedAt = editedAt,
        uid = uid,
    )

    private fun tier(id: Long, cards: Int) = Tier(id, "S", "#B03A32", "#F1948C", List(cards) { TierItem(id * 10 + it, "Card $it", null) })
}
