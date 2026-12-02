package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Codex AU06: a list that is gone offers the way back, a failure that may pass offers another try. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-xhdpi")
class ListTroubleTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun goneListOffersReturnAndTemporaryFailureOffersRetry() {
        var state: CommunityListUiState by mutableStateOf(CommunityListUiState.Gone)
        var backs = 0
        var retries = 0
        composeRule.setContent {
            TierYourLifeTheme {
                CommunityListScreenContent(
                    state = state,
                    onBack = { backs++ },
                    onMoveItem = { _, _, _ -> },
                    onSave = {},
                    onRetry = { retries++ },
                )
            }
        }

        // Neutral: it does not say why the list went.
        composeRule.onNodeWithText("This list isn't available anymore").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").assertDoesNotExist()
        composeRule.onNodeWithTag(CommunityListTestTags.GONE_BACK).performClick()
        composeRule.runOnIdle { assertEquals(1 to 0, backs to retries) }

        state = CommunityListUiState.Error
        composeRule.onNodeWithTag(CommunityListTestTags.GONE_BACK).assertDoesNotExist()
        composeRule.onNodeWithText("Try again").performClick()
        composeRule.runOnIdle { assertEquals(1 to 1, backs to retries) }
    }
}
