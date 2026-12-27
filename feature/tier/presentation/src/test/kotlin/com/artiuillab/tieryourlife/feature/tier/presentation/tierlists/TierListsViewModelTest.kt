package com.artiuillab.tieryourlife.feature.tier.presentation.tierlists

import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.repository.Carried
import com.artiuillab.tieryourlife.feature.community.domain.repository.CarryRequest
import com.artiuillab.tieryourlife.feature.community.domain.repository.Carrying
import com.artiuillab.tieryourlife.feature.community.domain.repository.PublishCarrier
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingDraft
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingDrafts
import com.artiuillab.tieryourlife.feature.community.domain.repository.StartedRanking
import com.artiuillab.tieryourlife.feature.community.domain.repository.StartedSync
import com.artiuillab.tieryourlife.feature.community.domain.repository.StartedSyncOutcome
import com.artiuillab.tieryourlife.feature.play.domain.FakeSavedGames
import com.artiuillab.tieryourlife.feature.play.domain.GameKind
import com.artiuillab.tieryourlife.feature.play.domain.GameSpec
import com.artiuillab.tieryourlife.feature.play.domain.SavedGame
import com.artiuillab.tieryourlife.feature.tier.board.play.PlayRequest
import com.artiuillab.tieryourlife.feature.tier.domain.lists.BoardFilters
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft
import com.artiuillab.tieryourlife.feature.tier.domain.model.RemovedTierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItemSource
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListDisplayMode
import com.artiuillab.tieryourlife.feature.tier.domain.model.TrashEntry
import com.artiuillab.tieryourlife.feature.tier.domain.repository.BoardOwner
import com.artiuillab.tieryourlife.feature.tier.domain.repository.PublishedStanding
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BoardSync
import com.artiuillab.tieryourlife.feature.tier.domain.sync.PictureRestore
import com.artiuillab.tieryourlife.feature.tier.domain.sync.SyncReport
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TierListsViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    // Edited-at is spelled out because the screen opens on Newest, and two
    // boards without one are ordered by the tie-break rather than by anything
    // this test means to say.
    @Test
    fun loadTierLists_showsExactlyWhatTheRepositoryReturned_noneAdded() = runBlocking {
        val repository = FakeTierRepository(
            initial = listOf(
                fakeList(id = 1, title = "Existing list", editedAt = 2),
                fakeList(id = 2, title = "Another list", editedAt = 1),
            ),
        )
        val viewModel = testTierListsViewModel(repository, TestCommunity(), FakeAppPreferences(), FakeAccountRepository(), NoBoardSync, NoPictureRestore, NoOwnerChange)

        viewModel.loadTierLists()
        val state = viewModel.state.firstWithin { it is TierListsUiState.Success } as TierListsUiState.Success

        assertEquals(listOf(1L, 2L), state.lists.map { it.id })
        assertEquals(listOf("Existing list", "Another list"), state.lists.map { it.title })
        assertEquals(0, repository.getByIdCalls)
    }

    /** Danylo's phone, 27.12: the name in Your lists stayed Russian until the copy was opened. */
    @Test
    fun aCopySavedInAnotherLanguage_isNamedInTheReaders_withoutBeingOpened() = runBlocking {
        val boards = FakeTierRepository(initial = listOf(fakeList(id = 1, title = "Фильмы"), fakeList(id = 2, title = "Пицца")))
        val left = mutableListOf(1L, 2L)
        val repository = object : TierRepository by boards {
            override suspend fun copiesWithoutWords() = left.toList()
            override suspend fun refreshWords(id: Long): Boolean {
                left -= id
                if (id == 1L) boards.renameTierList(1, "Films")
                return id == 1L
            }
        }
        val viewModel = testTierListsViewModel(repository, TestCommunity(), FakeAppPreferences(), FakeAccountRepository(), NoBoardSync, NoPictureRestore, NoOwnerChange)

        viewModel.loadTierLists()
        viewModel.state.firstWithin { state -> (state as? TierListsUiState.Success)?.lists?.map { it.title }?.toSet() == setOf("Films", "Пицца") }
        assertEquals(emptyList<Long>(), left)
    }

    /** Words that are not there to keep, or give way to another copy's, are not asked for in a circle. */
    @Test
    fun aCopyStillWithoutWords_isAskedForOnce() = runBlocking {
        val boards = FakeTierRepository(initial = listOf(fakeList(id = 1, title = "Фильмы"), fakeList(id = 2, title = "Пицца")))
        val asked = mutableListOf<Long>()
        var looks = 0
        val lookedAgain = kotlinx.coroutines.CompletableDeferred<Unit>()
        val repository = object : TierRepository by boards {
            override suspend fun copiesWithoutWords(): List<Long> {
                if (++looks == 2) lookedAgain.complete(Unit)
                return if (looks > 5) emptyList() else listOf(1, 2)
            }
            override suspend fun refreshWords(id: Long): Boolean {
                asked += id
                return false
            }
        }
        val viewModel = testTierListsViewModel(repository, TestCommunity(), FakeAppPreferences(), FakeAccountRepository(), NoBoardSync, NoPictureRestore, NoOwnerChange)

        viewModel.loadTierLists()
        kotlinx.coroutines.withTimeout(5_000) { lookedAgain.await() }
        kotlinx.coroutines.delay(100)
        assertEquals(listOf(1L, 2L), asked)
    }

    /** Codex AD22: a starter files its board in its section before the board opens, as the site's does. */
    @Test
    fun suggestedBoardKeepsCategory() = runBlocking {
        val repository = FakeTierRepository(initial = emptyList())
        val preferences = FakeAppPreferences()
        val viewModel = testTierListsViewModel(repository, TestCommunity(), preferences, FakeAccountRepository(), NoBoardSync, NoPictureRestore, NoOwnerChange)
        val opened = kotlinx.coroutines.CompletableDeferred<Long>()

        viewModel.createTierList("Игры", emptyList(), { opened.complete(it) }, section = "games")

        val board = repository.getTierListById(kotlinx.coroutines.withTimeout(5_000) { opened.await() })
        assertEquals("Игры", board?.title)
        assertEquals("games", board?.category)
        // UX review 23.12, item 6: popular games are offered on it.
        assertEquals("games", preferences.starterSection(checkNotNull(board).id))
    }

    @Test
    fun loadTierLists_onAnEmptyRepository_staysEmpty_andCreatesNothing() = runBlocking {
        val repository = FakeTierRepository(initial = emptyList())
        val viewModel = testTierListsViewModel(repository, TestCommunity(), FakeAppPreferences(), FakeAccountRepository(), NoBoardSync, NoPictureRestore, NoOwnerChange)

        viewModel.loadTierLists()
        val state = viewModel.state.firstWithin { it is TierListsUiState.Success } as TierListsUiState.Success

        assertEquals(emptyList<Long>(), state.lists.map { it.id })
        assertEquals(0, state.totalListCount)
    }

    // Danylo, 24.12: a newcomer's first lists come as pictures, and lists already there keep their rows.
    @Test
    fun theFirstLoad_settlesTheView_byWhetherThereAreLists() = runBlocking {
        suspend fun picturesWith(lists: List<TierList>): Boolean {
            val viewModel = testTierListsViewModel(FakeTierRepository(initial = lists), TestCommunity(), FakeAppPreferences(), FakeAccountRepository(), NoBoardSync, NoPictureRestore, NoOwnerChange)
            viewModel.loadTierLists()
            return (viewModel.state.firstWithin { it is TierListsUiState.Success } as TierListsUiState.Success).asPictures
        }

        assertTrue(picturesWith(emptyList()))
        assertEquals(false, picturesWith(listOf(fakeList(id = 1, title = "Mine"))))
    }

    @Test
    fun secondLoad_afterARenameOnTheRepository_showsTheNewTitle() = runBlocking {
        val repository = FakeTierRepository(initial = listOf(fakeList(id = 1, title = "Old title")))
        val viewModel = testTierListsViewModel(repository, TestCommunity(), FakeAppPreferences(), FakeAccountRepository(), NoBoardSync, NoPictureRestore, NoOwnerChange)

        viewModel.loadTierLists()
        viewModel.state.firstWithin { it is TierListsUiState.Success }

        repository.renameTierList(1, "New title")

        viewModel.loadTierLists()
        val state = viewModel.state.firstWithin {
            it is TierListsUiState.Success && it.lists.singleOrNull()?.title == "New title"
        } as TierListsUiState.Success

        assertEquals(listOf("New title"), state.lists.map { it.title })
    }

    @Test
    fun anotherIdentity_showsItsOwnBoards_withoutBeingAsked() = runBlocking {
        val repository = FakeTierRepository(initial = listOf(fakeList(id = 1, title = "Ann's films")))
        val owner = MovingOwner()
        val viewModel = testTierListsViewModel(repository, TestCommunity(), FakeAppPreferences(), FakeAccountRepository(), NoBoardSync, NoPictureRestore, owner)
        viewModel.loadTierLists()
        viewModel.state.firstWithin { it is TierListsUiState.Success }

        repository.renameTierList(1, "Bob's games")
        withTimeout(5_000) { owner.changes.subscriptionCount.first { it > 0 } }
        owner.changes.emit(Unit)

        viewModel.state.firstWithin {
            it is TierListsUiState.Success && it.lists.singleOrNull()?.title == "Bob's games"
        }
        Unit
    }

    // Seen on the site first: a fresh phone's first sync, started before the
    // sign-in settled, came back with nothing, and the run asked for meanwhile
    // was dropped, so the account's boards waited for some later edit.
    @Test
    fun aSyncAskedForDuringARun_runsOnceThatRunEnds() = runBlocking<Unit> {
        val accounts = FakeAccountRepository(Account.SignedIn(email = "a@example.com", photoUrl = null, uid = "uid-a"))
        val sync = HeldSync()
        val owner = MovingOwner()
        val repository = FakeTierRepository(initial = listOf(fakeList(id = 1, title = "Before")))
        val viewModel = testTierListsViewModel(repository, TestCommunity(), FakeAppPreferences(), accounts, sync, NoPictureRestore, owner)
        viewModel.loadTierLists()
        withTimeout(5_000) { sync.runs.first { it == 1 } }

        repository.renameTierList(1, "After")
        withTimeout(5_000) { owner.changes.subscriptionCount.first { it > 0 } }
        owner.changes.emit(Unit)
        viewModel.state.firstWithin { it is TierListsUiState.Success && it.lists.singleOrNull()?.title == "After" }
        // Behind the load that asked for a sync, on the same one thread.
        withContext(Dispatchers.Main) { }
        sync.release.complete(Unit)

        withTimeout(5_000) { sync.runs.first { it == 2 } }
    }

    @Test
    fun whatARunLeavesInTheDatabase_isShownWhenTheRunEnds() = runBlocking<Unit> {
        val accounts = FakeAccountRepository(Account.SignedIn(email = "a@example.com", photoUrl = null, uid = "uid-a"))
        val repository = FakeTierRepository(initial = listOf(fakeList(id = 1, title = "Before")))
        val sync = object : BoardSync {
            override suspend fun sync(): SyncReport {
                repository.renameTierList(1, "Came from the account")
                return SyncReport(signedIn = true)
            }
        }
        val viewModel = testTierListsViewModel(repository, TestCommunity(), FakeAppPreferences(), accounts, sync, NoPictureRestore, NoOwnerChange)

        viewModel.loadTierLists()

        viewModel.state.firstWithin {
            it is TierListsUiState.Success && it.lists.singleOrNull()?.title == "Came from the account"
        }
    }

    // A run ends with its last picture: on a new phone Your lists stood empty under the banner until then.
    @Test
    fun boardsThatCameDown_areShownWhileTheirPicturesStillCome() = runBlocking<Unit> {
        val accounts = FakeAccountRepository(Account.SignedIn(email = "a@example.com", photoUrl = null, uid = "uid-a"))
        val repository = FakeTierRepository(initial = listOf(fakeList(id = 1, title = "Before")))
        val sync = HeldSync()
        val restore = object : PictureRestore {
            override val restoring = MutableStateFlow(PictureRestore.Progress.Idle)
        }
        val viewModel = testTierListsViewModel(repository, TestCommunity(), FakeAppPreferences(), accounts, sync, restore, NoOwnerChange)
        viewModel.loadTierLists()
        withTimeout(5_000) { sync.runs.first { it == 1 } }

        repository.renameTierList(1, "Came from the account")
        restore.restoring.value = PictureRestore.Progress(done = 0, total = 40)

        viewModel.state.firstWithin {
            it is TierListsUiState.Success && it.lists.singleOrNull()?.title == "Came from the account" && it.restoringPictures.total == 40
        }
        sync.release.complete(Unit)
    }

    // A12: a run started by a returning connection changed the boards, and
    // the list kept showing what was there before until something else redrew it.
    @Test
    fun aRunNoScreenAskedFor_isShownWhenItEnds() = runBlocking<Unit> {
        val repository = FakeTierRepository(initial = listOf(fakeList(id = 1, title = "Before")))
        val finished = MutableSharedFlow<SyncReport>(extraBufferCapacity = 1)
        val sync = object : BoardSync {
            override suspend fun sync(): SyncReport = SyncReport(signedIn = false)
            override val finished: Flow<SyncReport> = finished
        }
        val viewModel = testTierListsViewModel(repository, TestCommunity(), FakeAppPreferences(), FakeAccountRepository(), sync, NoPictureRestore, NoOwnerChange)
        viewModel.loadTierLists()
        viewModel.state.firstWithin { it is TierListsUiState.Success && it.lists.singleOrNull()?.title == "Before" }

        repository.renameTierList(1, "Came from the account")
        finished.emit(SyncReport(signedIn = true, carried = 1))

        viewModel.state.firstWithin {
            it is TierListsUiState.Success && it.lists.singleOrNull()?.title == "Came from the account"
        }
    }

    @Test
    fun secondLoad_afterADeletionOnTheRepository_dropsTheDeletedList() = runBlocking {
        val repository = FakeTierRepository(
            initial = listOf(
                fakeList(id = 1, title = "Keeps existing"),
                fakeList(id = 2, title = "Gets deleted"),
            ),
        )
        val viewModel = testTierListsViewModel(repository, TestCommunity(), FakeAppPreferences(), FakeAccountRepository(), NoBoardSync, NoPictureRestore, NoOwnerChange)

        viewModel.loadTierLists()
        viewModel.state.firstWithin { it is TierListsUiState.Success }

        repository.deleteTierLists(listOf(2L))

        viewModel.loadTierLists()
        val state = viewModel.state.firstWithin {
            it is TierListsUiState.Success && it.lists.size == 1
        } as TierListsUiState.Success

        assertEquals(listOf(1L), state.lists.map { it.id })
    }

    @Test
    fun firstLoad_passesThroughLoadingState() = runBlocking {
        val repository = FakeTierRepository(initial = listOf(fakeList(id = 1, title = "Existing")))
        val viewModel = testTierListsViewModel(repository, TestCommunity(), FakeAppPreferences(), FakeAccountRepository(), NoBoardSync, NoPictureRestore, NoOwnerChange)

        val collected = recordStates(viewModel)

        viewModel.loadTierLists()
        collected.awaitUntil { it is TierListsUiState.Success }
        collected.job.cancel()

        assertEquals(listOf(TierListsUiState.Loading), collected.values.dropLast(1))
        assertTrue(collected.values.last() is TierListsUiState.Success)
    }

    @Test
    fun secondLoad_neverShowsLoading_andReplacesTheListInOneStep() = runBlocking {
        val repository = FakeTierRepository(initial = listOf(fakeList(id = 1, title = "Old title")))
        val viewModel = testTierListsViewModel(repository, TestCommunity(), FakeAppPreferences(), FakeAccountRepository(), NoBoardSync, NoPictureRestore, NoOwnerChange)

        viewModel.loadTierLists()
        viewModel.state.firstWithin { it is TierListsUiState.Success }

        repository.renameTierList(1, "New title")

        val collected = recordStates(viewModel)

        viewModel.loadTierLists()
        collected.awaitUntil {
            it is TierListsUiState.Success && it.lists.singleOrNull()?.title == "New title"
        }
        collected.job.cancel()

        assertEquals(2, collected.values.size)
        val before = collected.values[0] as TierListsUiState.Success
        val after = collected.values[1] as TierListsUiState.Success
        assertEquals("Old title", before.lists.single().title)
        assertEquals("New title", after.lists.single().title)
    }

    @Test
    fun search_filtersLists_caseInsensitiveAndAnywhereInTheName() = runBlocking {
        val repository = FakeTierRepository(
            initial = listOf(fakeList(id = 1, title = "Pizza in Lisbon"), fakeList(id = 2, title = "Sushi tour")),
        )
        val viewModel = testTierListsViewModel(repository, TestCommunity(), FakeAppPreferences(), FakeAccountRepository(), NoBoardSync, NoPictureRestore, NoOwnerChange)

        viewModel.loadTierLists()
        viewModel.state.firstWithin { it is TierListsUiState.Success }

        // On Main, where the screen calls them: from the test's own thread the
        // query raced a redraw already running there, which drew the old one.
        withContext(Dispatchers.Main) {
            viewModel.enterSearch()
            viewModel.updateSearchQuery("piz")
        }

        // The query shows at once and the boards follow it from another thread.
        val typed = viewModel.state.value as TierListsUiState.Success
        assertEquals(HomeMode.Searching("piz"), typed.mode)
        val state = viewModel.state.firstWithin {
            it is TierListsUiState.Success && it.lists.map { list -> list.title } == listOf("Pizza in Lisbon")
        } as TierListsUiState.Success

        assertEquals(HomeMode.Searching("piz"), state.mode)
        assertEquals(2, state.totalListCount)
    }

    @Test
    fun search_ignoresAccentsAndTurkishI_fromOneLetter() = runBlocking {
        val repository = FakeTierRepository(
            initial = listOf(fakeList(id = 1, title = "Pokémon"), fakeList(id = 2, title = "Kısa filmler"), fakeList(id = 3, title = "Sushi")),
        )
        val viewModel = testTierListsViewModel(repository, TestCommunity(), FakeAppPreferences(), FakeAccountRepository(), NoBoardSync, NoPictureRestore, NoOwnerChange)
        viewModel.loadTierLists()
        viewModel.state.firstWithin { it is TierListsUiState.Success }

        suspend fun search(query: String, finds: List<Long>) {
            withContext(Dispatchers.Main) { viewModel.updateSearchQuery(query) }
            viewModel.state.firstWithin {
                it is TierListsUiState.Success && it.mode == HomeMode.Searching(query) && it.lists.map { list -> list.id } == finds
            }
        }

        withContext(Dispatchers.Main) { viewModel.enterSearch() }
        search("pokemon", finds = listOf(1L))
        search("KISA", finds = listOf(2L))
        search("u", finds = listOf(3L))
    }

    @Test
    fun aBurstOfKeystrokes_endsOnTheBoardsTheLastOneAsksFor() = runBlocking {
        val repository = FakeTierRepository(
            initial = (1L..200L).map { id -> fakeList(id = id, title = if (id == 7L) "Sushi tour" else "Pizza $id") },
        )
        val viewModel = testTierListsViewModel(repository, TestCommunity(), FakeAppPreferences(), FakeAccountRepository(), NoBoardSync, NoPictureRestore, NoOwnerChange)
        viewModel.loadTierLists()
        viewModel.state.firstWithin { it is TierListsUiState.Success }

        withContext(Dispatchers.Main) {
            viewModel.enterSearch()
            listOf("p", "pi", "piz", "pizz", "s", "su").forEach(viewModel::updateSearchQuery)
        }
        val state = viewModel.state.firstWithin {
            it is TierListsUiState.Success && it.lists.map { list -> list.id } == listOf(7L)
        } as TierListsUiState.Success
        withContext(Dispatchers.Main) { yield() }

        assertEquals(HomeMode.Searching("su"), state.mode)
        assertEquals(listOf(7L), (viewModel.state.value as TierListsUiState.Success).lists.map { it.id })
    }

    @Test
    fun theSectionsTheBoardsAreFiledUnder_areOffered_andOneOfSomebodysOwnFilters() = runBlocking {
        val repository = FakeTierRepository(
            initial = listOf(
                fakeList(id = 1, title = "Ramen").copy(category = "street-food"),
                fakeList(id = 2, title = "Films").copy(category = "film_tv"),
                fakeList(id = 3, title = "Loose"),
                fakeList(id = 4, title = "Tacos").copy(category = "street-food"),
            ),
        )
        val viewModel = testTierListsViewModel(repository, TestCommunity(), FakeAppPreferences(), FakeAccountRepository(), NoBoardSync, NoPictureRestore, NoOwnerChange)

        viewModel.loadTierLists()
        val loaded = viewModel.state.firstWithin { it is TierListsUiState.Success } as TierListsUiState.Success
        assertEquals(listOf("film_tv", "street-food"), loaded.filedUnder)

        viewModel.applyBoardFilters(BoardFilters(category = "street-food"))
        val filtered = viewModel.state.firstWithin { (it as? TierListsUiState.Success)?.boardFilters?.any == true } as TierListsUiState.Success

        assertEquals(setOf(1L, 4L), filtered.lists.map { it.id }.toSet())
    }

    @Test
    fun exitSearch_returnsToBrowsingWithEveryListVisibleAgain() = runBlocking {
        val repository = FakeTierRepository(initial = listOf(fakeList(id = 1, title = "Pizza in Lisbon")))
        val viewModel = testTierListsViewModel(repository, TestCommunity(), FakeAppPreferences(), FakeAccountRepository(), NoBoardSync, NoPictureRestore, NoOwnerChange)

        viewModel.loadTierLists()
        viewModel.state.firstWithin { it is TierListsUiState.Success }

        withContext(Dispatchers.Main) {
            viewModel.enterSearch()
            viewModel.updateSearchQuery("nothing matches this")
            viewModel.exitSearch()
        }

        val state = viewModel.state.firstWithin {
            it is TierListsUiState.Success && it.mode == HomeMode.Browsing
        } as TierListsUiState.Success

        assertEquals(listOf(1L), state.lists.map { it.id })
    }

    @Test
    fun toggleSelection_deselectingTheLastId_returnsToBrowsingMode() = runBlocking {
        val repository = FakeTierRepository(initial = listOf(fakeList(id = 1, title = "Only list")))
        val viewModel = testTierListsViewModel(repository, TestCommunity(), FakeAppPreferences(), FakeAccountRepository(), NoBoardSync, NoPictureRestore, NoOwnerChange)

        viewModel.loadTierLists()
        viewModel.state.firstWithin { it is TierListsUiState.Success }

        withContext(Dispatchers.Main) { viewModel.enterSelection(1L) }
        val selecting = viewModel.state.firstWithin {
            it is TierListsUiState.Success && it.mode is HomeMode.Selecting
        } as TierListsUiState.Success
        assertEquals(HomeMode.Selecting(setOf(1L)), selecting.mode)

        withContext(Dispatchers.Main) { viewModel.toggleSelection(1L) }
        val afterDeselect = viewModel.state.firstWithin {
            it is TierListsUiState.Success
        } as TierListsUiState.Success
        assertEquals(HomeMode.Browsing, afterDeselect.mode)
    }

    @Test
    fun theSelectionsStar_starsTheTickedLists_thenUnstarsThemWhenAllAreStarred() = runBlocking {
        val repository = FakeTierRepository(
            initial = listOf(fakeList(id = 1, title = "One").copy(favouritedAt = 5L), fakeList(id = 2, title = "Two"), fakeList(id = 3, title = "Three")),
        )
        val viewModel = testTierListsViewModel(repository, TestCommunity(), FakeAppPreferences(), FakeAccountRepository(), NoBoardSync, NoPictureRestore, NoOwnerChange)
        viewModel.loadTierLists()
        viewModel.state.firstWithin { it is TierListsUiState.Success }

        withContext(Dispatchers.Main) {
            viewModel.enterSelection(1L)
            viewModel.toggleSelection(2L)
            viewModel.favouriteSelected(setOf(1L, 2L))
        }
        val starred = viewModel.state.firstWithin { state ->
            state is TierListsUiState.Success && (state.favourites + state.lists).count { it.favouritedAt != null } == 2
        } as TierListsUiState.Success
        assertEquals(HomeMode.Browsing, starred.mode)
        assertEquals(listOf(2L), repository.favourited.map { it.first })

        withContext(Dispatchers.Main) { viewModel.favouriteSelected(setOf(1L, 2L)) }
        viewModel.state.firstWithin { state ->
            state is TierListsUiState.Success && (state.favourites + state.lists).none { it.favouritedAt != null }
        }
        assertEquals(listOf(2L, 1L, 2L), repository.favourited.map { it.first })
        assertEquals(listOf(null, null), repository.favourited.drop(1).map { it.second })
    }

    @Test
    fun deleteTierLists_removesThemAndExitsSelection_thenRestoreBringsThemBack() = runBlocking {
        val repository = FakeTierRepository(
            initial = listOf(fakeList(id = 1, title = "Keeps existing"), fakeList(id = 2, title = "Gets deleted")),
        )
        val viewModel = testTierListsViewModel(repository, TestCommunity(), FakeAppPreferences(), FakeAccountRepository(), NoBoardSync, NoPictureRestore, NoOwnerChange)

        viewModel.loadTierLists()
        viewModel.state.firstWithin { it is TierListsUiState.Success }

        withContext(Dispatchers.Main) { viewModel.enterSelection(2L) }
        viewModel.deleteTierLists(listOf(2L))

        val afterDelete = viewModel.state.firstWithin {
            it is TierListsUiState.Success && it.lists.size == 1
        } as TierListsUiState.Success
        assertEquals(listOf(1L), afterDelete.lists.map { it.id })
        assertEquals(HomeMode.Browsing, afterDelete.mode)

        viewModel.restoreTierLists(listOf(2L))
        val afterRestore = viewModel.state.firstWithin {
            it is TierListsUiState.Success && it.lists.size == 2
        } as TierListsUiState.Success
        assertEquals(listOf(1L, 2L), afterRestore.lists.map { it.id }.sorted())
    }

    // A snapshot that outlives the list it came from is one its owner believes
    // they deleted.
    @Test
    fun deletingAPublishedList_takesItOutOfTheCommunityFirst() = runBlocking {
        val repository = FakeTierRepository(
            initial = listOf(fakeList(id = 1, title = "Films", publishedId = "published-1")),
        )
        val community = TestCommunity()
        val viewModel = testTierListsViewModel(repository, community, FakeAppPreferences(), FakeAccountRepository(), NoBoardSync, NoPictureRestore, NoOwnerChange)
        viewModel.loadTierLists()
        viewModel.state.firstWithin { it is TierListsUiState.Success }

        viewModel.deleteTierLists(listOf(1L))
        viewModel.state.firstWithin { it is TierListsUiState.Success && it.lists.isEmpty() }

        assertEquals(listOf("published-1"), community.takenDown)
    }

    // Codex AD04 (A03): a first publish landing while Delete waits for it is what comes down, not nothing.
    @Test
    fun deleteDuringFirstPublishWithdrawsNewId() = runBlocking {
        val repository = FakeTierRepository(initial = listOf(fakeList(id = 1, title = "Films"), fakeList(id = 2, title = "Games")))
        val community = TestCommunity()
        val carrier = StoppingCarrier { id ->
            if (id == 1L) repository.setPublished(1L, "p-new", "sent")
            true
        }
        val viewModel = testTierListsViewModel(
            repository, community, FakeAppPreferences(), FakeAccountRepository(), NoBoardSync, NoPictureRestore, NoOwnerChange, carrier = carrier,
        )
        viewModel.loadTierLists()
        viewModel.state.firstWithin { it is TierListsUiState.Success }

        viewModel.deleteTierLists(listOf(1L, 2L))
        viewModel.state.firstWithin { it is TierListsUiState.Success && it.lists.isEmpty() }

        assertEquals(listOf(1L, 2L), carrier.stopped)
        assertEquals(listOf("p-new"), community.takenDown)
    }

    @Test
    fun aFirstPublishWithNoAnswer_thatCannotBeLookedFor_keepsTheList() = runBlocking {
        val repository = FakeTierRepository(initial = listOf(fakeList(id = 1, title = "Films").copy(uid = "board-1")))
        val community = TestCommunity(myPublished = Result.failure(java.io.IOException("offline")))
        val viewModel = testTierListsViewModel(
            repository, community, FakeAppPreferences(), FakeAccountRepository(), NoBoardSync, NoPictureRestore, NoOwnerChange,
            carrier = StoppingCarrier { false },
        )
        viewModel.loadTierLists()
        viewModel.state.firstWithin { it is TierListsUiState.Success }

        val said = async { viewModel.userMessages.first() }
        viewModel.deleteTierLists(listOf(1L))

        assertEquals(UserMessage.PublishedListStillPublic, withTimeout(5_000) { said.await() })
        assertTrue(community.takenDown.isEmpty())
        assertEquals(listOf(1L), (viewModel.state.value as TierListsUiState.Success).lists.map { it.id })
    }

    // Deleting a list that stays visible to everyone is worse than a delete
    // that did not happen, so the list is kept and the reason is said out loud.
    @Test
    fun whenTheCommunityCopyWillNotComeDown_theListIsKept() = runBlocking {
        val repository = FakeTierRepository(
            initial = listOf(fakeList(id = 1, title = "Films", publishedId = "published-1")),
        )
        val community = TestCommunity(unpublishResult = Result.failure(IllegalStateException()))
        val viewModel = testTierListsViewModel(repository, community, FakeAppPreferences(), FakeAccountRepository(), NoBoardSync, NoPictureRestore, NoOwnerChange)
        viewModel.loadTierLists()
        viewModel.state.firstWithin { it is TierListsUiState.Success }

        val message = async { viewModel.userMessages.first() }
        viewModel.deleteTierLists(listOf(1L))

        assertEquals(UserMessage.PublishedListStillPublic, message.await())
        val state = viewModel.state.firstWithin { it is TierListsUiState.Success } as TierListsUiState.Success
        assertEquals(listOf(1L), state.lists.map { it.id })
    }

    // The proxy refuses anyone but the author, so asking would only keep the list forever.
    @Test
    fun deletingAListAnotherAccountPublished_leavesItsCopyToThem() = runBlocking {
        val repository = FakeTierRepository(
            initial = listOf(fakeList(id = 1, title = "Films", publishedId = "published-1")),
        )
        val community = TestCommunity(unpublishResult = Result.failure(IllegalStateException("403")))
        val preferences = FakeAppPreferences().apply { setPublishedOwners(mapOf("published-1" to "uid-a")) }
        val accounts = FakeAccountRepository(Account.SignedIn(email = "b@example.com", photoUrl = null, uid = "uid-b"))
        val viewModel = testTierListsViewModel(repository, community, preferences, accounts, NoBoardSync, NoPictureRestore, NoOwnerChange)
        viewModel.loadTierLists()
        viewModel.state.firstWithin { it is TierListsUiState.Success }

        viewModel.deleteTierLists(listOf(1L))
        viewModel.state.firstWithin { it is TierListsUiState.Success && it.lists.isEmpty() }

        assertTrue(community.takenDown.isEmpty())
    }

    @Test
    fun someoneElsesListsBegunHere_standAboveOnesOwn_theSignedInOnesOnly_withTheirGame() = runBlocking {
        val repository = FakeTierRepository(initial = listOf(fakeList(id = 1, title = "Mine")))
        val accounts = FakeAccountRepository(Account.SignedIn(email = "ann@example.com", photoUrl = null, uid = "uid-ann"))
        val ann = (accounts.current() as Account.SignedIn).recordKey
        val drafts = object : RankingDrafts {
            override suspend fun read(listId: String, owner: String?): RankingDraft? = null
            override suspend fun keep(listId: String, draft: RankingDraft, owner: String?) = Unit
            override suspend fun started(owner: String?): List<StartedRanking> = if (owner == ann) {
                listOf(StartedRanking("films", "Every A24 film", version = 7, placed = 4, total = 22, keptAt = 2, section = "film_tv"), StartedRanking("games", "PS2 era", version = 3, placed = 1, total = 9, keptAt = 1))
            } else {
                emptyList()
            }
        }
        val games = FakeSavedGames().apply { games[PlayRequest.someoneElsesKey("films", 7)] = savedGame() }
        val viewModel = testTierListsViewModel(repository, TestCommunity(), FakeAppPreferences(), accounts, NoBoardSync, NoPictureRestore, NoOwnerChange, drafts, games)

        viewModel.loadTierLists()
        val state = viewModel.state.firstWithin { it is TierListsUiState.Success } as TierListsUiState.Success

        assertEquals(
            listOf(StartedList("films", "Every A24 film", 4, 22, gameSaved = true, section = "film_tv"), StartedList("games", "PS2 era", 1, 9, gameSaved = false)),
            state.started,
        )
    }

    @Test
    fun discardingABegunList_sendsItsCardsBackAndLetsItsGameGo_andUndoBringsBothBack() = runBlocking {
        val repository = FakeTierRepository(initial = listOf(fakeList(id = 1, title = "Mine")))
        val accounts = FakeAccountRepository(Account.SignedIn(email = "ann@example.com", photoUrl = null, uid = "uid-ann"))
        val begun = RankingDraft(version = 7, rows = listOf(listOf(0, 1), listOf(2)), pool = listOf(3), title = "Every A24 film")
        val drafts = object : RankingDrafts {
            var kept = begun
            override suspend fun read(listId: String, owner: String?): RankingDraft? = kept.takeIf { listId == "films" }
            override suspend fun keep(listId: String, draft: RankingDraft, owner: String?) {
                kept = draft
            }
            override suspend fun started(owner: String?): List<StartedRanking> =
                listOf(StartedRanking("films", kept.title, kept.version, kept.placed, kept.total, keptAt = 1)).filter { it.placed > 0 }
        }
        val key = PlayRequest.someoneElsesKey("films", 7)
        val games = FakeSavedGames().apply { this.games[key] = savedGame() }
        val viewModel = testTierListsViewModel(repository, TestCommunity(), FakeAppPreferences(), accounts, NoBoardSync, NoPictureRestore, NoOwnerChange, drafts, games)
        viewModel.loadTierLists()
        viewModel.state.firstWithin { it is TierListsUiState.Success && it.started.size == 1 }

        viewModel.discardStarted("films")
        viewModel.state.firstWithin { it is TierListsUiState.Success && it.started.isEmpty() }
        withTimeout(5_000) { while (drafts.kept.placed > 0 || key in games.keys()) delay(10) }
        assertEquals(listOf(emptyList<Int>(), emptyList()), drafts.kept.rows)
        assertEquals(listOf(0, 1, 2, 3), drafts.kept.pool)
        assertTrue(key !in games.keys())

        // A second discard of what is already in the deck must not take Undo's copy.
        viewModel.discardStarted("films")
        viewModel.undoDiscardStarted()
        viewModel.state.firstWithin { it is TierListsUiState.Success && it.started.size == 1 }
        withTimeout(5_000) { while (key !in games.keys()) delay(10) }
        assertEquals(begun, drafts.kept)
        assertTrue(key in games.keys())
    }

    @Test
    fun aListReplacedFromAnotherDevice_isShownAsItIsNow_andSaidOnce() = runBlocking {
        val repository = FakeTierRepository(initial = listOf(fakeList(id = 1, title = "Mine")))
        var begun = listOf(StartedRanking("films", "Every A24 film", version = 7, placed = 4, total = 22, keptAt = 2))
        val drafts = object : RankingDrafts {
            override suspend fun read(listId: String, owner: String?): RankingDraft? = null
            override suspend fun keep(listId: String, draft: RankingDraft, owner: String?) = Unit
            override suspend fun started(owner: String?): List<StartedRanking> = begun
        }
        val sync = object : StartedSync {
            var requests = 0
            val rounds = MutableSharedFlow<StartedSyncOutcome>()
            override suspend fun sync() = StartedSyncOutcome()
            override fun request() {
                requests++
            }
            override val synced: Flow<StartedSyncOutcome> = rounds
        }
        val viewModel = testTierListsViewModel(
            repository, TestCommunity(), FakeAppPreferences(), FakeAccountRepository(), NoBoardSync, NoPictureRestore, NoOwnerChange,
            drafts, FakeSavedGames(), sync,
        )
        viewModel.loadTierLists()
        viewModel.state.firstWithin { it is TierListsUiState.Success && it.started.single().placed == 4 }
        // Asked for after the lists are shown, so not necessarily yet when they are.
        withTimeout(5_000) { while (sync.requests == 0) delay(10) }
        assertEquals(1, sync.requests)
        val told = async { viewModel.updatedElsewhere.first() }

        begun = listOf(begun.single().copy(placed = 9))
        sync.rounds.emit(StartedSyncOutcome(changed = true, replaced = 1))

        viewModel.state.firstWithin { it is TierListsUiState.Success && it.started.single().placed == 9 }
        withTimeout(5_000) { told.await() }
    }

    @Test
    fun freshSignedInBoard_thenSecondBoard() = runBlocking<Unit> {
        val accounts = FakeAccountRepository(Account.SignedIn(email = "qa@example.test", photoUrl = null, uid = "qa-fresh"))
        val viewModel = testTierListsViewModel(FakeTierRepository(initial = emptyList()), TestCommunity(), FakeAppPreferences(), accounts, NoBoardSync, NoPictureRestore, NoOwnerChange)
        viewModel.loadTierLists()
        viewModel.state.firstWithin { it is TierListsUiState.Success }
        suspend fun create(title: String): Boolean {
            val opened = CompletableDeferred<Boolean>()
            viewModel.createTierList(title, emptyList(), { id -> opened.complete(viewModel.isFirstBoard(id)) })
            return withTimeout(5_000) { opened.await() }
        }
        assertTrue(create("First"))
        assertEquals(false, create("Second"))
    }

    private fun savedGame() = SavedGame(spec = GameSpec(GameKind.Hill, count = 2, seed = 1), ids = listOf(1L, 2L), history = emptyList(), round = 0, startedAt = 0)

    private fun fakeList(id: Long, title: String, publishedId: String? = null, editedAt: Long? = null): TierList =
        TierList(id = id, title = title, tiers = emptyList(), publishedId = publishedId, editedAt = editedAt)

    private class RecordedStates(val values: MutableList<TierListsUiState>, val job: Job) {
        suspend fun awaitUntil(predicate: (TierListsUiState) -> Boolean) {
            withTimeout(5_000) {
                while (values.none(predicate)) {
                    yield()
                }
            }
        }
    }

    private suspend fun CoroutineScope.recordStates(viewModel: TierListsViewModel): RecordedStates {
        val values = mutableListOf<TierListsUiState>()
        val subscribed = CompletableDeferred<Unit>()
        val job = launch {
            viewModel.state.collect {
                values.add(it)
                subscribed.complete(Unit)
            }
        }
        subscribed.await()
        return RecordedStates(values, job)
    }
}

