package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ListApprovalsViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val staff = Account.SignedIn(email = null, photoUrl = null, uid = "moderator")
    private val accounts = FakeAccountRepository(staff)
    private val entry = PublishedListSummary("one", "New board", "author", "Reader", category = "other", itemCount = 3, updatedAtMillis = 1)

    @Test
    fun failedApprovalKeepsTheRowAndRetryRemovesItOnlyOnce() = runBlocking {
        val calls = mutableListOf<Pair<String, String>>()
        val response = CompletableDeferred<Result<Unit>>()
        val repo = object : FakeCommunityRepository() {
            override suspend fun pendingLists(staffUid: String) = Result.success(listOf(entry))
            override suspend fun approveList(id: String, staffUid: String): Result<Unit> {
                calls += id to staffUid
                return if (calls.size == 1) response.await() else Result.success(Unit)
            }
        }
        val vm = ListApprovalsViewModel(repo, accounts)
        vm.state.firstWithin { it is ListApprovalState.Ready }
        vm.approve(entry.id)
        vm.approve(entry.id)
        response.complete(Result.failure(IllegalStateException("offline")))
        val failed = vm.state.firstWithin { it is ListApprovalState.Ready && it.failed == entry.id } as ListApprovalState.Ready
        assertEquals(listOf(entry), failed.lists)
        assertEquals(listOf(entry.id to "moderator"), calls)
        vm.approve(entry.id)
        vm.state.firstWithin { it is ListApprovalState.Ready && it.lists.isEmpty() }
        assertEquals(listOf(entry.id to "moderator", entry.id to "moderator"), calls)
    }

    @Test
    fun signingOutWhileApprovingDropsThePreviousQueue() = runBlocking {
        val started = CompletableDeferred<String>()
        val repo = object : FakeCommunityRepository() {
            override suspend fun pendingLists(staffUid: String) = Result.success(listOf(entry))
            override suspend fun approveList(id: String, staffUid: String): Result<Unit> {
                started.complete(staffUid)
                return CompletableDeferred<Result<Unit>>().await()
            }
        }
        val vm = ListApprovalsViewModel(repo, accounts)
        vm.state.firstWithin { it is ListApprovalState.Ready }
        vm.approve(entry.id)
        assertEquals("moderator", kotlinx.coroutines.withTimeout(5000) { started.await() })
        accounts.accounts.value = Account.Guest
        vm.state.firstWithin { it == ListApprovalState.Failed }
        vm.approve(entry.id)
        assertEquals(ListApprovalState.Failed, vm.state.value)
    }
}
