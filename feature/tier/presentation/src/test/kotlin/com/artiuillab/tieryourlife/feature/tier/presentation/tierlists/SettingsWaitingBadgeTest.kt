package com.artiuillab.tieryourlife.feature.tier.presentation.tierlists

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.ui.HomeTopBar
import com.artiuillab.tieryourlife.core.theme.ui.LocalAdminWaiting
import com.artiuillab.tieryourlife.core.theme.ui.WAITING_BADGE
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Claude Design 11.12: what waits for staff sits on the Settings button, seen without opening anything. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-xhdpi")
class SettingsWaitingBadgeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun bar(waiting: Int) = composeRule.setContent {
        TierYourLifeTheme {
            CompositionLocalProvider(LocalAdminWaiting provides waiting) {
                HomeTopBar(onSearchClick = {}, onSettingsClick = {})
            }
        }
    }

    @Test
    fun somethingWaiting_isOnTheButton_andSaidWithIt() {
        bar(3)

        composeRule.onNodeWithContentDescription("Settings, 3 waiting").assertIsDisplayed()
        composeRule.onNode(hasTestTag(WAITING_BADGE), useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun pastNinetyNine_staysSmall() {
        bar(250)

        composeRule.onNodeWithContentDescription("Settings, 250 waiting").assertIsDisplayed()
        composeRule.onNode(hasTestTag(WAITING_BADGE), useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun nothingWaiting_isJustSettings() {
        bar(0)

        composeRule.onNodeWithContentDescription("Settings").assertIsDisplayed()
        composeRule.onNode(hasTestTag(WAITING_BADGE), useUnmergedTree = true).assertDoesNotExist()
    }
}
