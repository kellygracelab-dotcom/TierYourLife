package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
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
    private var refreshed: Result<Unit> = Result.success(Unit)
    private val links = object : RankingLinks by RankingLinks.None {
        override suspend fun refresh(board: TierList, listId: String): Result<Unit> {
            sent += board.title
            return refreshed
        }

        override suspend fun noteUnsent(listId: String) {
            unsent += listId
        }
    }
    private val accounts = FakeAccountRepository(Account.Guest)

    private fun TestScope.upkeep() = DelayedLinkUpkeep(links, accounts, backgroundScope)
    private fun board(name: String) = TierList(1, name, emptyList())
    private fun person(uid: String) = Account.SignedIn(email = null, photoUrl = null, uid = uid)

    @Test
    fun aRunOfMoves_isOneRequest_tenSecondsAfterTheLast() = runTest {
        val upkeep = upkeep()
        upkeep.changed(board("first"), "list")
        advanceTimeBy(9_000)
        upkeep.changed(board("second"), "list")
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
        upkeep.changed(board("mine"), "list")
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
        upkeep.changed(board("mine"), "list")
        upkeep.left("list")
        runCurrent()
        assertTrue(said.isEmpty())
        refreshed = Result.success(Unit)
        upkeep.changed(board("mine"), "list")
        upkeep.left("list")
        runCurrent()
        assertEquals(listOf("list"), said)
    }

    @Test
    fun aGuestWhoSignsIn_keepsWhatWaits() = runTest {
        val upkeep = upkeep()
        upkeep.changed(board("mine"), "list")
        accounts.accounts.value = person("ann")
        upkeep.left("list")
        runCurrent()
        assertEquals(listOf("mine"), sent)
    }

    @Test
    fun anotherPersonsAccount_isNotSentThisOnesPlacing() = runTest {
        accounts.accounts.value = person("ann")
        val upkeep = upkeep()
        upkeep.changed(board("anns"), "list")
        accounts.accounts.value = person("bob")
        upkeep.left("list")
        runCurrent()
        assertTrue(sent.isEmpty())
    }
}
