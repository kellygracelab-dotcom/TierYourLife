package com.artiuillab.tieryourlife.feature.tier.data.sync

import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierListEntity
import org.junit.Assert.assertEquals
import org.junit.Test

/** A change pulled from the account replaces what it carries and nothing else. */
class PulledBoardTest {

    private val here = TierListEntity(
        id = 7,
        uid = "b-1",
        title = "Films",
        publishedFingerprint = "sent-once",
        topicId = "t-1",
        topicName = "Sci-fi",
        newTopicName = "Space operas",
        takenFrom = "pub-9",
        rankingOf = "pub-3",
        arrivedFrom = "Pixel 7",
        favouritedAt = 1_793_146_000_000,
    )

    private val pulled = TierListEntity(id = 7, uid = "b-1", title = "Films, renamed on the web", anonymous = true)

    @Test
    fun `the star and the other fields only this phone keeps survive a pulled change`() {
        val kept = pulled.keepingLocalFieldsOf(here)

        assertEquals(1_793_146_000_000, kept.favouritedAt)
        assertEquals("sent-once", kept.publishedFingerprint)
        assertEquals("t-1", kept.topicId)
        assertEquals("Sci-fi", kept.topicName)
        assertEquals("Space operas", kept.newTopicName)
        assertEquals("pub-9", kept.takenFrom)
        assertEquals("pub-3", kept.rankingOf)
        assertEquals("Pixel 7", kept.arrivedFrom)
    }

    @Test
    fun `a pulled star wins only when it changed later`() {
        val later = pulled.copy(favouritedAt = null, favouriteChangedAt = 1_793_146_000_001).keepingLocalFieldsOf(here)
        val earlier = pulled.copy(favouritedAt = 5, favouriteChangedAt = 1_793_145_999_999).keepingLocalFieldsOf(here)

        assertEquals(null, later.favouritedAt)
        assertEquals(1_793_146_000_001, later.favouriteChangedAt)
        assertEquals(1_793_146_000_000, earlier.favouritedAt)
    }

    // Proxy 14.12: the base belongs to the content it came with.
    @Test
    fun `a pulled base and topic win, and an account that says none leaves none`() {
        val mine = here.copy(publishedId = "pub-1", publishedRevision = 4)
        val theirs = pulled.copy(publishedId = "pub-1", publishedRevision = 7, topicId = "t-2").keepingLocalFieldsOf(mine)
        val silent = pulled.copy(publishedId = "pub-1").keepingLocalFieldsOf(mine)
        val another = pulled.copy(publishedId = "pub-2").keepingLocalFieldsOf(mine)

        assertEquals(7L, theirs.publishedRevision)
        assertEquals("t-2", theirs.topicId)
        assertEquals(null, theirs.topicName)
        assertEquals(null, silent.publishedRevision)
        assertEquals("Sci-fi", silent.topicName)
        assertEquals(null, another.publishedRevision)
    }

    // QA 14.12 (D-A3): the website's Update came down with its base; what this phone sent says nothing of it.
    @Test
    fun `a newer base from the account drops what this phone last sent, the same base keeps it`() {
        val mine = here.copy(publishedId = "pub-1", publishedRevision = 20)

        assertEquals(null, pulled.copy(publishedId = "pub-1", publishedRevision = 21).keepingLocalFieldsOf(mine).publishedFingerprint)
        assertEquals("sent-once", pulled.copy(publishedId = "pub-1", publishedRevision = 20).keepingLocalFieldsOf(mine).publishedFingerprint)
        assertEquals("sent-once", pulled.copy(publishedId = "pub-1").keepingLocalFieldsOf(mine).publishedFingerprint)
    }

    // Proxy 14.12: two contents made one keep the lower base; one side knowing none leaves none.
    @Test
    fun `a merge keeps the lower base`() {
        val ours = here.copy(publishedId = "pub-1", publishedRevision = 6)
        val theirs = pulled.copy(publishedId = "pub-1", publishedRevision = 4)

        assertEquals(4L, lowerBase(ours, theirs))
        assertEquals(null, lowerBase(ours, theirs.copy(publishedRevision = null)))
        assertEquals(null, lowerBase(ours, theirs.copy(publishedId = "pub-2")))
    }

    @Test
    fun `what the account carries comes from the account`() {
        val kept = pulled.keepingLocalFieldsOf(here)

        assertEquals("Films, renamed on the web", kept.title)
        assertEquals(true, kept.anonymous)
    }
}
