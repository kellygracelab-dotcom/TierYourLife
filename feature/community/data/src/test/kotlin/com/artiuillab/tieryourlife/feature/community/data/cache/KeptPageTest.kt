package com.artiuillab.tieryourlife.feature.community.data.cache

import com.artiuillab.tieryourlife.feature.community.domain.model.BasedOn
import com.artiuillab.tieryourlife.feature.community.domain.model.CommunityPage
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.tier.domain.model.ListCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A kept feed reads back as the page that was kept, and only its first page is kept. */
class KeptPageTest {

    private fun summary(n: Int) = PublishedListSummary(
        id = "l$n",
        title = "List $n",
        authorUid = "u$n",
        authorName = "Author $n",
        category = ListCategory.Food.id,
        itemCount = n,
        previewImages = listOf("https://p/$n"),
        tierColors = listOf("#B03A32"),
        updatedAtMillis = 1_000L * n,
        topicId = "t",
        topicName = "Noodles",
        rankingCount = 2,
        basedOn = BasedOn("src", "Source", "Olena", authorUid = "u-olena"),
        tierCounts = listOf(n, 0, 1),
        viewerFollowsAuthor = n % 2 == 0,
    )

    @Test
    fun `a page reads back as it was kept`() {
        val page = CommunityPage(lists = listOf(summary(1), summary(2)), nextCursor = "c", followingNobody = false)

        assertEquals(page, decodePage(encodePage(page)))
    }

    // Whose list is "Your list", who is followed: the next person on the phone must see none of it.
    @Test
    fun `a page kept for one person reads as nothing kept for anyone else`() {
        val page = CommunityPage(lists = listOf(summary(1).copy(mine = true, anonymous = true)))
        val kept = encodePage(page, keptBy = "uid-a")

        assertEquals(page, decodePageFor(kept, me = "uid-a"))
        assertNull(decodePageFor(kept, me = "uid-b"))
        assertNull(decodePageFor(kept, me = null))
        assertNull(decodePageFor(encodePage(page), me = "uid-a"))
    }

    // Danylo 19.12: Popular's first page is twenty lists and the top above them; cut to twenty, the feed seemed to end.
    @Test
    fun `a first page longer than twenty is kept whole, with its cursor`() {
        val page = CommunityPage(lists = (1..24).map(::summary), nextCursor = "after-24")

        assertEquals(page, decodePage(encodePage(page)))
    }
}