internal class FakeTierRepository(initial: List<TierList>) : TierRepository {
    val favourited = mutableListOf<Pair<Long, Long?>>()

    override suspend fun createFromTemplate(
        title: String,
        authorName: String,
        tiers: List<Tier>,
        items: List<TierItem>,
        takenFrom: String?,
    ): Long = 0

    override suspend fun setRankingOf(id: Long, listId: String?) = Unit

    override suspend fun setPublished(id: Long, publishedId: String?, fingerprint: String?) {
        lists[id]?.let { lists[id] = it.copy(publishedId = publishedId) }
    }

    override suspend fun publishedStanding(): PublishedStanding = PublishedStanding()

    override suspend fun boardPublishedAs(publishedId: String): TierList? = null

    override suspend fun setFavouritedAt(id: Long, at: Long?) {
        favourited += id to at
        lists[id]?.let { lists[id] = it.copy(favouritedAt = at) }
    }

    override suspend fun setCategory(id: Long, category: String?) {
        lists[id]?.let { lists[id] = it.copy(category = category) }
    }

    override suspend fun setAnonymous(id: Long, anonymous: Boolean) = Unit
    override suspend fun setPlay(id: Long, play: String?) = Unit

    override suspend fun setCover(id: Long, pictures: List<String>) = Unit
    override suspend fun setCoverFocus(id: Long, focus: CoverFocus?) = Unit
    override suspend fun setTopic(id: Long, topicId: String?, topicName: String?, newTopicName: String?) = Unit

