package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.community.domain.FakeAdminWaiting
import com.artiuillab.tieryourlife.feature.community.domain.model.AdminCounts
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** The badge belongs to the account it was counted for. */
class AdminCountsViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val owner = Account.SignedIn(email = null, photoUrl = null, uid = "owner")
    private val reader = Account.SignedIn(email = null, photoUrl = null, uid = "reader")

    @Test
    fun anotherAccount_forgetsTheLastOnesCount_andAsksForItsOwn() = runBlocking {
        val accounts = FakeAccountRepository(owner)
        val waiting = FakeAdminWaiting(AdminCounts(awaitingApproval = 5), answer = Result.success(null))
        val viewModel = AdminCountsViewModel(waiting, accounts)
        viewModel.counts.firstWithin { it?.total == 5 }

        accounts.accounts.value = reader

        assertNull(viewModel.counts.firstWithin { it == null })
        until { waiting.asked == 1 }
    }

    @Test
    fun signingOut_forgetsTheCount_andAsksNothing() = runBlocking {
        val accounts = FakeAccountRepository(owner)
        val waiting = FakeAdminWaiting(AdminCounts(reports = 2))
        val viewModel = AdminCountsViewModel(waiting, accounts)

        accounts.accounts.value = Account.Guest

        assertNull(viewModel.counts.firstWithin { it == null })
        assertEquals(0, waiting.asked)
    }

    // The launch's account is the one the remembered count is for: keeping it is right, asking is the resume's job.
    @Test
    fun theAccountItStartedWith_keepsWhatWasRemembered() = runBlocking {
        val waiting = FakeAdminWaiting(AdminCounts(reports = 2))
        val viewModel = AdminCountsViewModel(waiting, FakeAccountRepository(owner))

        viewModel.onResume()

        until { waiting.asked == 1 }
        assertEquals(2, viewModel.counts.value?.total)
    }

    @Test
    fun comingBack_asksNobodyWhoIsNotKnownStaff() = runBlocking {
        val waiting = FakeAdminWaiting(answer = Result.success(AdminCounts(reports = 1)))
        val viewModel = AdminCountsViewModel(waiting, FakeAccountRepository(reader))

        viewModel.onResume()
        viewModel.refresh()

        // One thread runs both in order: once the refresh has answered, the resume has been and gone.
        assertEquals(1, viewModel.counts.firstWithin { it != null }?.total)
        assertEquals(1, waiting.asked)
    }

    private suspend fun until(condition: () -> Boolean) = withTimeout(5_000) {
        while (!condition()) delay(10)
    }
}
