package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import androidx.lifecycle.SavedStateHandle
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateReview
import com.artiuillab.tieryourlife.feature.community.domain.repository.Published
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.domain.model.ListCategory
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** What staff make of a published list, as its author's board says it: approval before the feed, an Update held. */
class PublishedStandingTest {

    @get:Rule
    val main = MainDispatcherRule()

    // Danylo, 29.11: an Update of a list people see may wait for staff, who may refuse it with a reason.
    @Test
    fun anUpdateHeldForStaff_saysSo_andARefusalsReason_showsUntilPublishedAgain() = runBlocking {
        val preferences = FakeAppPreferences()
        val held = FakeCommunityRepositoryForDetail(publishResult = Result.success(Published("p-1", "sent", updateUnderReview = true)))
        val accounts = FakeAccountRepository(FakeAccountRepository.signedIn)
        val viewModel = TierDetailViewModel(FakeTierRepository(listWithOneCard(), publishedId = "p-1"), held, accounts, savedStateHandle(), preferences = preferences)
        viewModel.board.firstWithin { it is TierDetailUiState.Success }
        val said = async { viewModel.userMessages.first() }

        viewModel.publishAfterPreview()
        viewModel.screen.firstWithin { !it.publish.publishing }

        assertEquals(UserMessage.Published(updated = true, updateUnderReview = true), said.await())
        assertEquals(UpdateReview.Waiting, viewModel.screen.value.publish.updateReview)
        assertEquals(setOf("p-1"), preferences.updatesUnderReview())

        // Staff refused it: the last check of what is published says why.
        preferences.setUpdatesUnderReview(emptySet())
        preferences.setRefusedUpdates(mapOf("p-1" to "Words in a card"))
        val clean = FakeCommunityRepositoryForDetail(publishResult = Result.success(Published("p-1", "sent")))
        val refused = TierDetailViewModel(FakeTierRepository(listWithOneCard(), publishedId = "p-1"), clean, accounts, savedStateHandle(), preferences = preferences)
        refused.screen.firstWithin { it.publish.updateReview == UpdateReview.Refused("Words in a card") }

        // Published again, clean: the refusal is over.
        refused.publishAfterPreview()
        refused.screen.firstWithin { it.publish.updateReview == null && !it.publish.publishing }
        assertEquals(emptyMap<String, String>(), preferences.refusedUpdates())
    }

    // Danylo, 26.11: a new list waits for approval before the feed, its link working already.
    @Test
    fun setPublic_waitingForApproval_saysSo_andTheBoardKeepsSayingItUntilApproved() = runBlocking {
        val preferences = FakeAppPreferences()
        val community = FakeCommunityRepositoryForDetail(publishResult = Result.success(Published("p-1", "sent", awaitingApproval = true)))
        val accounts = FakeAccountRepository(FakeAccountRepository.signedIn)
        val viewModel = TierDetailViewModel(FakeTierRepository(listWithOneCard()), community, accounts, savedStateHandle(), preferences = preferences)
        viewModel.board.firstWithin { it is TierDetailUiState.Success }
        val said = async { viewModel.userMessages.first() }

        viewModel.publishAfterPreview()
        viewModel.screen.firstWithin { !it.publish.publishing }

        assertEquals(UserMessage.Published(updated = false, awaitingApproval = true), said.await())
        assertTrue(viewModel.screen.value.publish.awaitingApproval)
        assertEquals(setOf("p-1"), preferences.awaitingApproval())

        // Opened again, the board says it from what the last check of what is published said.
        val reopened = TierDetailViewModel(FakeTierRepository(listWithOneCard(), publishedId = "p-1"), community, accounts, savedStateHandle(), preferences = preferences)
        reopened.screen.firstWithin { it.board is TierDetailUiState.Success && it.publish.awaitingApproval }

        preferences.setAwaitingApproval(emptySet())
        val approved = TierDetailViewModel(FakeTierRepository(listWithOneCard(), publishedId = "p-1"), community, accounts, savedStateHandle(), preferences = preferences)
        approved.board.firstWithin { it is TierDetailUiState.Success }
        assertFalse(approved.screen.value.publish.awaitingApproval)
    }

    private fun savedStateHandle(): SavedStateHandle = SavedStateHandle(mapOf("tierListId" to 1L, "startInTitleEdit" to false))

    private fun listWithOneCard(): TierList = TierList(
        id = 1,
        title = "Sci-fi films",
        category = ListCategory.FilmTv.id,
        tiers = listOf(
            Tier(
                id = 10,
                label = "Pool",
                colorLight = "#000000",
                colorDark = "#000000",
                items = listOf(TierItem(id = 100, title = "Arrival", imageUrl = null)),
                isPool = true,
            ),
        ),
    )
}
