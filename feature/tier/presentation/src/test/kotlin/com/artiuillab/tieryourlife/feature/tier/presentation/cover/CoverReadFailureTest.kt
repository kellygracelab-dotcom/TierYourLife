package com.artiuillab.tieryourlife.feature.tier.presentation.cover

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.LocalWindowShape
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.core.theme.ui.COVER_BACK_TAG
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListSummary
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.FakeTierRepository
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.TierListsUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Codex AU11: a board the cover could not read left an empty pane with no way on. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w384dp-h399dp-300dpi")
class CoverReadFailureTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val board = TierList(
        id = 7,
        title = "Films",
        tiers = listOf(Tier(10, "S", "#C06A25", "#E9A867", listOf(TierItem(id = 70, title = "Alien", imageUrl = null)))),
    )
    private val lists = TierListsUiState.Success(
        lists = listOf(TierListSummary(id = 7, title = "Films", tiers = emptyList())),
        totalListCount = 1,
        rankedCount = 1,
    )

    private enum class Read { Fails, Works, Gone }

    private class Boards(base: TierList, @Volatile var next: Read) : TierRepository by FakeTierRepository(base) {
        private val stored = base

        override suspend fun getTierListById(id: Long): TierList? = when (next) {
            Read.Fails -> throw IllegalStateException("read failed")
            Read.Works -> stored
            Read.Gone -> null
        }
    }

    private fun show(boards: Boards, onBack: () -> Unit = {}) {
        val model = CoverBoardViewModel(boards)
        composeRule.setContent {
            TierYourLifeTheme {
                CompositionLocalProvider(LocalWindowShape provides WindowShape.Cover) {
                    CoverListPane(state = lists, listId = 7, onBack = onBack, onOpenList = {}, onHandOff = {}, boardModel = model)
                }
            }
        }
    }

    @Test
    fun coverBoardReadFailureShowsRecovery_andTheBoardOnASuccessfulRetry() {
        val boards = Boards(board, Read.Fails)
        var back = 0
        show(boards, onBack = { back++ })

        composeRule.onNodeWithTag(CoverTestTags.READ_FAILED).assertExists()
        composeRule.onNodeWithTag(CoverTestTags.RETRY_READ).assertExists()

        boards.next = Read.Works
        composeRule.onNodeWithTag(CoverTestTags.RETRY_READ).performClick()
        composeRule.waitUntil(5_000) { composeRule.onAllNodes(hasTestTag(CoverTestTags.LIST)).fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithTag(CoverTestTags.card(70)).assertExists()
        composeRule.onNodeWithTag(CoverTestTags.READ_FAILED).assertDoesNotExist()
        assertEquals(0, back)
    }

    @Test
    fun aFailedRead_stillHasTheWayBack() {
        var back = 0
        show(Boards(board, Read.Fails), onBack = { back++ })

        composeRule.onNodeWithTag(CoverTestTags.READ_FAILED).assertExists()
        composeRule.onNodeWithTag(COVER_BACK_TAG).performClick()
        assertEquals(1, back)
    }

    @Test
    fun aRetryThatFindsTheBoardGone_goesBackToTheLists() {
        val boards = Boards(board, Read.Fails)
        var back = 0
        show(boards, onBack = { back++ })

        composeRule.onNodeWithTag(CoverTestTags.READ_FAILED).assertExists()
        boards.next = Read.Gone
        composeRule.onNodeWithTag(CoverTestTags.RETRY_READ).performClick()
        composeRule.waitUntil(5_000) { back == 1 }
    }
}
