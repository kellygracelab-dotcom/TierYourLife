package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarState
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** With the header folded the name is still a tap away: the header opens and the cursor waits at the name's end (rename brief 11.12). */
@OptIn(ExperimentalMaterial3Api::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h1005dp-normal-long-notround-port-420dpi-keyshidden-nonav")
class FoldedTitleRenameTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val renames = mutableListOf<String>()
    private val state = TopAppBarState(-Float.MAX_VALUE, 0f, 0f)
    private var settings = 0

    private fun showFolded(renames: Boolean = true, title: String = "Studio Ghibli films") {
        composeRule.setContent {
            TierYourLifeTheme {
                OwnBoardTopBar(
                    title = title,
                    counts = "12 cards",
                    state = state,
                    onBack = {},
                    onMoreClick = { settings++ },
                    onRenameList = if (renames) ({ this.renames += it }) else null,
                    play = null,
                    publish = null,
                )
            }
        }
        composeRule.runOnIdle { state.heightOffset = state.heightOffsetLimit }
        composeRule.waitForIdle()
    }

    private fun typeTheName() {
        composeRule.runOnIdle { assertEquals(0f, state.collapsedFraction, 0f) }
        val field = composeRule.onNodeWithTag(TierDetailTestTags.HEADER_TITLE)
        field.assertIsFocused()
        field.assert(SemanticsMatcher("cursor at the end") { it.config[SemanticsProperties.TextSelectionRange].start == "Studio Ghibli films".length })
        field.performTextReplacement("Ghibli, ranked")
        field.performImeAction()
        composeRule.waitForIdle()
        assertEquals(listOf("Ghibli, ranked"), renames)
    }

    @Test
    fun aTapOnTheFoldedName_opensTheHeader_andTheName() {
        showFolded()
        composeRule.onNodeWithTag(TierDetailTestTags.FOLDED_TITLE)
            .assert(SemanticsMatcher("says Rename list") { it.config[SemanticsActions.OnClick].label == "Rename list" })
            .performClick()
        typeTheName()
    }

    @Test
    fun aListWithNoName_asksForOne_andIsStillSaidByWhatItIsCalled() {
        showFolded(title = "Untitled list")
        composeRule.onNodeWithTag(TierDetailTestTags.FOLDED_TITLE)
            .assertTextEquals("Name your list")
            .assertContentDescriptionEquals("Untitled list")
    }

    @Test
    fun renameInTheMenu_opensTheFoldedHeader_too() {
        showFolded()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithTag(TierDetailTestTags.MENU_RENAME).performClick()
        typeTheName()
        assertEquals(0, settings)
    }

    @Test
    fun someoneElsesName_folded_isOnlyRead() {
        showFolded(renames = false)
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithTag(TierDetailTestTags.MENU_RENAME).assertDoesNotExist()
        assertEquals(1, settings)
    }
}
