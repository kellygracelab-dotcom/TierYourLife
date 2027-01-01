package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.feature.community.domain.FakeAdminWaiting
import com.artiuillab.tieryourlife.feature.community.domain.FakeHeldUpdates
import com.artiuillab.tieryourlife.feature.community.domain.model.HeldUpdate
import com.artiuillab.tieryourlife.feature.community.domain.model.HeldVersions
import com.artiuillab.tieryourlife.feature.community.domain.model.HeldWhy
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateDecision
import com.artiuillab.tieryourlife.feature.community.presentation.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class UpdatesViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private fun list(id: String) = PublishedListSummary(id, "Films", "author", "Ann", category = "other", itemCount = 3, updatedAtMillis = 1)
    private fun held(id: String, revision: Long = 7) = HeldUpdate(id, revision, 1, HeldWhy(0.7), list(id), list(id), null)

    @Test
    fun anApprovedUpdate_leaves_saysSo_andTheCountsAreAskedAgain() = runBlocking<Unit> {
        val updates = FakeHeldUpdates(listOf(held("a"), held("b")))
        val waiting = FakeAdminWaiting()
        val vm = UpdatesViewModel(updates, waiting)
        vm.state.firstWithin { it is UpdatesState.Ready }

        vm.approve(held("a"))

        assertEquals(R.string.admin_update_approved, withTimeout(5000) { vm.news.first() })
        val after = vm.state.firstWithin { it is UpdatesState.Ready && it.updates.size == 1 } as UpdatesState.Ready
        assertEquals("b", after.updates.single().id)
        assertEquals(listOf("a" to 7L), updates.approved)
        assertEquals(1, waiting.asked)
    }

    @Test
    fun aRefusal_sendsItsReasonTrimmed_andNothingWithoutOne() = runBlocking<Unit> {
        val updates = FakeHeldUpdates(listOf(held("a")))
        val vm = UpdatesViewModel(updates, FakeAdminWaiting())
        vm.state.firstWithin { it is UpdatesState.Ready }

        vm.refuse(held("a"), "   ")
        vm.refuse(held("a"), "  Words in a card  " + "x".repeat(600))

        assertEquals(R.string.admin_update_refused, withTimeout(5000) { vm.news.first() })
        val (id, reason, revision) = updates.refused.single()
        assertEquals("a", id)
        assertEquals(7L, revision)
        assertEquals(500, reason.length)
        assertTrue(reason.startsWith("Words in a card"))
    }

    @Test
    fun aNewerUpdate_isReadAgain_andNothingIsDecided() = runBlocking<Unit> {
        val updates = FakeHeldUpdates(listOf(held("a"))).apply { answer = UpdateDecision.Changed }
        val vm = UpdatesViewModel(updates, FakeAdminWaiting())
        vm.state.firstWithin { it is UpdatesState.Ready }
        updates.answer = UpdateDecision.Changed
        updates.waiting = listOf(held("a", revision = 8))

        vm.approve(held("a"))

        assertEquals(R.string.admin_update_changed, withTimeout(5000) { vm.news.first() })
        val again = vm.state.firstWithin { it is UpdatesState.Ready && it.updates.single().revision == 8L } as UpdatesState.Ready
        assertEquals(null, again.acting)
        assertEquals(2, updates.reads)
    }

    @Test
    fun aFailedDecision_staysOnItsCard_andTryAgainSendsTheSameReason() = runBlocking<Unit> {
        val updates = FakeHeldUpdates(listOf(held("a"))).apply { answer = UpdateDecision.Failed }
        val vm = UpdatesViewModel(updates, FakeAdminWaiting())
        vm.state.firstWithin { it is UpdatesState.Ready }

        vm.refuse(held("a"), "Words")
        val failed = vm.state.firstWithin { it is UpdatesState.Ready && it.failed != null } as UpdatesState.Ready
        assertEquals(FailedDecision("a", "Words"), failed.failed)
        assertEquals(listOf("a"), failed.updates.map { it.id })

        updates.answer = UpdateDecision.Done
        vm.again(held("a"))
        vm.state.firstWithin { it is UpdatesState.Ready && it.updates.isEmpty() }
        assertEquals(listOf("Words", "Words"), updates.refused.map { it.second })
    }

    @Test
    fun aQueueThatCannotBeRead_failsAndIsReadAgainOnRetry() = runBlocking<Unit> {
        val updates = FakeHeldUpdates(listOf(held("a"))).apply { failQueue = true }
        val vm = UpdatesViewModel(updates, FakeAdminWaiting())
        vm.state.firstWithin { it == UpdatesState.Failed }

        updates.failQueue = false
        // Where the button calls it: from this thread it can come before the failed read has ended, and be skipped.
        withContext(Dispatchers.Main) { vm.load() }

        vm.state.firstWithin { it is UpdatesState.Ready }
    }

    @Test
    fun comparing_readsBothVersionsOnce() = runBlocking<Unit> {
        val whole = PublishedList(list("a"), emptyList(), emptyList())
        val updates = FakeHeldUpdates(listOf(held("a"))).apply { versions = Result.success(HeldVersions(whole, whole)) }
        val vm = UpdatesViewModel(updates, FakeAdminWaiting())

        vm.compare("a")
        vm.compared.firstWithin { it["a"] is VersionsState.Ready }
        vm.compare("a")

        assertEquals(VersionsState.Ready(HeldVersions(whole, whole)), vm.compared.value["a"])
    }
}
