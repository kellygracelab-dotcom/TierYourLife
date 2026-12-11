package com.artiuillab.tieryourlife.feature.tier.board

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.InMemoryBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.LocalBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.LocalWindowShape
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.feature.tier.board.components.previewTierList
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Danylo 11.12, "can't rename": the board's name and its cards, on a phone held upright (Designer, rename brief 11.12). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = FLIP_UPRIGHT)
class RenameOnAPhoneTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val renames = mutableListOf<String>()
    private val cardRenames = mutableListOf<Pair<Long, String>>()

    private fun show(shape: WindowShape = WindowShape.of(411.dp, 1005.dp), reader: Boolean = false) {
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

    private fun typeTheName() {
        composeRule.onNodeWithTag(TierDetailTestTags.HEADER_TITLE).assertIsFocused()
        composeRule.onNodeWithTag(TierDetailTestTags.HEADER_TITLE).performTextReplacement("Autumn films")
        composeRule.onNodeWithTag(TierDetailTestTags.HEADER_TITLE).performImeAction()
        composeRule.waitForIdle()
        assertEquals(listOf("Autumn films"), renames)
    }

    @Test
    fun aFlipOpenUpright_renamesByATapOnTheName() {
        show()
        composeRule.onNodeWithTag(TierDetailTestTags.HEADER_TITLE).performClick()
        typeTheName()
    }

    @Test
    @Config(qualifiers = "w360dp-h780dp-normal-long-notround-port-xxhdpi-keyshidden-nonav")
    fun aNarrowPhone_renamesByATapOnTheName() {
        show(WindowShape.of(360.dp, 780.dp))
        composeRule.onNodeWithTag(TierDetailTestTags.HEADER_TITLE).performClick()
        typeTheName()
    }

    @Test
    fun theMenu_renamesFirst() {
        show()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithTag(TierDetailTestTags.MENU_RENAME).performClick()
        typeTheName()
    }

    @Test
    fun theMenu_stillLeadsToListSettings() {
        show()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithTag(TierDetailTestTags.MENU_SETTINGS).performClick()
        composeRule.onNodeWithTag(TierDetailTestTags.LIST_SETTINGS_SCREEN).assertExists()
    }
}

private const val FLIP_UPRIGHT = "w411dp-h1005dp-normal-long-notround-port-420dpi-keyshidden-nonav"
