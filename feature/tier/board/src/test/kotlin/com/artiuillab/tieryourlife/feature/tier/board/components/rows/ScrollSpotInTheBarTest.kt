package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Codex review 22.12, point 1: the fast scroll's place is said in the bar, and the title comes back after. */
@OptIn(ExperimentalMaterial3Api::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp")
class ScrollSpotInTheBarTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val spot = mutableStateOf<BoardScrollSpot?>(null)
    private val a = Tier(id = 2, label = "A", colorLight = "#FFBF7F", colorDark = "#E0A060", items = emptyList())

    @Test
    fun ownBoard_saysTheTierAndRowWhileScrolling_thenItsTitleAgain() {
        composeRule.setContent {
            TierYourLifeTheme {
                CompositionLocalProvider(LocalBoardScrollSpot provides spot) {
                    OwnBoardTopBar(
                        title = "Movies I've watched",
                        counts = "265 cards",
                        state = TopAppBarState(-1000f, -1000f, 0f),
                        onBack = {},
                        onMoreClick = {},
                        onRenameList = {},
                        play = null,
                        publish = null,
                    )
                }
            }
        }
        composeRule.onNodeWithTag(TierDetailTestTags.SCROLL_SPOT).assertDoesNotExist()

        composeRule.runOnIdle { spot.value = BoardScrollSpot(a, line = 3, lines = 6) }
        composeRule.onNodeWithTag(TierDetailTestTags.SCROLL_SPOT).assertIsDisplayed()
        composeRule.onNodeWithText("Row 3 of 6").assertIsDisplayed()
        composeRule.onNodeWithText("A").assertIsDisplayed()

        composeRule.runOnIdle { spot.value = null }
        composeRule.onNodeWithTag(TierDetailTestTags.SCROLL_SPOT).assertDoesNotExist()
    }

    @Test
    fun oneRowBar_putsThePlaceWhereTheTitleWas() {
        composeRule.setContent {
            TierYourLifeTheme {
                CompositionLocalProvider(LocalBoardScrollSpot provides spot) {
                    TierScreenTopBar(title = "Monster Energy", onBack = {}, onMoreClick = {}, readOnly = true)
                }
            }
        }
        composeRule.onNodeWithText("Monster Energy").assertIsDisplayed()

        composeRule.runOnIdle { spot.value = BoardScrollSpot(a, line = 1, lines = 2) }
        composeRule.onNodeWithText("Row 1 of 2").assertIsDisplayed()
        composeRule.onNodeWithText("Monster Energy").assertDoesNotExist()
    }
}
