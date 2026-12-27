package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.community.domain.model.PlacingVersion
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinks
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DelayedLinkUpkeepTest {

    private val sent = mutableListOf<String>()
    private val unsent = mutableListOf<String>()
    private val versions = mutableListOf<PlacingVersion>()
    private val savedAs = mutableListOf<String>()
    private val draft = PlacingVersion.Draft()
    private val copy = PlacingVersion.Copy("copy")
    private var refreshed: Result<Unit> = Result.success(Unit)
    private val links = object : RankingLinks by RankingLinks.None {
        override suspend fun refresh(board: TierList, listId: String, from: PlacingVersion): Result<Unit> {
            sent += board.title
            versions += from
            return refreshed
        }

        override suspend fun noteUnsent(listId: String, from: PlacingVersion) {
            unsent += listId
        }

        override suspend fun saved(listId: String, draft: PlacingVersion.Draft, uid: String) {
            savedAs += uid
        }
    }
    private val accounts = FakeAccountRepository(Account.Guest)

    private fun TestScope.upkeep() = DelayedLinkUpkeep(links, accounts, backgroundScope)
    private fun board(name: String) = TierList(1, name, emptyList())
    private fun person(uid: String) = Account.SignedIn(email = null, photoUrl = null, uid = uid)

    @Test
    fun aRunOfMoves_isOneRequest_tenSecondsAfterTheLast() = runTest {
        val upkeep = upkeep()
        upkeep.changed(board("first"), "list", draft)
        advanceTimeBy(9_000)
        upkeep.changed(board("second"), "list", draft)
        advanceTimeBy(9_000)
        assertTrue(sent.isEmpty())
        assertTrue("kept on the device meanwhile", unsent.isNotEmpty())
        advanceTimeBy(1_001)
        runCurrent()
        assertEquals(listOf("second"), sent)
    }

    @Test
    fun leaving_sendsAtOnce_andOnlyOnce() = runTest {
        val upkeep = upkeep()
        upkeep.changed(board("mine"), "list", draft)
        upkeep.left("list")
        runCurrent()
        assertEquals(listOf("mine"), sent)
        advanceTimeBy(20_000)
        upkeep.left("list")
        runCurrent()
        assertEquals(listOf("mine"), sent)
    }

    @Test
    fun onlyALinkThatWasBroughtUpToDate_isNamed() = runTest {
        val upkeep = upkeep()
        val said = mutableListOf<String>()
        backgroundScope.launch { upkeep.said.collect { said += it } }
        runCurrent()
        refreshed = Result.failure(IllegalStateException("offline"))
        upkeep.changed(board("mine"), "list", draft)
        upkeep.left("list")
        runCurrent()
        assertTrue(said.isEmpty())
        refreshed = Result.success(Unit)
        upkeep.changed(board("mine"), "list", draft)
        upkeep.left("list")
        runCurrent()
        assertEquals(listOf("list"), said)
    }

    @Test
    fun aGuestWhoSignsIn_keepsWhatWaits() = runTest {
        val upkeep = upkeep()
        upkeep.changed(board("mine"), "list", draft)
        accounts.accounts.value = person("ann")
        upkeep.left("list")
        runCurrent()
        assertEquals(listOf("mine"), sent)
    }

    @Test
    fun anotherPersonsAccount_isNotSentThisOnesPlacing() = runTest {
        accounts.accounts.value = person("ann")
        val upkeep = upkeep()
        upkeep.changed(board("anns"), "list", draft)
        accounts.accounts.value = person("bob")
        upkeep.left("list")
        runCurrent()
        assertTrue(sent.isEmpty())
    }

    @Test
    fun whatTheCopyWaitsToSay_isNotReplacedByAMoveOnTheDraft() = runTest {
        val upkeep = upkeep()
        upkeep.changed(board("copy"), "list", copy)
        upkeep.changed(board("draft"), "list", draft)
        upkeep.changed(board("other"), "another list", draft)
        upkeep.left("list")
        runCurrent()
        assertEquals(mapOf(copy to "copy", draft to "draft"), versions.zip(sent).toMap())
    }

    @Test
    fun aSavedDraft_goesAsTheCopy_once() = runTest {
        val upkeep = upkeep()
        upkeep.changed(board("draft"), "list", draft)
        upkeep.saved(board("saved"), "list", draft, "copy")
        advanceTimeBy(10_001)
        runCurrent()
        assertEquals(listOf("copy"), savedAs)
        assertEquals(listOf("saved"), sent)
        assertEquals(listOf<PlacingVersion>(copy), versions)
    }
}
