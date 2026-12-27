package com.artiuillab.tieryourlife.feature.tier.board.share

import com.artiuillab.tieryourlife.feature.community.domain.model.PlacingVersion
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinkRefusal
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinks
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnRankingLinkTest {
    private val board = TierList(1, "Pizza", emptyList())
    private var answer = CompletableDeferred<Result<String>>()
    private var asked = 0
    private var linkFrom: PlacingVersion? = null
    private val links = object : RankingLinks by RankingLinks.None {
        override suspend fun has(listId: String) = linkFrom != null
        override suspend fun follows(listId: String, version: PlacingVersion) = version == linkFrom
        override suspend fun share(board: TierList, listId: String, from: PlacingVersion): Result<String> {
            asked++
            return answer.await()
        }
        override suspend fun turnOff(listId: String) = Result.success(Unit)
    }

    private fun TestScope.open() = OwnRankingLink(links, this).also { it.opened("list", PlacingVersion.Draft()) }
    private fun OwnRankingLink.ask() = share("list", PlacingVersion.Draft()) { send -> send(board) }

    @Test
    fun closedMeanwhile_theLinkIsKept_butNoShareSheetComesLater() = runTest {
        val link = open()
        link.ask()
        runCurrent()
        link.closed()
        answer.complete(Result.success("address"))
        runCurrent()
        assertTrue(link.state.value.exists)
        link.opened("list", PlacingVersion.Draft())
        assertNull(withTimeoutOrNull(1_000) { link.made.first() })
    }

    @Test
    fun aSecondTapWhileItIsMade_asksOnce() = runTest {
        val link = open()
        repeat(2) { link.ask() }
        runCurrent()
        assertEquals(1, asked)
        answer.complete(Result.success("address"))
        assertEquals("address", link.made.first())
    }

    @Test
    fun aLinkToAnotherVersion_isSaidToBe_untilThisOneIsShared() = runTest {
        linkFrom = PlacingVersion.Copy("copy")
        val link = open()
        runCurrent()
        assertTrue(link.state.value.showsAnother)
        answer.complete(Result.failure(IllegalStateException()))
        link.ask()
        runCurrent()
        assertTrue("not moved by a refusal", link.state.value.showsAnother)

        answer = CompletableDeferred(Result.success("address"))
        link.ask()
        runCurrent()
        assertEquals(OwnLinkState(exists = true), link.state.value)
        link.opened("list", PlacingVersion.Copy("copy"))
        runCurrent()
        assertEquals(OwnLinkState(exists = true), link.state.value)
    }

    @Test
    fun aFailureNobodyNamed_isTheOrdinaryOne() = runTest {
        val link = open()
        answer.complete(Result.failure(IllegalStateException()))
        link.ask()
        runCurrent()
        assertEquals(OwnLinkState(refusal = RankingLinkRefusal.Failed), link.state.value)
    }
}
