package com.artiuillab.tieryourlife.feature.tier.board

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextRange
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.RenameCardDialog
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Rename card as on the website (rename brief 11.12). Robolectric's default
 * window: at a phone's density a dialog here never settles, the old manual
 * entry one included; the whole path from the sheet runs in TierDetailMoveSheetTest.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RenameCardDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val saved = mutableListOf<String>()

    @Test
    fun theDialog_selectsTheName_andSavesNoEmptyOne() {
        composeRule.setContent { TierYourLifeTheme { RenameCardDialog("Akira", onDismiss = {}, onSave = { saved += it }) } }
        val field = composeRule.onNodeWithTag(TierDetailTestTags.RENAME_CARD_FIELD)
        field.assertIsFocused()
        field.assert(SemanticsMatcher("all selected") { it.config[SemanticsProperties.TextSelectionRange] == TextRange(0, 5) })
        field.performTextReplacement("  ")
        composeRule.onNodeWithTag(TierDetailTestTags.RENAME_CARD_SAVE).assertIsNotEnabled()
        field.performTextReplacement("Akira (1988)")
        composeRule.onNodeWithTag(TierDetailTestTags.RENAME_CARD_SAVE).performClick()
        composeRule.runOnIdle { assertEquals(listOf("Akira (1988)"), saved) }
    }
}
