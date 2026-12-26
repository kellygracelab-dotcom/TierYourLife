package com.artiuillab.tieryourlife.feature.tier.presentation.tierlists

import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.repository.StartedSync
import com.artiuillab.tieryourlife.feature.tier.domain.repository.BoardOwner
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BoardSync
import com.artiuillab.tieryourlife.feature.tier.domain.sync.SyncReport
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList

/** Danylo, 24.12: signed in on a new phone, Your lists greeted a newcomer for a second before the account's lists came. */
class FirstListsAfterSignInTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val accounts = FakeAccountRepository(Account.Guest)
    private val owner = object : BoardOwner {
        override val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    }
    private val repository = FakeTierRepository(initial = emptyList())

    /** Each run waits for its answer from the test. */
    private class Answering : BoardSync {
        val runs = MutableStateFlow(0)
        val answers = Channel<Result<SyncReport>>(Channel.UNLIMITED)

        override suspend fun sync(): SyncReport {
            runs.value++
            return answers.receive().getOrThrow()
        }

        suspend fun started(run: Int) = withTimeout(WAIT_MS) { runs.first { it >= run } }
    }

    private val sync = Answering()

    /** Asked for last in every load: the load is over, and a sign-in after it starts one run rather than two. */
    private class Loads : StartedSync by StartedSync.None {
        val done = MutableStateFlow(0)

        override fun request() = done.update { it + 1 }
    }

    private val loads = Loads()

    private fun viewModel(preferences: FakeAppPreferences = FakeAppPreferences()) =
        testTierListsViewModel(repository, FakeCommunityRepository(), preferences, accounts, sync, NoPictureRestore, owner, startedSync = loads)

    private suspend fun TierListsViewModel.shows(what: (TierListsUiState.Success) -> Boolean) =
        withTimeout(WAIT_MS) { state.first { it is TierListsUiState.Success && what(it) } } as TierListsUiState.Success

    private suspend fun signIn(who: Account.SignedIn = ANN) {
        withTimeout(WAIT_MS) { owner.changes.subscriptionCount.first { it > 0 } }
        accounts.accounts.value = who
        owner.changes.emit(Unit)
    }

    private suspend fun signedInAndWaiting(preferences: FakeAppPreferences = FakeAppPreferences()): TierListsViewModel {
        val viewModel = viewModel(preferences)
        viewModel.loadTierLists()
        withTimeout(WAIT_MS) { loads.done.first { it > 0 } }
        signIn()
        viewModel.shows { it.listsOnTheirWay }
        sync.started(1)
        return viewModel
    }

    @Test
    fun theListsComeStraightAfterTheLoading_withNoNewcomersScreenBetween() = runBlocking<Unit> {
        val viewModel = signedInAndWaiting()
        val seen = CopyOnWriteArrayList<TierListsUiState>()
        val watching = launch(Dispatchers.Unconfined, start = CoroutineStart.UNDISPATCHED) { viewModel.state.collect { seen += it } }

        repository.createTierList("Films", emptyList())
        sync.answers.send(Result.success(SyncReport(signedIn = true, carried = 1)))

        viewModel.shows { it.lists.singleOrNull()?.title == "Films" }
        watching.cancel()
        assertTrue(seen.none { it is TierListsUiState.Success && it.totalListCount == 0 && !it.listsOnTheirWay })
        assertFalse((seen.last() as TierListsUiState.Success).listsOnTheirWay)
    }

    @Test
    fun anAccountWithNoLists_getsTheNewcomersScreen_onceItSaysSo() = runBlocking<Unit> {
        val viewModel = signedInAndWaiting()

        sync.answers.send(Result.success(SyncReport(signedIn = true)))

        assertEquals(0, viewModel.shows { !it.listsOnTheirWay }.totalListCount)
    }

    // The first run after a sign-in goes nowhere while the sign-in still settles whose this phone's boards are.
    @Test
    fun aRunThatAskedNothing_isNoAnswer() = runBlocking<Unit> {
        val viewModel = signedInAndWaiting()
        val ended = async(start = CoroutineStart.UNDISPATCHED) { viewModel.shows { !it.listsOnTheirWay } }

        sync.answers.send(Result.success(SyncReport(signedIn = false)))
        owner.changes.emit(Unit)
        sync.started(2)
        assertFalse(ended.isCompleted)

        sync.answers.send(Result.success(SyncReport(signedIn = true)))
        ended.await()
    }

    @Test
    fun withNoNetwork_theOrdinaryScreenIsBack() = runBlocking<Unit> {
        val viewModel = signedInAndWaiting()

        sync.answers.send(Result.failure(IOException("offline")))

        viewModel.shows { !it.listsOnTheirWay }
    }

    @Test
    fun signedOutMeanwhile_theOrdinaryScreenIsBack() = runBlocking<Unit> {
        val viewModel = signedInAndWaiting()

        accounts.accounts.value = Account.Guest

        viewModel.shows { !it.listsOnTheirWay }
    }

    @Test
    fun withBackupOff_nothingIsWaitedFor() = runBlocking<Unit> {
        val viewModel = viewModel(FakeAppPreferences(backUpBoards = false))
        val seen = CopyOnWriteArrayList<TierListsUiState>()
        val watching = launch(Dispatchers.Unconfined, start = CoroutineStart.UNDISPATCHED) { viewModel.state.collect { seen += it } }
        viewModel.loadTierLists()
        viewModel.shows { true }

        signIn()
        viewModel.shows { it.localOnly == LocalOnly.Kept }
        repository.createTierList("Made here", emptyList())
        viewModel.loadTierLists()
        viewModel.shows { it.totalListCount == 1 }
        watching.cancel()

        assertTrue(seen.none { it is TierListsUiState.Success && it.listsOnTheirWay })
        assertEquals(0, sync.runs.value)
    }

    // The first launch, with nobody signed in: the newcomer's screen is the first thing after the read, as before.
    @Test
    fun withoutASignIn_nothingIsWaitedFor() = runBlocking<Unit> {
        val viewModel = viewModel()
        val seen = CopyOnWriteArrayList<TierListsUiState>()
        val watching = launch(Dispatchers.Unconfined, start = CoroutineStart.UNDISPATCHED) { viewModel.state.collect { seen += it } }

        viewModel.loadTierLists()
        viewModel.shows { true }
        watching.cancel()

        assertEquals(TierListsUiState.Loading, seen.first())
        assertTrue(seen.filterIsInstance<TierListsUiState.Success>().none { it.listsOnTheirWay })
        assertEquals(0, sync.runs.value)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun anAnswerThatNeverComes_isGivenUpOn() = runTest {
        val givenUp = mutableListOf<String>()
        val scope = TestScope(StandardTestDispatcher(testScheduler))
        val lists = FirstLists(scope) { givenUp += it }

        lists.expect("ann")
        advanceTimeBy(FirstLists.GIVE_UP_MS - 1)
        runCurrent()
        assertTrue(givenUp.isEmpty())
        // Asked anew, the time is counted anew.
        lists.expect("ann")
        advanceTimeBy(FirstLists.GIVE_UP_MS - 1)
        runCurrent()
        assertTrue(givenUp.isEmpty())
        advanceTimeBy(2)
        assertEquals(listOf("ann"), givenUp)

        lists.expect("ann")
        lists.over()
        advanceTimeBy(FirstLists.GIVE_UP_MS * 2)
        assertEquals(1, givenUp.size)
        assertFalse(lists.expected("ann"))
    }

    private companion object {
        const val WAIT_MS = 5_000L
        val ANN = Account.SignedIn(email = "ann@example.com", photoUrl = null, uid = "ann")
    }
}
