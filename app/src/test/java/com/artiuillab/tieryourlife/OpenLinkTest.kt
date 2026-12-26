package com.artiuillab.tieryourlife

import com.artiuillab.tieryourlife.feature.push.domain.PushOpen
import org.junit.Assert.assertEquals
import org.junit.Test

class OpenLinkTest {

    @Test
    fun aListsAddress_opensThatList() {
        assertEquals(PushOpen.PublishedList("QE4zjs3mnqlDt9puTWbI"), opensAt(listOf("l", "QE4zjs3mnqlDt9puTWbI")))
    }

    @Test
    fun aPlacingsAddress_opensThatPlacing() {
        assertEquals(PushOpen.SharedRanking("k7mnp2xq"), opensAt(listOf("r", "k7mnp2xq")))
    }

    @Test
    fun anythingElseUnderIt_opensCommunity() {
        listOf(
            emptyList(),
            listOf("l"),
            listOf("l", ""),
            listOf("r"),
            listOf("r", ""),
            listOf("r", "../l"),
            listOf("x", "abc"),
            listOf("l", "abc", "more"),
            listOf("l", ".."),
            listOf("l", "a/../../admin"),
            listOf("l", "a b"),
            listOf("l", "a".repeat(65)),
        ).forEach { path -> assertEquals(path.toString(), PushOpen.Community, opensAt(path)) }
    }
}