    private val lists = initial.associateBy { it.id }.toMutableMap()
    private val trashed = mutableMapOf<Long, TierList>()
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0L) + 1
    var getByIdCalls = 0
        private set

    override suspend fun getTierListById(id: Long): TierList? {
        getByIdCalls++
        return lists[id]
    }

    override suspend fun getAllTierLists(): List<TierList> = lists.values.sortedBy { it.id }

    override suspend fun createTierList(title: String, captions: List<String>): Long {
        val id = nextId++
        lists[id] = TierList(id = id, title = title, tiers = emptyList())
        return id
    }

    override suspend fun renameTierList(id: Long, title: String) {
        lists[id]?.let { lists[id] = it.copy(title = title) }
    }

    override suspend fun deleteTierLists(ids: List<Long>) {
        ids.forEach { id -> lists.remove(id)?.let { trashed[id] = it } }
    }

    override suspend fun restoreTierLists(ids: List<Long>) {
        ids.forEach { id -> trashed.remove(id)?.let { lists[id] = it } }
    }

    override suspend fun setTierListDisplayMode(id: Long, displayMode: TierListDisplayMode) = unsupported()
    override suspend fun addItemToPool(
        tierListId: Long,
        title: String,
        imageUrl: String?,
        source: TierItemSource,
    ): Long = unsupported()
    override suspend fun addItemsToPool(tierListId: Long, items: List<PoolItemDraft>) = unsupported()
    override suspend fun attachImageToItem(itemId: Long, sourceUri: String) = unsupported()
    override suspend fun moveItem(itemId: Long, toTierId: Long, toPosition: Int) = unsupported()
    override suspend fun addTier(
        tierListId: Long,
        label: String,
        caption: String?,
        colorLight: String,
        colorDark: String,
    ): Long = unsupported()

    override suspend fun renameTier(id: Long, label: String, caption: String?) = unsupported()
    override suspend fun updateTierColors(id: Long, colorLight: String, colorDark: String) = unsupported()
    override suspend fun deleteTierToPool(id: Long) = unsupported()
    override suspend fun restoreTier(
        tierListId: Long,
        label: String,
        caption: String?,
        colorLight: String,
        colorDark: String,
        position: Int,
        itemIds: List<Long>,
    ) = unsupported()
    override suspend fun reorderTiers(orderedTierIds: List<Long>) = unsupported()
    override suspend fun deleteTierItem(id: Long): RemovedTierItem? = unsupported()
    override suspend fun restoreTierItem(removed: RemovedTierItem) = unsupported()
    override suspend fun forgetRemovedTierItem(removed: RemovedTierItem) = unsupported()
    override suspend fun deleteTierListPermanently(id: Long) = unsupported()
    override suspend fun deleteTierItemPermanently(id: Long) = unsupported()
    override suspend fun emptyTrash(keepingListIds: Set<Long>) = unsupported()
    override suspend fun getTrashEntries(): List<TrashEntry> = unsupported()

    private fun unsupported(): Nothing =
        throw UnsupportedOperationException("Not used by TierListsViewModel")
}

