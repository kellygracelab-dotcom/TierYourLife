package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.core.testing.onMain
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.community.domain.FakeOpenedLists
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowAfterSignIn
import com.artiuillab.tieryourlife.feature.tier.domain.RecordingTierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft
import com.artiuillab.tieryourlife.feature.tier.domain.model.RankingChoice
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CommunityPersonalBoardTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val made = mutableListOf<CommunityListViewModel>()

    /** Each view model's coroutines end with its test, the account's watch among them. */
    @After
    fun clear() {
        made.forEach { it.viewModelScope.cancel() }
    }

    @Test
    fun authorColorAndSecondEditAreTemporaryAndEachUndoRestoresThePreviousBoard() = onMain {
        val copies = PersonalCopies()
        val community = TestCommunity(arrangement = listOf(1, 0))
        val reader = viewModel(community, copies)
        val opened = reader.state.firstWithin { it is CommunityListUiState.Success } as CommunityListUiState.Success
        val row = opened.shown.tiers.first()
        val edit = ReaderBoardEdit.TierDetails(row, row.label, row.caption, row.colorLight, row.colorDark)
        reader.personalBoard.edit(edit)
        assertFalse(reader.loaded().unsaved)
        reader.personalBoard.edit(edit.copy(dark = "#123456"))
        val colored = reader.loaded()
        assertTrue(colored.unsaved)
        assertEquals("#123456", colored.shown.tiers.first().colorDark)
        assertEquals(opened.shown.tiers.map { it.items }, colored.shown.tiers.map { it.items })
        reader.personalBoard.edit(ReaderBoardEdit.Catalogue(listOf(PoolItemDraft("X", null), PoolItemDraft("Y", null))))
        assertEquals(listOf("X", "Y"), reader.loaded().shown.tiers.single { it.isPool }.items.map { it.title })
        reader.game.turn()
        // An Undo counts as a change too: the link to this placing follows it.
        assertEquals(colored.copy(changes = 3), reader.loaded())
        reader.game.turn()
        // Nor is it another draft for being undone whole.
        assertTrue(colored.draftId.isNotEmpty())
        assertEquals(opened.copy(changes = 4, draftId = colored.draftId), reader.loaded())
        assertNull(copies.saved)
        assertTrue(community.shownRankings.isEmpty())
    }

    @Test
    fun removingATierCanBeUndoneOrExplicitlySavedWithoutLosingItsCards() = onMain {
        val copies = PersonalCopies()
        val community = TestCommunity(arrangement = listOf(1, 0))
        val reader = viewModel(community, copies)
        val opened = reader.state.firstWithin { it is CommunityListUiState.Success } as CommunityListUiState.Success
        val row = opened.shown.tiers.first()
        reader.personalBoard.edit(ReaderBoardEdit.RemoveTier(row))
        assertEquals(row.items, reader.loaded().mine.tiers.single { it.isPool }.items)
        assertNull(copies.saved)
        val draft = reader.loaded().draftId
        reader.game.turn()
        assertEquals(opened.copy(changes = 2, draftId = draft), reader.loaded())
        reader.personalBoard.edit(ReaderBoardEdit.RemoveTier(row))
        reader.saveToMyLists("en")
        reader.state.firstWithin { it is CommunityListUiState.Success && it.savedId != null }
        assertEquals(row.items.map { it.title }, copies.saved!!.tiers.single { it.isPool }.items.map { it.title })
        assertEquals(1, copies.created)
        assertTrue(community.shownRankings.isEmpty())
    }

    @Test
    fun editingAndLeavingAnExistingCopyKeepsItUntilExplicitSave() = onMain {
        val copies = PersonalCopies()
        val community = TestCommunity(arrangement = listOf(null, 0))
        val reader = viewModel(community, copies, signedIn)
        val opened = reader.state.firstWithin { it is CommunityListUiState.Success } as CommunityListUiState.Success
        val item = opened.shown.tiers.single { it.isPool }.items.single()
        reader.moveItem(item.id, opened.shown.tiers.first().id, 0)
        reader.saveToMyLists()
        reader.state.firstWithin { it is CommunityListUiState.Success && it.savedId != null }
        val before = copies.saved
        reader.personalBoard.edit(ReaderBoardEdit.Catalogue(listOf(PoolItemDraft("One more", null))))
        val other = viewModel(community, copies, signedIn)
        other.state.firstWithin { it is CommunityListUiState.Success }
        assertEquals(before, copies.saved)
        assertFalse(other.loaded().mine.tiers.flatMap { it.items }.any { it.title == "One more" })
        reader.saveToMyLists()
        reader.state.firstWithin { it is CommunityListUiState.Success && !it.unsaved && !it.saving }
        assertEquals("One more", copies.saved!!.tiers.single { it.isPool }.items.first().title)
        assertEquals(before?.id, copies.saved?.id)
        assertEquals(1, copies.created)
        assertEquals(opened.list, reader.loaded().list)
        assertTrue(community.shownRankings.isEmpty())
    }

    private fun CommunityListViewModel.loaded() = state.value as CommunityListUiState.Success

    private val signedIn = FakeAccountRepository(Account.SignedIn(email = "ann@example.com", photoUrl = null))

    private fun viewModel(community: CommunityRepository, tiers: TierRepository, accounts: FakeAccountRepository = FakeAccountRepository()) =
        testCommunityListViewModel(
            community = community, tiers = tiers, preferences = FakeAppPreferences(), savedStateHandle = SavedStateHandle(mapOf("publishedId" to "abc")),
            accounts = accounts, openedLists = FakeOpenedLists(), afterSignIn = FollowAfterSignIn(accounts),
        ).also { made += it }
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
    override suspend fun saveReaderVersion(previous: TierList?, board: TierList, source: String, version: Long, choice: RankingChoice?): Long {
        if (previous == null) return createRankingCopy(board, source, version, choice)
        check(previous == saved)
        saved = previous.copy(tiers = board.tiers)
        return previous.id
    }
}
