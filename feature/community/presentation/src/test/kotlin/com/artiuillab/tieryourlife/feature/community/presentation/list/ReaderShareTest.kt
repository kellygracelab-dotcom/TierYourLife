package com.artiuillab.tieryourlife.feature.community.presentation.list

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.community.domain.model.PlacingVersion
import com.artiuillab.tieryourlife.feature.community.domain.model.Ranking
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinks
import com.artiuillab.tieryourlife.feature.tier.board.share.OwnLinkActions
import com.artiuillab.tieryourlife.feature.tier.board.share.OwnRankingLink
import com.artiuillab.tieryourlife.feature.tier.board.share.ShareTestTags
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Share on somebody's list: the link to one's own placing is offered while that is what the page shows. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-mdpi")
class ReaderShareTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun board(vararg placed: TierItem) = TierList(
        id = 0, title = "Films",
        tiers = listOf(
            Tier(0, "S", "#B03A32", "#F1948C", placed.toList()),
            Tier(-1, "Unranked", "#DAD7E0", "#46464F", listOf(TierItem(2, "Lady Bird", null, sourceIndex = 1)), isPool = true),
        ),
    )

    private val moonlight = TierItem(1, "Moonlight", null, sourceIndex = 0)
    private val theirs = CommunityListUiState.Success(list = board(moonlight), mine = board(), authorName = "Olena", authorUid = "olena", listId = "films", version = 7)
    private val mine = theirs.copy(mine = board(moonlight), arranged = true, showing = Showing.Mine)

    private val sent = mutableListOf<Pair<String, TierList>>()
    private val links = object : RankingLinks by RankingLinks.None {
        override suspend fun has(listId: String) = false
        override suspend fun share(board: TierList, listId: String, from: PlacingVersion): Result<String> {
            sent += listId to board
            return Result.success("https://tieryourlife.com/r/abc")
        }
        override suspend fun turnOff(listId: String) = Result.success(Unit)
    }
    private var signIns = 0

    private fun open(state: CommunityListUiState.Success) {
        composeRule.setContent {
            TierYourLifeTheme {
                val scope = rememberCoroutineScope()
                val link = remember { OwnRankingLink(links, scope) }
                val ownLink = OwnLinkActions(
                    link, signedIn = state.signedIn,
                    onOpened = { link.opened(state.listId, PlacingVersion.Draft()) },
                    onShare = { link.share(state.listId, PlacingVersion.Draft()) { send -> send(state.mine) } },
                    onTurnOff = {}, onSignIn = { signIns++ },
                )
                CommunityListScreenContent(state = state, onBack = {}, onMoveItem = { _, _, _ -> }, onSave = {}, onRetry = {}, ownLink = ownLink)
            }
        }
        composeRule.onNodeWithTag(CommunityListTestTags.MORE).performClick()
        composeRule.onNodeWithTag("reader_menu_share").performClick()
    }

    private fun sentText(): String? {
        val app = shadowOf(ApplicationProvider.getApplicationContext<Application>())
        var chooser: Intent? = null
        composeRule.waitUntil(5_000) {
            chooser = chooser ?: app.nextStartedActivity
            chooser != null
        }

        @Suppress("DEPRECATION")
        return chooser!!.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!.getStringExtra(Intent.EXTRA_TEXT)
    }

    @Test
    fun mine_isSharedByItsOwnLink_unsavedAndAsAGuest() {
        open(mine)
        composeRule.onNodeWithText("Opens the list without your ranking").assertExists()
        composeRule.onNodeWithTag(ShareTestTags.SHARE_LINK).performClick()
        assertEquals("My S tier: Moonlight. What’s yours?\nhttps://tieryourlife.com/r/abc", sentText())
        assertEquals(listOf("films" to mine.mine), sent)
        composeRule.onNodeWithTag(ShareTestTags.SHARE_LINK).assertDoesNotExist()
    }

    @Test
    fun theirsOnThePage_offersOnlyTheList() {
        open(mine.copy(showing = Showing.Theirs))
        composeRule.onNodeWithText("The recipient will open the original list.").assertExists()
        composeRule.onNodeWithText("Share this list").assertExists()
        composeRule.onNodeWithTag(ShareTestTags.SHARE_LINK).performClick()
        assertEquals("Films\nhttps://tieryourlife.com/l/films", sentText())
        assertEquals(emptyList<Any>(), sent)
    }

    @Test
    fun theirPicture_hasTheListsAddress_andTheNameOfWhoPlacedTheRows() {
        val another = Ranking("ira", "Ira", null, listOf(0), listOf("S"), 0)
        fun told(state: CommunityListUiState.Success) = with(state.sharedRows) { Triple(list.publishedId, placedBy, mine) }

        assertEquals(Triple("films", "Olena", false), told(theirs))
        assertEquals(Triple("films", null, false), told(theirs.copy(editorial = true)))
        assertEquals(Triple("films", null, false), told(theirs.copy(anonymous = true)))
        assertEquals(Triple("films", null, false), told(theirs.copy(chosenRanking = another)))
        assertEquals(Triple("films", "Olena", true), told(theirs.copy(own = true)))
        assertEquals(Triple(null, null, true), told(mine))
        assertEquals("films", mine.sharedRows.list.takenFrom)
    }

    @Test
    fun nothingPlacedYet_hasNoLinkOfItsOwn() {
        open(mine.copy(mine = board()))
        composeRule.onNodeWithTag(ShareTestTags.SHARE_LINK).assertDoesNotExist()
        composeRule.onNodeWithTag(ShareTestTags.ORIGINAL_LINK).assertExists()
    }

    @Test
    fun aGuestWithACardOfTheirOwn_signsInFirst() {
        open(mine.copy(mine = board(moonlight, TierItem(-2, "My film", null))))
        composeRule.onNodeWithTag(ShareTestTags.SHARE_LINK).performClick()
        assertEquals(1, signIns)
        assertEquals(emptyList<Any>(), sent)
    }
}
