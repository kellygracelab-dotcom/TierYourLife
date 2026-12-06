package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.core.testing.onMain
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.community.domain.FakeOpenedLists
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowAfterSignIn
import com.artiuillab.tieryourlife.feature.tier.domain.RecordingTierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.model.PoolItemDraft
import com.artiuillab.tieryourlife.feature.tier.domain.model.RankingChoice
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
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
    fun aGuestEditsOneLocalCopyThenAddsCardsWithoutChangingTheAuthorsArrangement() = onMain {
        val copies = PersonalCopies()
        val community = TestCommunity(arrangement = listOf(1, 0))
        val reader = viewModel(community = community, tiers = copies)
        val opened = reader.state.firstWithin { it is CommunityListUiState.Success } as CommunityListUiState.Success
        val initial = opened.shown.tiers.first()
        val unchanged = ReaderBoardEdit.TierDetails(initial, initial.label, initial.caption, initial.colorLight, initial.colorDark)
        reader.personalBoard.edit(unchanged, "en")
        reader.personalBoard.edit(ReaderBoardEdit.Catalogue(emptyList()), "en")
        assertNull(copies.saved)
        reader.personalBoard.edit(unchanged.copy(label = "Favourites", dark = "#123456"), "en")
        assertEquals(ListNotice.OpenBoard(42, focusTierId = 900), reader.listNotices.firstWithin { it is ListNotice.OpenBoard })
        val edited = requireNotNull(copies.saved)
        assertEquals("Favourites", edited.tiers.first().label)
        assertEquals("#123456", edited.tiers.first().colorDark)
        assertEquals(initial.colorLight, edited.tiers.first().colorLight)
        assertEquals(opened.shown.tiers.map { row -> row.items.map { it.title } }, edited.tiers.map { row -> row.items.map { it.title } })
        val again = viewModel(community = community, tiers = copies)
        val reopened = again.state.firstWithin { it is CommunityListUiState.Success } as CommunityListUiState.Success
        assertEquals(42L, reopened.savedId)
        again.personalBoard.edit(ReaderBoardEdit.Catalogue(listOf(PoolItemDraft("Another film", null))), "en")
        assertEquals(ListNotice.OpenBoard(42, focusPoolCardId = 2000), again.listNotices.firstWithin { it is ListNotice.OpenBoard })
        assertEquals("Another film", requireNotNull(copies.saved).tiers.single { it.isPool }.items.first().title)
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
        reader.personalBoard.edit(ReaderBoardEdit.RemoveTier(row), "en")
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
        reopenedReader.personalBoard.edit(ReaderBoardEdit.RemoveTier(row), "en")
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
        val picked = listOf(PoolItemDraft("X", null), PoolItemDraft("Y", null))
        reader.personalBoard.edit(ReaderBoardEdit.Catalogue(picked), "en")
        assertEquals(ListNotice.OpenBoard(42, focusPoolCardId = 2000), reader.listNotices.firstWithin { it is ListNotice.OpenBoard })
        val board = requireNotNull(copies.saved)
        assertEquals(item.title, board.tiers.first().items.single().title)
        val old = opened.mine.tiers.single { it.isPool }.items.filterNot { it.id == item.id }
        assertEquals(listOf("X", "Y") + old.map { it.title }, board.tiers.single { it.isPool }.items.map { it.title })
        assertEquals(1, copies.created)
        assertTrue(community.shownRankings.isEmpty())
    }

    private val signedIn = FakeAccountRepository(Account.SignedIn(email = "ann@example.com", photoUrl = null))

    private fun viewModel(community: CommunityRepository, tiers: TierRepository, accounts: FakeAccountRepository = FakeAccountRepository()) =
        CommunityListViewModel(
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
        saved = board.copy(tiers = board.tiers.map { if (it.isPool) it.copy(items = additions + it.items) else it })
        return additions.map { it.id }
    }
}
