package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.core.settings.ReviewMoments
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.core.testing.onMain
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.FakeOpenedLists
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.model.Ranking
import com.artiuillab.tieryourlife.feature.community.domain.model.RankingRefusal
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportReason
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportSubject
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportsToday
import com.artiuillab.tieryourlife.feature.community.domain.model.TargetIsStaff
import com.artiuillab.tieryourlife.feature.community.domain.model.TooManyFollowed
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowAfterSignIn
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowRefusal
import com.artiuillab.tieryourlife.feature.tier.domain.RecordingTierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.model.ListCategory
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft
import com.artiuillab.tieryourlife.feature.tier.domain.model.RankingChoice
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TrashEntry
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CommunityListViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val made = mutableListOf<CommunityListViewModel>()

    /** Each view model's coroutines end with its test, the account's watch among them. */
    @After
    fun clear() {
        made.forEach { it.viewModelScope.cancel() }
    }

    // "Try a ready list" (PARITY 4.9): a list whose author's ranking is known still opens on Mine, to be ranked.
    @Test
    fun aReadyList_opensOnMine_whereOthersOpenOnTheirs() = onMain {
        val community = { TestCommunity(arrangement = listOf(0, 1)) }

        val plain = viewModel(community = community())
        val tried = viewModel(community = community(), handle = SavedStateHandle(mapOf("publishedId" to "abc", "rankFirst" to true)))

        assertEquals(Showing.Theirs, (plain.state.firstWithin { it is CommunityListUiState.Success } as CommunityListUiState.Success).showing)
        assertEquals(Showing.Mine, (tried.state.firstWithin { it is CommunityListUiState.Success } as CommunityListUiState.Success).showing)
    }

    @Test
    fun opening_putsTheAuthorsCardsInThePool_andLeavesEveryTierEmpty() = onMain {
        val viewModel = viewModel()

        val state = viewModel.state.firstWithin { it is CommunityListUiState.Success } as CommunityListUiState.Success

        assertEquals("Olena M.", state.authorName)
        assertEquals(2, state.list.tiers.first { it.isPool }.items.size)
        assertTrue(state.list.tiers.filterNot { it.isPool }.all { it.items.isEmpty() })
    }

    // Ranking someone else's list writes nothing: backing out has to cost the
    // reader only the arrangement they were told was unsaved.
    @Test
    fun ranking_changesNothingInTheDatabase() = onMain {
        val tiers = RecordingTierRepository()
        val viewModel = viewModel(tiers = tiers)
        val loaded = viewModel.state.firstWithin { it is CommunityListUiState.Success } as CommunityListUiState.Success
        viewModel.show(Showing.Mine)
        val poolItem = loaded.mine.tiers.first { it.isPool }.items.first()
        val target = loaded.mine.tiers.first { !it.isPool }

        viewModel.moveItem(poolItem.id, target.id, 0)
        val ranked = viewModel.state.firstWithin {
            (it as? CommunityListUiState.Success)?.arranged == true
        } as CommunityListUiState.Success

        assertEquals(1, ranked.mine.tiers.first { it.id == target.id }.items.size)
        assertTrue(tiers.templates.isEmpty())
    }

    // A template, every card left in the pool: no empty half to switch to, nothing to choose on saving.
    @Test
    fun aListWhoseAuthorPlacedNothing_opensOnMine_withOneHalf() = onMain {
        val community = TestCommunity(arrangement = listOf(null, null), summary = { it.copy(authorUid = "", authorName = "", anonymous = true) })
        val viewModel = viewModel(community = community)

        val state = viewModel.state.firstWithin { it is CommunityListUiState.Success } as CommunityListUiState.Success

        assertEquals(Showing.Mine, state.showing)
        assertFalse(state.knowsTheirs)
        assertFalse(state.twoHalves)
    }

    @Test
    fun aReadersRankingChosenOnATemplate_isTheOtherHalf_untilTheAuthorsEmptyOneIsChosenBack() = onMain {
        val kyle = Ranking("r1", "Kyle H.", null, arrangement = listOf(1, 0), tierLabels = listOf("Top", "Next"), updatedAtMillis = 0)
        val viewModel = viewModel(community = TestCommunity(rankings = listOf(kyle), arrangement = listOf(null, null)))
        viewModel.state.firstWithin { it is CommunityListUiState.Success }
        viewModel.rankings.load()
        viewModel.state.firstWithin { (it as? CommunityListUiState.Success)?.rankings?.isNotEmpty() == true }

        viewModel.rankings.choose(kyle)
        val chosen = viewModel.state.value as CommunityListUiState.Success
        viewModel.rankings.choose(null)
        val back = viewModel.state.value as CommunityListUiState.Success

        assertTrue(chosen.twoHalves)
        assertEquals(Showing.Theirs, chosen.showing)
        assertFalse(back.twoHalves)
        assertEquals(Showing.Mine, back.showing)
    }

    @Test
    fun onMyOwnList_aMoveChangesNothing() = onMain {
        val viewModel = viewModel(community = TestCommunity(arrangement = listOf(0, null), summary = { it.copy(mine = true) }))
        val loaded = viewModel.state.firstWithin { it is CommunityListUiState.Success } as CommunityListUiState.Success

        viewModel.moveItem(itemId = 1, toTierId = 1, toPosition = 0)

        assertEquals(loaded.copy(ownBoardLookedUp = true), viewModel.state.firstWithin { (it as? CommunityListUiState.Success)?.ownBoardLookedUp == true })
    }

    @Test
    fun draggingWhileYourOwnIsShown_movesTheCardAndLeavesTheirsAlone() = onMain {
        val viewModel = viewModel()
        val loaded = viewModel.state.firstWithin { it is CommunityListUiState.Success } as CommunityListUiState.Success
        viewModel.show(Showing.Mine)
        val poolItem = loaded.mine.tiers.first { it.isPool }.items.first()
        val target = loaded.mine.tiers.first { !it.isPool }

        viewModel.moveItem(poolItem.id, target.id, 0)

        val after = viewModel.state.firstWithin {
            (it as? CommunityListUiState.Success)?.arranged == true
        } as CommunityListUiState.Success
        assertEquals(1, after.mine.tiers.first { it.id == target.id }.items.size)
        assertEquals(loaded.list.tiers.map { tier -> tier.items.size }, after.list.tiers.map { it.items.size })
    }

    @Test
    fun aGamesResult_becomesMine_onScreen_andStillUnsaved() = onMain {
        val viewModel = viewModel()
        val loaded = viewModel.state.firstWithin { it is CommunityListUiState.Success } as CommunityListUiState.Success
        val played = loaded.mine.copy(
            tiers = loaded.mine.tiers.map { tier ->
                when {
                    tier.isPool -> tier.copy(items = emptyList())
                    tier.id == 0L -> tier.copy(items = published.items)
                    else -> tier
                }
            },
        )

        viewModel.putInMine(played)

        val after = viewModel.state.value as CommunityListUiState.Success
        assertEquals(played, after.mine)
        assertEquals(Showing.Mine, after.showing)
        assertTrue(after.arranged)
        assertEquals(loaded.list, after.list)
        assertEquals(null, after.savedId)
    }

    // A24: the undo of a result put in Mine left Mine on screen and marked as arranged.
    @Test
    fun undoingAGamesResult_putsBackWhatWasOnScreen() = onMain {
        val viewModel = viewModel()
        val loaded = viewModel.state.firstWithin { it is CommunityListUiState.Success } as CommunityListUiState.Success
        val played = loaded.mine.copy(
            tiers = loaded.mine.tiers.map { tier ->
                when {
                    tier.isPool -> tier.copy(items = emptyList())
                    tier.id == 0L -> tier.copy(items = published.items)
                    else -> tier
                }
            },
        )
        viewModel.putInMine(played)

        viewModel.putInMine(loaded.mine, undone = true)

        val after = viewModel.state.value as CommunityListUiState.Success
        assertEquals(loaded.mine, after.mine)
        assertEquals(loaded.showing, after.showing)
        assertEquals(loaded.arranged, after.arranged)
    }

    // Keeping a list the way its author ranked it is a reason to save it, not
    // a mistake to correct.
    @Test
    fun savingOnAuthor_keepsTheAuthorsArrangement() = onMain {
        val tiers = RecordingTierRepository()
        val viewModel = viewModel(tiers = tiers)
        viewModel.state.firstWithin { it is CommunityListUiState.Success }
        viewModel.show(Showing.Theirs)

        viewModel.saveToMyLists()

        val theirs = viewModel.state.firstWithin { it.saved() } as CommunityListUiState.Success
        val template = tiers.templates.single()
        assertEquals(
            theirs.list.tiers.filterNot { it.isPool }.map { it.items.size },
            template.tiers.map { tier -> tier.items.size },
        )
        // Only what was left unranked goes to the pool. Every card used to,
        // which is how a saved copy came out with its tiers empty.
        assertEquals(theirs.list.tiers.first { it.isPool }.items.map { it.title }, template.items.map { it.title })
    }

    // Save my list before placing anything: the reader's own version, every card still to place.
    @Test
    fun savingOnMine_keepsTheReadersOwnVersion() = onMain {
        val tiers = RecordingTierRepository()
        val viewModel = viewModel(tiers = tiers)
        viewModel.state.firstWithin { it is CommunityListUiState.Success }
        viewModel.show(Showing.Mine)

        viewModel.saveToMyLists()

        viewModel.state.firstWithin { it.saved() }
        val template = tiers.templates.single()
        assertTrue(template.tiers.all { it.items.isEmpty() })
        assertEquals(2, template.items.size)
    }

    @Test
    fun saving_copiesTheListUnderTheReadersOwnRoof_withTheAuthorAttached() = onMain {
        val tiers = RecordingTierRepository()
        val viewModel = viewModel(tiers = tiers)
        viewModel.state.firstWithin { it is CommunityListUiState.Success }

        viewModel.saveToMyLists()
        val saved = viewModel.state.firstWithin { it.saved() } as CommunityListUiState.Success

        assertEquals(7L, saved.savedId)
        val template = tiers.templates.single()
        assertEquals("Every A24 film", template.title)
        assertEquals("Olena M.", template.authorName)
        val cards = template.tiers.flatMap { it.items } + template.items
        assertEquals(2, cards.size)
        assertEquals(2, template.tiers.size)
        assertEquals(setOf(null, "© Jane Doe, CC BY"), cards.map { it.credit }.toSet())
    }

    @Test
    fun aListThatCannotBeOpened_saysSoRatherThanShowingAnEmptyBoard() = onMain {
        val viewModel = viewModel(community = FailingCommunityRepository())

        val state = viewModel.state.firstWithin { it is CommunityListUiState.Error }

        assertEquals(CommunityListUiState.Error, state)
    }

    @Test
    fun whatTheCardShowed_isReadyBeforeTheListIs() {
        val viewModel = viewModel(
            handle = SavedStateHandle(
                mapOf(
                    "publishedId" to "abc",
                    "title" to "Every A24 film",
                    "authorName" to "Olena M.",
                    "itemCount" to 2,
                    "tierColors" to "#B03A32,#C06A25",
                ),
            ),
        )

        assertEquals(
            ListPreview(title = "Every A24 film", authorName = "Olena M.", itemCount = 2, tierColors = listOf("#B03A32", "#C06A25")),
            viewModel.preview,
        )
    }

    @Test
    fun aListOpenedByIdAlone_hasNothingToDrawAhead() {
        assertEquals(null, viewModel().preview)
    }

    // A reader's placing is the same cards under their own words; saving it keeps it, and the copy knows where it came from.
    @Test
    fun choosingAReadersRanking_showsTheirPlacing_andSavingTheirsKeepsIt() = onMain {
        val olena = Ranking("r1", "Kyle H.", null, arrangement = listOf(1, 0), tierLabels = listOf("Top", "Next"), updatedAtMillis = 0)
        val tiers = RecordingTierRepository()
        val viewModel = viewModel(community = TestCommunity(rankings = listOf(olena)), tiers = tiers)
        viewModel.state.firstWithin { it is CommunityListUiState.Success }

        viewModel.rankings.load()
        viewModel.state.firstWithin { (it as? CommunityListUiState.Success)?.rankings?.isNotEmpty() == true }
        viewModel.rankings.choose(olena)
        val shown = (viewModel.state.value as CommunityListUiState.Success).shown

        assertEquals(listOf("Top", "Next"), shown.tiers.filterNot { it.isPool }.map { it.label })
        assertEquals(listOf("Moonlight"), shown.tiers[0].items.map { it.title })
        assertEquals(listOf("Hereditary"), shown.tiers[1].items.map { it.title })

        viewModel.saveToMyLists()
        viewModel.state.firstWithin { it.saved() }
        val kept = tiers.templates.single()
        assertEquals("abc", kept.takenFrom)
        assertEquals(listOf("Top", "Next"), kept.tiers.map { it.label })
    }

    @Test
    fun withdrawingMyRanking_takesItOutAtOnce_andPutsItBackIfRefused() = onMain {
        val mine = Ranking("me", "Me", null, arrangement = listOf(0, 0), tierLabels = emptyList(), updatedAtMillis = 0, mine = true)
        val community = TestCommunity(rankings = listOf(mine), refusesWithdrawal = true)
        val viewModel = viewModel(community = community)
        viewModel.state.firstWithin { it is CommunityListUiState.Success }
        viewModel.rankings.load()
        viewModel.state.firstWithin { (it as? CommunityListUiState.Success)?.rankings?.isNotEmpty() == true }
        viewModel.rankings.choose(mine)

        viewModel.rankings.withdrawMine()
        val gone = viewModel.state.value as CommunityListUiState.Success
        assertEquals(0, gone.rankingCount)
        assertEquals(null, gone.chosenRanking)
        assertEquals(gone.list, gone.theirs)

        // Only now does the server refuse: the optimistic state above must not depend on who is faster.
        community.refusal.complete(Unit)
        viewModel.state.firstWithin { (it as? CommunityListUiState.Success)?.rankingCount == 1 }
        assertEquals(listOf("abc"), community.withdrawn)
    }

    private fun CommunityListUiState.saved() = (this as? CommunityListUiState.Success)?.savedId != null

    private val myBoard = TierList(id = 12, title = "Every A24 film", tiers = emptyList(), publishedId = "abc")

    private fun route(mine: Boolean = false, fromBoard: Boolean = false) =
        SavedStateHandle(mapOf("publishedId" to "abc", "mine" to mine, "fromBoard" to fromBoard))

    // Danylo tapped his own list and got a page of it with a button to the board: the board is where it changes, so it opens.
    @Test
    fun aCardThatSaysTheListIsMine_opensMyBoard_withoutAskingTheServer() = onMain {
        val community = ownCommunity()
        val viewModel = viewModel(community = community, tiers = RecordingTierRepository(boards = listOf(myBoard)), handle = route(mine = true))

        assertEquals(ListNotice.OpenBoard(12), nextNotice(viewModel))
        assertEquals(0, community.opens)
    }

    // Opened by id alone, it is only known to be theirs once the server says so: until then the page waits, and it is never drawn.
    @Test
    fun myOwnAnonymousList_openedByIdAlone_opensMyBoard_withoutEverDrawingThePage() = onMain {
        val community = TestCommunity(summary = { it.copy(authorUid = "", authorName = "", anonymous = true, mine = true) })
        val viewModel = viewModel(community = community, tiers = RecordingTierRepository(boards = listOf(myBoard)))

        assertEquals(ListNotice.OpenBoard(12), nextNotice(viewModel))
        assertEquals(1, community.opens)
        assertEquals(CommunityListUiState.Loading, viewModel.state.value)
        assertEquals(0, community.followStateAsked)
    }

    @Test
    fun myOwnList_keptFromALastVisit_opensMyBoard_withoutDrawingTheKeptCopy() = onMain {
        val kept = published.copy(summary = published.summary.copy(mine = true))
        val community = ownCommunity()
        val viewModel = viewModel(community = community, tiers = RecordingTierRepository(boards = listOf(myBoard)), openedLists = FakeOpenedLists(kept))

        assertEquals(ListNotice.OpenBoard(12), nextNotice(viewModel))
        assertEquals(0, community.opens)
        assertEquals(CommunityListUiState.Loading, viewModel.state.value)
    }

    @Test
    fun myOwnList_askedForFromItsBoard_staysAsThePage() = onMain {
        val viewModel = viewModel(community = ownCommunity(), tiers = RecordingTierRepository(boards = listOf(myBoard)), handle = route(mine = true, fromBoard = true))

        val state = lookedUp(viewModel)

        assertTrue(state.own)
        assertTrue(state.fromBoard)
        assertEquals(12L, state.ownBoardId)
        assertEquals(null, state.ownBoardAction)
        assertEquals(null, withTimeoutOrNull(300) { viewModel.listNotices.first() })
    }

    @Test
    fun somebodyElsesList_neverOpensABoard() = onMain {
        val viewModel = viewModel(tiers = RecordingTierRepository(boards = listOf(myBoard)))

        viewModel.state.firstWithin { (it as? CommunityListUiState.Success)?.follow != null }

        assertEquals(null, withTimeoutOrNull(300) { viewModel.listNotices.first() })
    }

    @Test
    fun myOwnList_offersNothingToSave_hideOrReport() = onMain {
        val tiers = RecordingTierRepository()
        val preferences = FakeAppPreferences()
        val community = TestCommunity(summary = { it.copy(mine = true) })
        val viewModel = viewModel(community = community, tiers = tiers, preferences = preferences)
        val state = viewModel.state.firstWithin { it is CommunityListUiState.Success } as CommunityListUiState.Success

        viewModel.saveToMyLists()
        viewModel.report(ReportReason.Spam, null)

        assertTrue(state.own)
        assertEquals(null, state.ownBoardId)
        assertTrue(tiers.templates.isEmpty())
        assertTrue(preferences.hiddenListIds().isEmpty())
        assertTrue(community.reported.isEmpty())
    }

    @Test
    fun aModeratorReportingAListByStaff_isToldOnlyTheOwnerCan() = onMain {
        val preferences = FakeAppPreferences()
        val viewModel = viewModel(community = TestCommunity(reportRefusal = TargetIsStaff()), preferences = preferences)
        viewModel.state.firstWithin { it is CommunityListUiState.Success }

        viewModel.report(ReportReason.Spam, null)

        assertEquals(UserMessage.TargetIsStaff, withTimeout(5_000) { viewModel.userMessages.first() })
        assertTrue("back in the feed", preferences.hiddenListIds().isEmpty())
    }

    // Codex AU16: the receipt waits for the server, and a refusal takes it back.
    @Test
    fun reportReceiptRequiresAcceptance() = onMain {
        val taken = viewModel()
        taken.state.firstWithin { it is CommunityListUiState.Success }
        val refused = viewModel(community = TestCommunity(reportRefusal = ReportsToday()))
        refused.state.firstWithin { it is CommunityListUiState.Success }
        val answers = CompletableDeferred<Boolean>()
        val refusals = CompletableDeferred<Boolean>()

        taken.report(ReportReason.Spam, null) { answers.complete(it) }
        refused.report(ReportReason.Spam, null) { refusals.complete(it) }

        assertTrue(withTimeout(5_000) { answers.await() })
        assertFalse(withTimeout(5_000) { refusals.await() })
        assertEquals(UserMessage.ReportsToday, withTimeout(5_000) { refused.userMessages.first() })
    }

    // Play §2.2: somebody's placing goes to a person as theirs, on this list; the reader's own cannot be.
    @Test
    fun aRankingIsReportedAsThatPersonsOnThisList() = onMain {
        val kyle = Ranking("r1", "Kyle H.", null, arrangement = listOf(1, 0), tierLabels = listOf("Top", "Next"), updatedAtMillis = 0)
        val community = TestCommunity(rankings = listOf(kyle))
        val viewModel = viewModel(community = community)
        viewModel.state.firstWithin { it is CommunityListUiState.Success }
        val filed = CompletableDeferred<Boolean>()

        viewModel.reportRanking(myOldRanking, ReportReason.Spam, null)
        viewModel.reportRanking(kyle, ReportReason.Hate, "follows me around") { filed.complete(it) }

        assertTrue(withTimeout(5_000) { filed.await() })
        assertEquals(listOf(ReportSubject.RankingOf("abc", "r1")), community.subjects)
    }

    // A hidden person's placing leaves the sheet now, and is not read back in when it opens again.
    @Test
    fun aHiddenAuthorsRanking_isGone_andStaysGone() = onMain {
        val kyle = Ranking("r1", "Kyle H.", null, arrangement = listOf(1, 0), tierLabels = listOf("Top", "Next"), updatedAtMillis = 0)
        val olena = Ranking("r2", "Olena M.", null, arrangement = listOf(0, 1), tierLabels = listOf("Top", "Next"), updatedAtMillis = 0)
        val preferences = FakeAppPreferences()
        val community = TestCommunity(rankings = listOf(kyle, olena))
        val viewModel = viewModel(community = community, preferences = preferences)
        viewModel.state.firstWithin { it is CommunityListUiState.Success }
        viewModel.rankings.load()
        viewModel.state.firstWithin { (it as? CommunityListUiState.Success)?.rankings?.size == 2 }
        viewModel.rankings.choose(kyle)

        viewModel.hideAuthor("r1", "Kyle H.")
        val now = viewModel.state.value as CommunityListUiState.Success
        val again = viewModel(community = community, preferences = preferences)
        again.state.firstWithin { it is CommunityListUiState.Success }
        again.rankings.load()
        val reread = again.state.firstWithin { (it as? CommunityListUiState.Success)?.rankings?.isNotEmpty() == true }

        assertEquals(listOf("r2"), now.rankings.map { it.uid })
        assertNull(now.chosenRanking)
        assertEquals(listOf("r2"), (reread as CommunityListUiState.Success).rankings.map { it.uid })
    }

    private fun ownCommunity(anonymous: Boolean = false, unpublishFails: Boolean = false) = TestCommunity(
        arrangement = listOf(0, null),
        unpublishFails = unpublishFails,
        summary = { if (anonymous) it.copy(authorUid = "", authorName = "", anonymous = true, mine = true) else it.copy(mine = true) },
    )

    private val trashed = TrashEntry.DeletedList(id = 5, title = "Every A24 film", itemCount = 2, deletedAtMillis = 0, publishedId = "abc")

    @Test
    fun myOwnList_withItsBoardInTheTrash_offersToRestoreIt_andTheRestoredBoardOpens() = onMain {
        val tiers = RecordingTierRepository(trash = listOf(trashed))
        val viewModel = viewModel(community = ownCommunity(), tiers = tiers, handle = route(mine = true))
        assertEquals(OwnBoardAction.Restore, lookedUp(viewModel).ownBoardAction)

        viewModel.ownList.restore()

        assertEquals(ListNotice.OpenBoard(5), nextNotice(viewModel))
        assertEquals(listOf(5L), tiers.restored)
    }

    // Owned, not taken: no takenFrom, still out as this list so Update sends to the same link, and as nameless as it went out.
    @Test
    fun myOwnList_withNoBoardAnywhere_getsItBackAsMyOwnBoard_andOpensIt() = onMain {
        val tiers = RecordingTierRepository()
        val viewModel = viewModel(community = ownCommunity(anonymous = true), tiers = tiers)
        assertEquals(OwnBoardAction.GetBack, lookedUp(viewModel).ownBoardAction)

        viewModel.ownList.getBack()

        assertEquals(ListNotice.OpenBoard(7), nextNotice(viewModel))
        val template = tiers.templates.single()
        assertEquals(null, template.takenFrom)
        assertEquals("", template.authorName)
        assertEquals(listOf("Hereditary"), template.tiers.first().items.map { it.title })
        assertEquals(listOf("Moonlight"), template.items.map { it.title })
        assertEquals(listOf(7L to "abc"), tiers.publishedIds)
        assertEquals(listOf(7L to true), tiers.anonymity)
        assertEquals(listOf(7L to ListCategory.FilmTv.id), tiers.categories)
    }

    @Test
    fun takingMyListDown_unpublishesIt_forgetsItOnTheTrashedBoard_andLeaves() = onMain {
        val tiers = RecordingTierRepository(trash = listOf(trashed))
        val community = ownCommunity()
        val viewModel = viewModel(community = community, tiers = tiers)
        lookedUp(viewModel)

        viewModel.ownList.takeDown()

        assertEquals(ListNotice.TakenDown, nextNotice(viewModel))
        assertEquals(listOf("abc"), community.unpublished)
        assertEquals(5L, tiers.clearedPublishedId)
    }

    @Test
    fun aTakeDownTheServerRefuses_saysSo_andTheBoardKeepsItsId() = onMain {
        val tiers = RecordingTierRepository(trash = listOf(trashed))
        val viewModel = viewModel(community = ownCommunity(unpublishFails = true), tiers = tiers)
        lookedUp(viewModel)

        viewModel.ownList.takeDown()

        assertEquals(UserMessage.ActionFailed, withTimeout(5_000) { viewModel.userMessages.first() })
        assertEquals(null, tiers.clearedPublishedId)
    }

    @Test
    fun somebodyElsesList_isTheirs_andTheirAuthorCanBeFollowed() = onMain {
        val community = TestCommunity()
        val viewModel = viewModel(community = community)

        val state = viewModel.state.firstWithin { (it as? CommunityListUiState.Success)?.follow != null } as CommunityListUiState.Success

        assertFalse(state.own)
        assertEquals(1, community.followStateAsked)
    }

    // The open answer was read before the follow landed; the server followed, so the button must not go back.
    @Test
    fun aFollowTappedWhileTheListIsOnItsWay_isNotUndoneByTheAnswer() = onMain {
        val community = TestCommunity(holdOpen = true, summary = { it.copy(viewerFollowsAuthor = false, rankingCount = 5) })
        val kept = published.copy(summary = published.summary.copy(viewerFollowsAuthor = false))
        val viewModel = viewModel(community = community, accounts = signedIn, openedLists = FakeOpenedLists(kept))
        viewModel.state.firstWithin { (it as? CommunityListUiState.Success)?.follow != null }

        viewModel.toggleFollow()
        community.openHeld.complete(Unit)
        val state = viewModel.state.firstWithin { (it as? CommunityListUiState.Success)?.rankingCount == 5 } as CommunityListUiState.Success

        assertEquals(true, state.follow?.following)
    }

    // Rows name cards by their place in the list; a kept copy the author has changed since would place them under the wrong items.
    @Test
    fun showingMyRanking_fromAKeptCopyTheAuthorChanged_sendsNothing() = onMain {
        val community = TestCommunity().apply { offline = true }
        val kept = published.copy(items = published.items + TierItem(2, "Pearl", null), summary = published.summary.copy(itemCount = 3))
        val viewModel = viewModel(community = community, accounts = signedIn, openedLists = FakeOpenedLists(kept))
        arranged(viewModel)

        community.offline = false
        viewModel.showMyRanking()

        assertEquals(UserMessage.ActionFailed, withTimeout(5_000) { viewModel.userMessages.first() })
        assertTrue(community.shownRankings.isEmpty())
    }

    @Test
    fun showingMyRanking_fromAKeptCopyStillTheSame_readsItAgainAndSends() = onMain {
        val community = TestCommunity().apply { offline = true }
        val viewModel = viewModel(community = community, accounts = signedIn, openedLists = FakeOpenedLists(published))
        arranged(viewModel)

        community.offline = false
        viewModel.showMyRanking()

        assertEquals(RankingNotice.Shown, withTimeout(5_000) { viewModel.rankingNotices.first() })
        assertEquals(listOf(listOf(listOf(1), emptyList())), community.shownRows)
    }

    @Test
    fun aGuestsFollow_opensTheSignIn_andTheSignInFollows() = onMain {
        val accounts = FakeAccountRepository()
        val viewModel = viewModel(accounts = accounts)
        viewModel.state.firstWithin { (it as? CommunityListUiState.Success)?.follow != null }

        viewModel.toggleFollow()

        assertEquals(ListNotice.SignInToFollow, nextNotice(viewModel))
        assertEquals(false, (viewModel.state.value as CommunityListUiState.Success).follow?.following)
        accounts.accounts.value = FakeAccountRepository.signedIn
        viewModel.state.firstWithin { (it as? CommunityListUiState.Success)?.follow?.following == true }
        Unit
    }

    @Test
    fun aRefusedFollow_saysWhy() = onMain {
        val community = object : FakeCommunityRepository() {
            override suspend fun open(id: String): Result<PublishedList> = Result.success(published)

            override suspend fun follow(authorUid: String): Result<Unit> = Result.failure(TooManyFollowed())
        }
        val viewModel = viewModel(community = community, accounts = signedIn)
        viewModel.state.firstWithin { (it as? CommunityListUiState.Success)?.follow != null }

        viewModel.toggleFollow()

        assertEquals(ListNotice.FollowRefused(FollowRefusal.TooMany), nextNotice(viewModel))
    }

    @Test
    fun theListsVersion_isWhenItWasLastPublished() = onMain {
        val community = TestCommunity(summary = { it.copy(updatedAtMillis = 1_234L) })
        val viewModel = viewModel(community = community)

        val state = viewModel.state.firstWithin { it is CommunityListUiState.Success } as CommunityListUiState.Success

        assertEquals(1_234L, state.version)
    }

    @Test
    fun aGuestEditsOneLocalCopyThenAddsCardsWithoutChangingTheAuthorsArrangement() = onMain {
        val copies = PersonalCopies()
        val community = TestCommunity(arrangement = listOf(1, 0))
        val reader = viewModel(community = community, tiers = copies)
        val opened = reader.state.firstWithin { it is CommunityListUiState.Success } as CommunityListUiState.Success
        val initial = opened.shown.tiers.first()
        val unchanged = ReaderBoardEdit.TierDetails(initial, initial.label, initial.caption, initial.colorLight, initial.colorDark)
        reader.editPersonalCopy(unchanged, "en")
        reader.editPersonalCopy(ReaderBoardEdit.Catalogue(emptyList()), "en")
        assertNull(copies.saved)
        reader.editPersonalCopy(unchanged.copy(label = "Favourites", dark = "#123456"), "en")
        assertEquals(ListNotice.OpenBoard(42, focusTierId = 900), reader.listNotices.firstWithin { it is ListNotice.OpenBoard })
        val edited = requireNotNull(copies.saved)
        assertEquals("Favourites", edited.tiers.first().label)
        assertEquals("#123456", edited.tiers.first().colorDark)
        assertEquals(initial.colorLight, edited.tiers.first().colorLight)
        assertEquals(opened.shown.tiers.map { row -> row.items.map { it.title } }, edited.tiers.map { row -> row.items.map { it.title } })
        val again = viewModel(community = community, tiers = copies)
        val reopened = again.state.firstWithin { it is CommunityListUiState.Success } as CommunityListUiState.Success
        assertEquals(42L, reopened.savedId)
        again.editPersonalCopy(ReaderBoardEdit.Catalogue(listOf(PoolItemDraft("Another film", null))), "en")
        assertEquals(ListNotice.OpenBoard(42, focusPoolCardId = 2000), again.listNotices.firstWithin { it is ListNotice.OpenBoard })
        assertEquals("Another film", requireNotNull(copies.saved).tiers.single { it.isPool }.items.last().title)
        assertEquals("Favourites", requireNotNull(copies.saved).tiers.first().label)
        assertEquals(1, copies.created)
        assertEquals(opened.list, reopened.list)
        assertTrue(community.shownRankings.isEmpty())
    }

    @Test
    fun removingATierMovesItsCardsOnlyInThePersonalCopyAndSurvivesReopening() = onMain {
        val copies = PersonalCopies()
        val community = TestCommunity(arrangement = listOf(1, 0))
        val reader = viewModel(community = community, tiers = copies)
        val opened = reader.state.firstWithin { it is CommunityListUiState.Success && !it.arriving } as CommunityListUiState.Success
        val row = opened.shown.tiers.first { !it.isPool && it.items.isNotEmpty() }
        val pool = opened.shown.tiers.single { it.isPool }
        reader.editPersonalCopy(ReaderBoardEdit.RemoveTier(row), "en")
        val notice = reader.listNotices.firstWithin { it is ListNotice.OpenBoard } as ListNotice.OpenBoard
        assertEquals(row.label, notice.removedTier?.label)
        assertEquals(row.items.map { it.id }, notice.removedTier?.itemIds)
        assertEquals(row.items.first().id, notice.focusPoolCardId)
        val saved = requireNotNull(copies.getTierListById(notice.boardId))
        assertFalse(saved.tiers.any { it.label == row.label })
        assertEquals(pool.items.map { it.id } + row.items.map { it.id }, saved.tiers.single { it.isPool }.items.map { it.id })
        val reopenedReader = viewModel(community = community, tiers = copies)
        val reopened = reopenedReader.state.firstWithin { it is CommunityListUiState.Success && !it.arriving } as CommunityListUiState.Success
        assertEquals(saved.id, reopened.savedId)
        reopenedReader.editPersonalCopy(ReaderBoardEdit.RemoveTier(row), "en")
        assertEquals(UserMessage.ActionFailed, withTimeout(5_000) { reopenedReader.userMessages.first() })
        assertEquals(saved, copies.getTierListById(saved.id))
        assertEquals(opened.list, reopened.list)
        assertTrue(community.shownRankings.isEmpty())
        assertEquals(1, copies.created)
    }

    @Test
    fun addingToASignedInReadersDraftKeepsTheirActualPlacement() = onMain {
        val copies = PersonalCopies()
        val community = TestCommunity()
        val reader = viewModel(community = community, tiers = copies, accounts = signedIn)
        val opened = reader.state.firstWithin { it is CommunityListUiState.Success && it.signedIn && !it.arriving } as CommunityListUiState.Success
        val item = opened.mine.tiers.single { it.isPool }.items.last()
        val tier = opened.mine.tiers.first()
        reader.moveItem(item.id, tier.id, 0)
        reader.editPersonalCopy(ReaderBoardEdit.Manual("Mine", emptyList()), "en")
        assertEquals(ListNotice.OpenBoard(42, focusPoolCardId = 2000), reader.listNotices.firstWithin { it is ListNotice.OpenBoard })
        val board = requireNotNull(copies.saved)
        assertEquals(item.title, board.tiers.first().items.single().title)
        assertEquals("Mine", board.tiers.single { it.isPool }.items.last().title)
        assertTrue(community.shownRankings.isEmpty())
    }

    private fun viewModel(
        community: CommunityRepository = TestCommunity(),
        tiers: TierRepository = RecordingTierRepository(),
        handle: SavedStateHandle = SavedStateHandle(mapOf("publishedId" to "abc")),
        preferences: FakeAppPreferences = FakeAppPreferences(),
        accounts: FakeAccountRepository = FakeAccountRepository(),
        openedLists: FakeOpenedLists = FakeOpenedLists(),
        drafts: com.artiuillab.tieryourlife.feature.community.domain.repository.RankingDrafts = com.artiuillab.tieryourlife.feature.community.domain.repository.RankingDrafts.None,
        reviewMoments: ReviewMoments = ReviewMoments.None,
    ) = CommunityListViewModel(
        community = community,
        tiers = tiers,
        preferences = preferences,
        savedStateHandle = handle,
        accounts = accounts,
        openedLists = openedLists,
        afterSignIn = FollowAfterSignIn(accounts),
        drafts = drafts,
        reviewMoments = reviewMoments,
    ).also { made += it }

    // Someone else's list ranked to its last card is a finished list too (Marketing 18.11), a moment after the drop.
    @Test
    fun rankingTheirListToTheLastCard_finishesIt() = onMain {
        val finished = mutableListOf<Int>()
        val moments = object : ReviewMoments {
            override fun listFinished(cards: Int) {
                finished += cards
            }

            override val asks: Flow<Unit> = emptyFlow()
        }
        val viewModel = viewModel(reviewMoments = moments)
        val loaded = viewModel.state.firstWithin { it is CommunityListUiState.Success } as CommunityListUiState.Success
        viewModel.show(Showing.Mine)
        val target = loaded.mine.tiers.first { !it.isPool }
        val cards = loaded.mine.tiers.first { it.isPool }.items

        cards.forEach { viewModel.moveItem(it.id, target.id, 0) }
        withTimeoutOrNull(3_000) { while (finished.isEmpty()) delay(20) }

        assertEquals(listOf(cards.size), finished)
    }

    private val signedIn = FakeAccountRepository(Account.SignedIn(email = "ann@example.com", photoUrl = null))

    @Test
    fun showingMyRanking_sendsMineInTheListsOrder_andPutsMeFirstAsYou() = onMain {
        val community = TestCommunity()
        val viewModel = viewModel(community = community, accounts = signedIn)
        assertEquals(0, arranged(viewModel).rankingCount)

        viewModel.showMyRanking()

        assertEquals(RankingNotice.Shown, withTimeout(5_000) { viewModel.rankingNotices.first() })
        assertEquals(listOf(listOf(null, 0) to listOf("S", "A")), community.shownRankings)
        assertEquals(listOf(listOf(listOf(1), emptyList())), community.shownRows)
        val state = viewModel.state.firstWithin { (it as? CommunityListUiState.Success)?.rankings?.isNotEmpty() == true } as CommunityListUiState.Success
        assertTrue(state.rankings.first().mine)
        assertEquals(1, state.rankingCount)
        assertFalse(state.sendingRanking)
    }

    @Test
    fun showingItAgain_changesTheOneShown_withoutCountingItTwice() = onMain {
        val community = TestCommunity(rankings = listOf(myOldRanking), shownIsNew = false)
        val viewModel = viewModel(community = community, accounts = signedIn)
        arranged(viewModel)
        viewModel.rankings.load()
        viewModel.state.firstWithin { (it as? CommunityListUiState.Success)?.rankings?.isNotEmpty() == true }

        viewModel.showMyRanking()

        withTimeout(5_000) { viewModel.rankingNotices.first() }
        val state = viewModel.state.value as CommunityListUiState.Success
        assertEquals(1, state.rankings.size)
        assertEquals(listOf(null, 0), state.rankings.single().arrangement)
        assertEquals(1, state.rankingCount)
    }

    @Test
    fun nothingArranged_nothingToShow() = onMain {
        val community = TestCommunity()
        val viewModel = viewModel(community = community, accounts = signedIn)
        // Signed in on screen: the path that used to save a copy, mark it arranged and send it empty.
        val loaded = viewModel.state.firstWithin { it is CommunityListUiState.Success && it.signedIn && !it.arriving } as CommunityListUiState.Success

        viewModel.showMyRanking()
        delay(200)

        assertFalse(loaded.canShowRanking)
        assertTrue(community.shownRankings.isEmpty())
        assertFalse((viewModel.state.value as CommunityListUiState.Success).arranged)
    }

    @Test
    fun aGuest_isAskedToSignIn_andNothingIsSent() = onMain {
        val community = TestCommunity()
        val viewModel = viewModel(community = community)
        assertFalse(arranged(viewModel).signedIn)

        viewModel.showMyRanking()

        assertEquals(RankingNotice.SignInFirst, withTimeout(5_000) { viewModel.rankingNotices.first() })
        assertTrue(community.shownRankings.isEmpty())
    }

    @Test
    fun signingInWhileTheListIsOpen_letsTheRankingBeShown() = onMain {
        val accounts = FakeAccountRepository()
        val viewModel = viewModel(accounts = accounts)
        arranged(viewModel)

        accounts.accounts.value = Account.SignedIn(email = "ann@example.com", photoUrl = null)

        assertTrue((viewModel.state.firstWithin { (it as? CommunityListUiState.Success)?.signedIn == true } as CommunityListUiState.Success).canShowRanking)
    }

    @Test
    fun myOwnList_isNeverSentAsMyRanking() = onMain {
        val community = TestCommunity(summary = { it.copy(mine = true) })
        val viewModel = viewModel(community = community, accounts = signedIn)
        viewModel.state.firstWithin { it is CommunityListUiState.Success }

        viewModel.putInMine(TierList(id = 0, title = "x", tiers = emptyList()))
        viewModel.showMyRanking()

        assertFalse((viewModel.state.value as CommunityListUiState.Success).canShowRanking)
        assertTrue(community.shownRankings.isEmpty())
    }

    @Test
    fun aSessionTheServerNoLongerKnows_isAskedToSignInAgain() = onMain {
        val community = TestCommunity(showRefusal = RankingRefusal.NotSignedIn)
        val viewModel = viewModel(community = community, accounts = signedIn)
        arranged(viewModel)

        viewModel.showMyRanking()

        assertEquals(RankingNotice.SignInFirst, withTimeout(5_000) { viewModel.rankingNotices.first() })
        assertFalse((viewModel.state.firstWithin { (it as? CommunityListUiState.Success)?.sendingRanking == false } as CommunityListUiState.Success).sendingRanking)
    }

    @Test
    fun theLimitsOnPicturesFromOtherSites_areSaidAsThemselves() = onMain {
        listOf(
            RankingRefusal.WebPicturesToday to RankingNotice.WebPicturesToday,
            RankingRefusal.TooManyWebPictures to RankingNotice.TooManyWebPictures,
        ).forEach { (refusal, notice) ->
            val viewModel = viewModel(community = TestCommunity(showRefusal = refusal), accounts = signedIn)
            arranged(viewModel)

            viewModel.showMyRanking()

            assertEquals(notice, withTimeout(5_000) { viewModel.rankingNotices.first() })
        }
    }

    @Test
    fun anyOtherRefusal_saysItFailed_andShowsNothing() = onMain {
        val community = TestCommunity(showRefusal = RankingRefusal.Failed)
        val viewModel = viewModel(community = community, accounts = signedIn)
        arranged(viewModel)

        viewModel.showMyRanking()

        assertEquals(UserMessage.ActionFailed, withTimeout(5_000) { viewModel.userMessages.first() })
        assertTrue((viewModel.state.value as CommunityListUiState.Success).rankings.isEmpty())
    }
}

