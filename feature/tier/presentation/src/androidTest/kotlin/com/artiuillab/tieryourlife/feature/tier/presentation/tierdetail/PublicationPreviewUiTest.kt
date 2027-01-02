package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.core.settings.ReviewMoments
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.usage.Usage
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.BasedOn
import com.artiuillab.tieryourlife.feature.community.domain.model.PublicationKind
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.community.domain.repository.Published
import com.artiuillab.tieryourlife.feature.community.domain.repository.PublishedNotes
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinkUpkeep
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinks
import com.artiuillab.tieryourlife.feature.community.domain.repository.StarterCards
import com.artiuillab.tieryourlife.feature.push.domain.FakePushAsks
import com.artiuillab.tieryourlife.feature.push.domain.FakePushSettings
import com.artiuillab.tieryourlife.feature.push.domain.PushAsks
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.domain.RecordingTierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.model.RankingChoice
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.repository.CardNotes
import com.artiuillab.tieryourlife.feature.tier.domain.repository.UploadAllowance
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BoardSync
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PublicationPreviewUiTest {
    private val ownLink = OwnLinkViewModel(RankingLinks.None, RankingLinkUpkeep.None)

    @get:Rule val compose = createComposeRule()
    private lateinit var vm: TierDetailViewModel
    private val posted = mutableListOf<TierList>()

    @After fun stop() {
        if (::vm.isInitialized) vm.viewModelScope.cancel()
    }

    // The bar's button says beforehand what will happen, so it goes at once: no panel to confirm.
    @Test fun theRankingGoesOutFromTheButtonAtOnce_withNoPanelToConfirm() {
        val boards = show(PublicationKind.Ranking("original", 123))
        compose.runOnIdle { vm.setPublic(true) }
        compose.waitUntil(5_000) { posted.isNotEmpty() || boards.publishedIds.isNotEmpty() || boards.rankings.isNotEmpty() }
        compose.onNodeWithTag("publication_preview").assertDoesNotExist()
    }

    // SPEC 14.11 п.4: somebody else's list does not go out as a separate list.
    @Test fun aChangedCopyIsNotPublishedAsASeparateList() {
        val boards = show(PublicationKind.NewList(BasedOn("original", "Original", "Author"), sourceVersion = 123))
        compose.runOnIdle { vm.setPublic(true) }
        compose.onNodeWithTag("publication_error").assertIsDisplayed()
        compose.onNodeWithTag("publication_preview").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(PublishError.RankInstead, vm.publicationState.value.error)
            assertTrue(posted.isEmpty())
            assertTrue(boards.publishedIds.isEmpty())
        }
    }

    private fun show(kind: PublicationKind): RecordingTierRepository {
        val board = TierList(
            1, "My copy",
                listOf(
                Tier(10, "S", "#E8A0A0", "#824848", List(3) { TierItem(it.toLong(), "Card $it", null, sourceIndex = it) }),
                Tier(11, "Unranked", "#DDDDDD", "#444444", emptyList(), isPool = true),
            ),
            category = "other", uid = "my-copy", takenFrom = "original", originVersion = 123, rankingChoice = RankingChoice.Private,
        )
        val boards = RecordingTierRepository(boards = listOf(board))
        val accounts = FakeAccountRepository().apply { accounts.value = Account.SignedIn("demo@example.com", null, uid = "demo") }
        val service = object : FakeCommunityRepository() {
            override suspend fun classifyPublication(list: TierList) = Result.success(kind)
            override suspend fun publish(list: TierList): Result<Published> {
                posted += list
                return Result.success(Published("independent", "snapshot"))
            }
        }
        compose.runOnUiThread {
            vm = TierDetailViewModel(
            boards, service, accounts, SavedStateHandle(mapOf("tierListId" to 1L)),
            BoardSync.None, ReviewMoments.None, UploadAllowance.None, Usage.None, FakeAppPreferences(), null, PushAsks.None, OwnCardWords(NoNotes, Usage.None), PublishedNotes.None,
        )
        }
        val links = OriginalLinkViewModel(FakeAppPreferences())
        lateinit var asks: PushAskViewModel
        compose.runOnUiThread { asks = PushAskViewModel(FakePushSettings(), FakePushAsks(), Usage.None) }
        val none = object : StarterCards {
            override suspend fun listFor(section: String) = null
        }
        val starters = StarterCardsViewModel(boards, none, FakeAppPreferences(), Usage.None)
        compose.setContent {
            TierYourLifeTheme { TierDetailScreen(onBack = {}, viewModel = vm, originalLinks = links, pushAsks = asks, starterCards = starters, ownLink = ownLink) }
        }
        compose.waitUntil(5_000) { vm.screen.value.board is TierDetailUiState.Success }
        return boards
    }
}

private object NoNotes : CardNotes {
    override suspend fun keep(itemId: Long, text: String, seen: String) = text
    override suspend fun any() = false
}
