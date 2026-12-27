package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.core.testing.onMain
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.FakeOpenedLists
import com.artiuillab.tieryourlife.feature.community.domain.model.PlacingVersion
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.repository.UnsavedRanking
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowAfterSignIn
import com.artiuillab.tieryourlife.feature.tier.domain.RecordingTierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft
import com.artiuillab.tieryourlife.feature.tier.domain.model.RankingChoice
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Someone else's list left without saving, and opened again on the same device (UX review 23.12, item 13). */
class UnsavedRankingPageTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val made = mutableListOf<CommunityListViewModel>()
    private val unsaved = FakeUnsavedRankings()
    private val guest = FakeAccountRepository(Account.Guest)
    private val ann = FakeAccountRepository(Account.SignedIn(email = "ann@example.com", photoUrl = null, uid = "ann"))
    private var answer: PublishedList = published
    private val community = object : FakeCommunityRepository() {
        override suspend fun open(id: String): Result<PublishedList> = Result.success(answer)
    }

    @After
    fun clear() {
        made.forEach { it.viewModelScope.cancel() }
    }

    @Test
    fun openedAgain_theBoardIsAsItWasLeft_andTheStripSaysSoUntilTheFirstMove() = onMain {
        val first = open()
        first.moveItem(HEREDITARY, S, 0)
        first.personalBoard.edit(ReaderBoardEdit.Catalogue(listOf(PoolItemDraft("Mine", null))))
        val left = first.loaded().mine
        settled { values.singleOrNull()?.tiers == left.tiers }

        val again = open()
        assertEquals(left.tiers, again.loaded().mine.tiers)
        assertEquals(Showing.Mine, again.loaded().showing)
        assertTrue(again.loaded().unsaved)
        assertTrue(again.loaded().pickedUp)

        again.moveItem(MOONLIGHT, S, 1)
        assertFalse(again.loaded().pickedUp)
        again.game.turn()
        assertTrue("undone, the strip offers to start over again", again.loaded().pickedUp)
    }

    @Test
    fun startOver_isTheListAsItOpens_andUndoBringsTheWorkBack() = onMain {
        answer = published.copy(arrangement = listOf(0, 1))
        val plain = open().loaded()
        open().moveItem(HEREDITARY, A, 0)
        settled { size == 1 }
        val again = open()
        val pickedUp = again.loaded()

        again.theirsStart.startOver()
        assertEquals(plain.mine.tiers, again.loaded().mine.tiers)
        assertEquals(Showing.Theirs, again.loaded().showing)
        assertFalse(again.loaded().unsaved)
        settled { isEmpty() }
        val notice = again.listNotices.firstWithin { it is ListNotice.StartedOver } as ListNotice.StartedOver

        again.theirsStart.undo(notice.undoId)
        assertEquals(pickedUp.mine, again.loaded().mine)
        assertEquals(Showing.Mine, again.loaded().showing)
        assertTrue(again.loaded().unsaved)
        assertTrue(again.loaded().pickedUp)
        settled { values.singleOrNull()?.tiers == pickedUp.mine.tiers }
    }

    @Test
    fun savedOrUndoneToTheStart_nothingIsKept() = onMain {
        val page = open()
        page.moveItem(HEREDITARY, S, 0)
        settled { size == 1 }
        page.game.turn()
        settled { isEmpty() }

        page.moveItem(HEREDITARY, S, 0)
        settled { size == 1 }
        val again = open()
        again.saveToMyLists()
        again.state.firstWithin { it is CommunityListUiState.Success && it.savedId != null && !it.saving }
        settled { isEmpty() }
        assertFalse("nothing to start over from", again.loaded().pickedUp)
    }

    @Test
    fun theAuthorChangedTheList_betweenVisitsOrDuringOne_theReadersCardsStayPut() = onMain {
        val page = open()
        page.moveItem(MOONLIGHT, S, 0)
        // Hereditary is gone, a card came in before Moonlight, and every card has another number.
        answer = published.copy(
            summary = published.summary.copy(updatedAtMillis = 5),
            items = listOf(TierItem(0, "Aftersun", null, sourceIndex = 0), published.items[1].copy(id = 1), TierItem(2, "Pearl", null, sourceIndex = 2)),
        )
        page.load()
        page.state.firstWithin { it is CommunityListUiState.Success && it.version == 5L }
        listOf(page, open()).forEach { shown ->
            val tiers = shown.loaded().mine.tiers
            assertEquals(listOf("Moonlight"), tiers.first { it.id == S }.items.map { it.title })
            assertEquals(listOf("Aftersun", "Pearl"), tiers.single { it.isPool }.items.map { it.title })
            assertTrue(shown.loaded().unsaved)
            assertTrue(shown.loaded().pickedUp)
        }
        settled { values.single().version == 5L }
    }

    @Test
    fun aGuestAndAnAccount_eachFindTheirOwn() = onMain {
        open(guest).moveItem(HEREDITARY, S, 0)
        settled { size == 1 }
        assertFalse(open(ann).loaded().unsaved)
        open(ann).moveItem(HEREDITARY, A, 0)
        settled { size == 2 }

        assertEquals(listOf(HEREDITARY), open(guest).cardsIn(S))
        assertEquals(listOf(HEREDITARY), open(ann).cardsIn(A))
        assertEquals(setOf("abc" to null, "abc" to "ann"), unsaved.kept.keys)
    }

    @Test
    fun signingInOnThePage_takesTheWorkAlong_andLeavesTheGuestNone() = onMain {
        val accounts = FakeAccountRepository(Account.Guest)
        val page = open(accounts)
        page.moveItem(HEREDITARY, S, 0)
        settled { ("abc" to null) in this }

        accounts.accounts.value = Account.SignedIn(email = "ann@example.com", photoUrl = null, uid = "ann")
        page.state.firstWithin { it is CommunityListUiState.Success && it.reader == "ann" && !it.arriving }

        assertEquals(listOf(HEREDITARY), page.cardsIn(S))
        assertTrue(page.loaded().unsaved)
        settled { keys == setOf<Pair<String, String?>>("abc" to "ann") }
    }

    @Test
    fun signingInWithWorkOfTheAccountsOwnWaiting_showsThat_andKeepsTheGuests() = onMain {
        open(ann).moveItem(MOONLIGHT, A, 0)
        settled { size == 1 }
        val accounts = FakeAccountRepository(Account.Guest)
        val page = open(accounts)
        page.moveItem(HEREDITARY, S, 0)
        settled { ("abc" to null) in this }

        accounts.accounts.value = Account.SignedIn(email = "ann@example.com", photoUrl = null, uid = "ann")
        page.state.firstWithin { it is CommunityListUiState.Success && it.reader == "ann" && !it.arriving }

        assertEquals(listOf(MOONLIGHT), page.cardsIn(A))
        assertTrue(page.cardsIn(S).isEmpty())
        assertTrue(page.loaded().pickedUp)
        settled { size == 2 }
    }

    @Test
    fun lookingWithoutTouching_keepsNothing() = onMain {
        val page = open()
        page.show(Showing.Mine)
        assertTrue(unsaved.kept.isEmpty())
        assertNull(page.loaded().reader)
        assertFalse(page.loaded().pickedUp)
    }

    /** Which version a link shared here would follow: a move over the saved copy is not the copy's until it is saved. */
    @Test
    fun mineIsTheCopy_untilItIsMovedOverIt_andAgainOnceSaved() = onMain {
        var copy: TierList? = null
        val boards = object : TierRepository by RecordingTierRepository() {
            override suspend fun getCopiesOf(publishedId: String) = listOfNotNull(copy)
            override suspend fun getTierListById(id: Long) = copy
            override suspend fun saveReaderVersion(previous: TierList?, board: TierList, source: String, version: Long, choice: RankingChoice?): Long {
                copy = board.copy(id = 9, uid = "copy", takenFrom = source, originVersion = version)
                return 9
            }
        }
        val page = open(boards = boards)
        page.moveItem(HEREDITARY, S, 0)
        val first = page.progress.version as PlacingVersion.Draft
        assertFalse(first.besideCopy)
        page.saveToMyLists()
        page.state.firstWithin { it is CommunityListUiState.Success && it.savedId != null && !it.saving }
        assertEquals(PlacingVersion.Copy("copy"), page.progress.version)
        val saved = page.loaded().savedDraft
        assertEquals(first.id, saved?.id)

        page.moveItem(MOONLIGHT, S, 0)
        val second = page.progress.version as PlacingVersion.Draft
        assertTrue(second.besideCopy && second.id != first.id)
        settled { size == 1 }
        val again = open(boards = boards)
        assertEquals("the same one, found again", second, again.progress.version)
        again.theirsStart.startOver()
        assertEquals(PlacingVersion.Copy("copy"), again.progress.version)
        assertNull("thrown away is not saved", again.loaded().savedDraft)
    }

    /** What was shared from a draft is not overwritten by the next one's first move, and Undo goes back to the same. */
    @Test
    fun aDraftBegunAnew_isAnother_untilThatIsUndone() = onMain {
        val page = open()
        page.moveItem(HEREDITARY, S, 0)
        val first = page.loaded().draftId
        page.moveItem(MOONLIGHT, S, 0)
        assertEquals(first, page.loaded().draftId)

        page.theirsStart.startFromScratch()
        page.moveItem(MOONLIGHT, A, 0)
        val second = page.loaded().draftId
        assertTrue(second.isNotEmpty() && second != first)
        page.game.turn()
        page.game.turn()
        assertEquals(first, page.loaded().draftId)
        repeat(2) { page.game.turn() }
        assertFalse(page.loaded().unsaved)
        page.moveItem(HEREDITARY, S, 0)
        assertEquals("all undone and moved again: still the one shared", first, page.loaded().draftId)
    }

    /** The page hands its work over a moment after showing it. */
    private suspend fun settled(condition: Map<Pair<String, String?>, UnsavedRanking>.() -> Boolean) = withTimeout(5_000) {
        while (!unsaved.kept.condition()) delay(5)
    }

    private fun CommunityListViewModel.loaded() = state.value as CommunityListUiState.Success

    private fun CommunityListViewModel.cardsIn(tier: Long) = loaded().mine.tiers.first { it.id == tier }.items.map { it.id }

    private suspend fun open(accounts: FakeAccountRepository = guest, boards: TierRepository = RecordingTierRepository()): CommunityListViewModel = testCommunityListViewModel(
        community = community, tiers = boards, preferences = FakeAppPreferences(),
        savedStateHandle = SavedStateHandle(mapOf("publishedId" to "abc")), accounts = accounts, openedLists = FakeOpenedLists(),
        afterSignIn = FollowAfterSignIn(accounts), unsaved = unsaved,
    ).also { page ->
        made += page
        page.state.firstWithin { it is CommunityListUiState.Success && !it.arriving }
    }

    private companion object {
        const val S = 0L
        const val A = 1L
        const val HEREDITARY = 0L
        const val MOONLIGHT = 1L
    }
}