private class FailingCommunityRepository : FakeCommunityRepository() {
    override suspend fun makeFace(pictureId: String, upload: Boolean): Result<String> = Result.failure(IllegalStateException())
}

/** As in Room, a copied tier gets a different id from its source. */
private class PersonalCopies : TierRepository by RecordingTierRepository() {
    var saved: TierList? = null
    var created = 0

    override suspend fun getCopiesOf(publishedId: String) = listOfNotNull(saved?.takeIf { it.takenFrom == publishedId })
    override suspend fun getTierListById(id: Long) = saved?.takeIf { it.id == id }
    override suspend fun getTierListByUid(uid: String) = saved?.takeIf { it.uid == uid }
    override suspend fun createRankingCopy(board: TierList, sourceId: String, sourceVersion: Long, choice: RankingChoice?): Long {
        created++
        saved = board.copy(
            id = 42, uid = "local", takenFrom = sourceId, originVersion = sourceVersion,
            tiers = board.tiers.mapIndexed { index, row -> row.copy(id = 900L + index) },
        )
        return 42L
    }
    override suspend fun editTier(id: Long, label: String, caption: String?, colorLight: String, colorDark: String) {
        val board = requireNotNull(saved)
        require(board.tiers.any { it.id == id })
        saved = board.copy(tiers = board.tiers.map { if (it.id == id) it.copy(label = label, caption = caption, colorLight = colorLight, colorDark = colorDark) else it })
    }
    override suspend fun deleteTierToPool(id: Long): Boolean {
        val board = requireNotNull(saved)
        val row = board.tiers.singleOrNull { it.id == id && !it.isPool } ?: return false
        saved = board.copy(tiers = board.tiers.filterNot { it.id == id }.map { if (it.isPool) it.copy(items = it.items + row.items) else it })
        return true
    }

    override suspend fun addItemsToPool(tierListId: Long, items: List<PoolItemDraft>): List<Long> {
        val board = requireNotNull(saved)
        require(board.id == tierListId)
        val additions = items.mapIndexed { i, draft -> TierItem(2000L + i, draft.title, draft.imageUrl) }
        saved = board.copy(tiers = board.tiers.map { if (it.isPool) it.copy(items = it.items + additions) else it })
        return additions.map { it.id }
    }
}
