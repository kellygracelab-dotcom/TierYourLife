package com.artiuillab.tieryourlife.feature.tier.board

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.board.components.previewTierList
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.TierListSettingsScreenContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

/** Danylo, 01.01.2027, on a Flip6: Samsung's share window hides the status bar, and the screen behind it jumped up. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class StatusBarHiddenTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun staysInPlace(tag: String, content: @Composable () -> Unit) {
        composeRule.setContent { TierYourLifeTheme { content() } }
        bars(shown = true)
        val before = headerAnd(tag)
        assertTrue("the header starts under the status bar", before.first().top >= STATUS_BAR_DP.dp)

        bars(shown = false)
        assertEquals("while the bar is hidden", before, headerAnd(tag))
        bars(shown = true)
        assertEquals("once it is back", before, headerAnd(tag))
    }

    private fun bars(shown: Boolean) {
        composeRule.runOnUiThread { composeRule.activity.fakeSystemBars(STATUS_BAR_DP, GESTURE_BAR_DP, statusShown = shown) }
        composeRule.waitForIdle()
    }

    private fun headerAnd(tag: String): List<DpRect> = listOf(
        composeRule.onNodeWithContentDescription(composeRule.activity.getString(ThemeR.string.tier_detail_content_description_back)),
        composeRule.onNodeWithTag(tag),
    ).map { it.getBoundsInRoot() }

    private val firstTier = TierDetailTestTags.tierRow(previewTierList.tiers.first().id)

    @Test fun onesOwnBoard() = staysInPlace(firstTier) { TierDetailScreenContent(state = TierDetailUiState.Success(previewTierList)) }

    @Test fun aReadersBoard() = staysInPlace(firstTier) {
        TierDetailScreenContent(state = TierDetailUiState.Success(previewTierList), readOnly = true)
    }

    @Test
    @Config(qualifiers = "w914dp-h411dp-land-xhdpi")
    fun aBoardHeldSideways() = staysInPlace(firstTier) { TierDetailScreenContent(state = TierDetailUiState.Success(previewTierList)) }

    @Test fun listSettings() = staysInPlace(TierDetailTestTags.SETTINGS_PUBLISH) {
        TierListSettingsScreenContent(list = previewTierList, onBack = {}, onAddTier = { _, _, _, _ -> }, onSetDisplayMode = {})
    }
}
