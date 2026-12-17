package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.community.domain.FakeAdminWaiting
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.BanLength
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.presentation.R
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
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
        val vm = ListApprovalsViewModel(repo, accounts, FakeAdminWaiting())
        vm.state.firstWithin { it is ListApprovalState.Ready }
        vm.approve(entry.id)
        vm.approve(entry.id)
        response.complete(Result.failure(IllegalStateException("offline")))
        assertEquals(R.string.admin_action_failed, kotlinx.coroutines.withTimeout(5000) { vm.news.first() })
        val failed = vm.state.firstWithin { it is ListApprovalState.Ready && it.busy == null } as ListApprovalState.Ready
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
        val vm = ListApprovalsViewModel(repo, accounts, FakeAdminWaiting())
        vm.state.firstWithin { it is ListApprovalState.Ready }
        vm.approve(entry.id)
        assertEquals("moderator", kotlinx.coroutines.withTimeout(5000) { started.await() })
        accounts.accounts.value = Account.Guest
        vm.state.firstWithin { it == ListApprovalState.Failed }
        vm.approve(entry.id)
        assertEquals(ListApprovalState.Failed, vm.state.value)
    }

    /** Approved, the card goes, the website's words say so, and the counts are asked again. */
    @Test
    fun anApprovedList_leaves_saysSo_andTheCountsAreAskedAgain() = runBlocking {
        val repo = object : FakeCommunityRepository() {
            override suspend fun pendingLists(staffUid: String) = Result.success(listOf(entry))
            override suspend fun approveList(id: String, staffUid: String) = Result.success(Unit)
        }
        val waiting = FakeAdminWaiting()
        val vm = ListApprovalsViewModel(repo, accounts, waiting)
        vm.state.firstWithin { it is ListApprovalState.Ready }

        vm.approve(entry.id)

        assertEquals(R.string.approvals_approved, kotlinx.coroutines.withTimeout(5000) { vm.news.first() })
        vm.state.firstWithin { it is ListApprovalState.Ready && it.lists.isEmpty() }
        assertEquals(1, waiting.asked)
    }

    /** Remove, as on the website: one take-down with the ban chosen, and the card goes. */
    @Test
    fun removingAWaitingList_takesItDownWithTheBan() = runBlocking {
        val takenDown = mutableListOf<Pair<String, BanLength?>>()
        val repo = object : FakeCommunityRepository() {
            override suspend fun pendingLists(staffUid: String) = Result.success(listOf(entry))
            override suspend fun takeDown(publishedId: String, ban: BanLength?): Result<Unit> {
                takenDown += publishedId to ban
                return Result.success(Unit)
            }
        }
        val vm = ListApprovalsViewModel(repo, accounts, FakeAdminWaiting())
        vm.state.firstWithin { it is ListApprovalState.Ready }

        vm.takeDown(entry.id, BanLength.Week)

        assertEquals(R.string.moderation_taken_down, kotlinx.coroutines.withTimeout(5000) { vm.news.first() })
        vm.state.firstWithin { it is ListApprovalState.Ready && it.lists.isEmpty() }
        assertEquals(listOf(entry.id to BanLength.Week), takenDown)
    }

    /** «Approve, not for the home page» is its own call, and says what it came to. */
    @Test
    fun approvingOffTheHomePage_callsItsOwnRoute_andSaysSo() = runBlocking {
        val calls = mutableListOf<String>()
        val repo = object : FakeCommunityRepository() {
            override suspend fun pendingLists(staffUid: String) = Result.success(listOf(entry))
            override suspend fun approveList(id: String, staffUid: String): Result<Unit> {
                calls += "approve"
                return Result.success(Unit)
            }
            override suspend fun approveListOffHome(id: String, staffUid: String): Result<Unit> {
                calls += "off home $id $staffUid"
                return Result.success(Unit)
            }
        }
        val vm = ListApprovalsViewModel(repo, accounts, FakeAdminWaiting())
        vm.state.firstWithin { it is ListApprovalState.Ready }

        vm.approveOffHome(entry.id)

        assertEquals(R.string.approvals_approved_off_home, kotlinx.coroutines.withTimeout(5000) { vm.news.first() })
        vm.state.firstWithin { it is ListApprovalState.Ready && it.lists.isEmpty() }
        assertEquals(listOf("off home one moderator"), calls)
    }

    @Test
    fun aListThatCameLater_showsOnRefresh_withTheOldOnesKeptUpMeanwhile() = runBlocking<Unit> {
        val later = entry.copy(id = "two", title = "Later board")
        val second = CompletableDeferred<Result<List<PublishedListSummary>>>()
        var asked = 0
        val repo = object : FakeCommunityRepository() {
            override suspend fun pendingLists(staffUid: String): Result<List<PublishedListSummary>> {
                asked++
                return if (asked == 1) Result.success(listOf(entry)) else second.await()
            }
        }
        val vm = ListApprovalsViewModel(repo, accounts, FakeAdminWaiting())
        vm.state.firstWithin { it is ListApprovalState.Ready }

        vm.refresh()
        val meanwhile = vm.state.firstWithin { it is ListApprovalState.Ready && it.refreshing } as ListApprovalState.Ready
        assertEquals(listOf(entry), meanwhile.lists)
        vm.approve(entry.id)
        vm.refresh()
        second.complete(Result.success(listOf(entry, later)))

        val shown = vm.state.firstWithin { it is ListApprovalState.Ready && !it.refreshing } as ListApprovalState.Ready
        assertEquals(listOf(entry, later), shown.lists)
        assertEquals(2, asked)
    }

    @Test
    fun aFailedRefresh_keepsWhatWasShown() = runBlocking<Unit> {
        var asked = 0
        val repo = object : FakeCommunityRepository() {
            override suspend fun pendingLists(staffUid: String): Result<List<PublishedListSummary>> {
                asked++
                return if (asked == 1) Result.success(listOf(entry)) else Result.failure(IllegalStateException("offline"))
            }
        }
        val vm = ListApprovalsViewModel(repo, accounts, FakeAdminWaiting())
        vm.state.firstWithin { it is ListApprovalState.Ready }

        vm.refresh()

        vm.state.firstWithin { asked == 2 && it is ListApprovalState.Ready && !it.refreshing }
        assertEquals(ListApprovalState.Ready(listOf(entry)), vm.state.value)
    }
}
