package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** CT-006: a card let go on one's own list, opened from Community, says where it moves instead of flying back unexplained. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi")
class OwnListDropTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val films = TierList(
        id = 0,
        title = "Films",
        tiers = listOf(
            Tier(id = 1, label = "S", colorLight = "#B03A32", colorDark = "#F1948C", items = (1L..7L).map { TierItem(it, "Film $it", null) }),
            Tier(id = 2, label = "A", colorLight = "#C77B2B", colorDark = "#F0B27A", items = (8L..9L).map { TierItem(it, "Film $it", null) }),
        ),
    )

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun aCardLetGoOnMyOwnList_saysItMovesOnItsBoard_andOpensIt() {
        val notices = Channel<ListNotice>(Channel.BUFFERED)
        val opened = mutableListOf<ListNotice.OpenBoard>()
        val own = CommunityListUiState.Success(list = films, authorName = "Danylo", authorUid = "me", own = true, ownBoardId = 12, fromBoard = true, ownBoardLookedUp = true)
        composeRule.setContent {
            TierYourLifeTheme(darkTheme = true) {
                CommunityListScreenContent(
                    state = own,
                    onBack = {},
                    onMoveItem = { _, _, _ -> notices.trySend(ListNotice.MovesOnItsBoard) },
                    onSave = {},
                    onRetry = {},
                    listNotices = notices.receiveAsFlow(),
                    onOpenBoard = { opened += it },
                )
            }
        }
        val from = composeRule.onNodeWithTag(TierDetailTestTags.tile(7)).fetchSemanticsNode().boundsInRoot.center
        val to = composeRule.onNodeWithTag(TierDetailTestTags.tile(1)).fetchSemanticsNode().boundsInRoot.center
        composeRule.onRoot().performTouchInput {
            down(from)
            advanceEventTime(600)
            moveTo(from + Offset(2f, 0f))
            moveTo(to)
            up()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Your list changes on its board, not on this page.").assertExists()
        captureScreenRoboImage("src/test/screenshots/own_list_moves_on_its_board_dark.png", roborazziOptions = OPTIONS)
        composeRule.onNodeWithText("Open board").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(ListNotice.OpenBoard(12)), opened)
    }

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))
    }
}
