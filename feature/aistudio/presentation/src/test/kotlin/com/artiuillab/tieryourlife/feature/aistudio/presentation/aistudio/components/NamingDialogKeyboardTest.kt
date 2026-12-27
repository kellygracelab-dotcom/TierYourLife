package com.artiuillab.tieryourlife.feature.aistudio.presentation.aistudio.components

import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.aistudio.presentation.aistudio.AiStudioTestTags
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
class NamingDialogKeyboardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var keyboard: InputConnection? = null

    /** The keyboard opens by itself and marks the last word as its own, which may come right after the tap on Clear. */
    @Test
    fun aKeyboardStillOpening_doesNotBringTheClearedNameBack() {
        composeRule.setContent {
            InterceptPlatformTextInput({ request, _ ->
                keyboard = request.createInputConnection(EditorInfo())
                awaitCancellation()
            }) {
                TierYourLifeTheme { NamingDialogContent(imageUri = "", prompt = "A neon-lit Tokyo street in the rain", onDismiss = {}, onSave = {}) }
            }
        }
        composeRule.waitUntil(5_000) { keyboard != null }
        val clear = composeRule.onNodeWithTag(AiStudioTestTags.CLEAR_NAME).fetchSemanticsNode().config[SemanticsActions.OnClick].action!!

        composeRule.runOnUiThread {
            clear()
            keyboard!!.setComposingRegion(29, 33)
        }

        val name = composeRule.onNodeWithTag(AiStudioTestTags.NAME_FIELD).fetchSemanticsNode().config[SemanticsProperties.EditableText]
        assertEquals("", name.text)
        composeRule.onNodeWithTag(AiStudioTestTags.ADD).assertIsNotEnabled()
    }
}
