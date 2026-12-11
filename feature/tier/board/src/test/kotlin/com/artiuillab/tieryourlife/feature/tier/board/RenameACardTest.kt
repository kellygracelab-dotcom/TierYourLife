package com.artiuillab.tieryourlife.feature.tier.board

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.InMemoryBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.LocalBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.LocalWindowShape
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.feature.tier.board.components.previewTierList
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Rename in a card's sheet on one's own board, none on someone else's (rename brief 11.12). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp")
class RenameACardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val renames = mutableListOf<String>()
    private val cardRenames = mutableListOf<Pair<Long, String>>()

    private fun show(shape: WindowShape = WindowShape.of(411.dp, 891.dp), reader: Boolean = false) {
        composeRule.setContent {
            CompositionLocalProvider(LocalWindowShape provides shape, LocalBoardLayoutMemory provides InMemoryBoardLayoutMemory()) {
                TierYourLifeTheme {
                    TierDetailScreenContent(
                        state = TierDetailUiState.Success(previewTierList),
                        actions = TierDetailActions(
                            onRenameList = { renames += it },
                            onRenameItem = { id, name -> cardRenames += id to name },
                            onPlay = if (reader) ({}) else null,
                        ),
                        readOnly = reader,
                        onReaderMoreClick = if (reader) ({}) else null,
                    )
                }
            }
        }
    }

    @Test
    fun ownBoard_offersRename() {
        show()
        composeRule.onNodeWithTag(TierDetailTestTags.tile(1)).performTouchInput { doubleClick() }
        composeRule.onNodeWithTag(TierDetailTestTags.MOVE_SHEET_RENAME).assertExists()
    }

    @Test
    fun someoneElsesBoard_offersNoRename() {
        show(reader = true)
        composeRule.onNodeWithTag(TierDetailTestTags.tile(1)).performTouchInput { doubleClick() }
        composeRule.onNodeWithTag(TierDetailTestTags.MOVE_SHEET).assertExists()
        composeRule.onNodeWithTag(TierDetailTestTags.MOVE_SHEET_RENAME).assertDoesNotExist()
        composeRule.onNodeWithTag(TierDetailTestTags.MENU_RENAME).assertDoesNotExist()
    }
}