private class TestCommunity(
    private val unpublishResult: Result<Unit> = Result.success(Unit),
    private val myPublished: Result<List<PublishedListSummary>> = Result.success(emptyList()),
) : FakeCommunityRepository() {
    val takenDown = mutableListOf<String>()
    override suspend fun myPublished(): Result<List<PublishedListSummary>> = myPublished
    override suspend fun unpublish(publishedId: String): Result<Unit> {
        takenDown += publishedId
        return unpublishResult
    }
}

/** A publish on its way for each board Delete stops: [onStop] is how it ended, true when it was answered. */
private class StoppingCarrier(private val onStop: suspend (Long) -> Boolean) : PublishCarrier {
    val stopped = mutableListOf<Long>()
    override val going = MutableStateFlow(emptyMap<Long, Carrying>())
    override val ended = MutableSharedFlow<Carried>()
    override fun send(request: CarryRequest) = Unit
    override suspend fun stop(boardId: Long): Boolean {
        stopped += boardId
        return onStop(boardId)
    }
}

/** A guest has nowhere to sync to, so every case here would report the same thing. */
internal object NoBoardSync : BoardSync {
    override suspend fun sync(): SyncReport = SyncReport(signedIn = false)
}

/** The first run waits for [release]; every later one ends at once. */
private class HeldSync : BoardSync {
    val runs = MutableStateFlow(0)
    val release = CompletableDeferred<Unit>()

    override suspend fun sync(): SyncReport {
        runs.value += 1
        if (runs.value == 1) release.await()
        return SyncReport(signedIn = true)
    }
}

/** The same identity throughout, so the boards on screen are always the same library's. */
internal object NoOwnerChange : BoardOwner {
    override val changes: Flow<Unit> = emptyFlow()
}

private class MovingOwner : BoardOwner {
    override val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
}

/** Nothing is arriving on this phone, which is what the list screen sees almost always. */
internal object NoPictureRestore : PictureRestore {
    override val restoring = MutableStateFlow(PictureRestore.Progress.Idle)
}
