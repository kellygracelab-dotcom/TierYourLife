package com.artiuillab.tieryourlife.feature.push.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The pushes as CONTRACT.md has them since 11.12: data only, every value a string. */
class PushMessageTest {

    @Test
    fun theSummary_readsEveryQueue() {
        val summary = PushMessage.of(
            mapOf("type" to "admin-summary", "id" to "s1", "total" to "5", "approval" to "3", "updates" to "0", "reports" to "2", "proposals" to "0", "at" to "1"),
        )

        assertEquals(PushMessage.AdminSummary(total = 5, approval = 3, updates = 0, reports = 2, proposals = 0), summary)
    }

    @Test
    fun theSummary_opensTheFirstQueueWithSomethingInIt_inTheWebsitesOrder() {
        fun first(vararg counts: Pair<String, String>) =
            (PushMessage.of(mapOf("type" to "admin-summary", "total" to "1") + counts) as PushMessage.AdminSummary).firstPane

        assertEquals("approval", first("approval" to "1", "reports" to "4"))
        assertEquals("updates", first("updates" to "2", "proposals" to "1"))
        assertEquals("reports", first("reports" to "1", "proposals" to "1"))
        assertEquals("proposals", first("proposals" to "7"))
        assertNull(first())
    }

    @Test
    fun aSummaryWithoutItsTotal_isNotOne() {
        assertNull(PushMessage.of(mapOf("type" to "admin-summary", "approval" to "2")))
    }

    @Test
    fun theOwnersWords_comeWithWhereTheyOpen() {
        val personal = PushMessage.of(mapOf("type" to "personal", "id" to "p", "title" to "Hi", "body" to "Look", "opens" to "list", "listId" to "L1"))
        val news = PushMessage.of(mapOf("type" to "news", "id" to "n", "title" to "New", "body" to "", "opens" to "community"))

        assertEquals(PushMessage.FromUs("p", "Hi", "Look", PushOpen.PublishedList("L1"), personal = true), personal)
        assertEquals(PushOpen.Community, (news as PushMessage.FromUs).opens)
        assertFalse(news.personal)
    }

    @Test
    fun aListWithoutItsId_orAnythingUnknown_opensHome() {
        fun opens(opens: String?, listId: String? = null) = PushOpen.of(opens, listId)

        assertEquals(PushOpen.Home, opens("list"))
        assertEquals(PushOpen.Home, opens("somewhere"))
        assertEquals(PushOpen.Home, opens(null))
        assertEquals(PushOpen.Admin(), opens("admin"))
    }

    @Test
    fun aListMade_keepsTheOwnersWordsOrLeavesThemToTheApp() {
        val own = PushMessage.of(mapOf("type" to "search-ready", "id" to "r", "listId" to "L", "listTitle" to "GTA cars", "query" to "gta cars"))
        val written = PushMessage.of(
            mapOf("type" to "search-ready", "id" to "r", "listId" to "L", "listTitle" to "GTA cars", "title" to "Done", "body" to "Go"),
        )

        assertEquals(PushMessage.SearchReady("r", "L", "GTA cars", null, null), own)
        assertEquals("Done", (written as PushMessage.SearchReady).title)
        assertNull(PushMessage.of(mapOf("type" to "search-ready", "listTitle" to "No id")))
    }

    @Test
    fun anUnknownType_isLeftAlone() {
        assertNull(PushMessage.of(mapOf("type" to "something-new", "title" to "x")))
        assertNull(PushMessage.of(emptyMap()))
    }

    @Test
    fun whereToGo_survivesTheTripThroughAnIntent() {
        listOf(PushOpen.Home, PushOpen.Community, PushOpen.PublishedList("L9"), PushOpen.SharedRanking("k7mnp2xq"), PushOpen.Admin("reports"), PushOpen.Admin()).forEach { open ->
            val extras = open.toExtras()
            assertEquals(open, PushOpen.fromExtras { extras[it] })
        }
        assertNull(PushOpen.fromExtras { null })
    }

    @Test
    fun aChannelIsOn_onlyWhenTheAppTheChannelAndTheSystemAllLetItThrough() {
        val everything = PushState(allowed = true, owner = true)

        assertTrue(everything.on(PushChannel.Admin))
        assertFalse(everything.copy(owner = false).on(PushChannel.Admin))
        assertFalse(everything.copy(allowed = false).on(PushChannel.News))
        assertFalse(everything.copy(chosen = setOf(PushChannel.Admin)).on(PushChannel.News))
        assertFalse(everything.copy(blocked = setOf(PushChannel.AskedFor)).on(PushChannel.AskedFor))
    }
}
