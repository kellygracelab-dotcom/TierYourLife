package com.artiuillab.tieryourlife.feature.tier.board

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.feature.tier.board.components.previewTierList
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * QA A-Z3: Delete list on a published list, offline, said nothing. The board
 * heard "kept, not deleted" only once List settings closed, and List settings
 * is where Delete list is.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class SettingsSaysWhatHappenedTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun aListKeptPublic_isSaidOnListSettings() {
        val messages = Channel<UserMessage>(Channel.BUFFERED)
        composeRule.setContent {
            TierYourLifeTheme(darkTheme = false) {
                TierDetailScreenContent(
                    state = TierDetailUiState.Success(previewTierList.copy(publishedId = "p")),
                    userMessages = messages.receiveAsFlow(),
                )
            }
        }
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithTag(TierDetailTestTags.MENU_SETTINGS).performClick()
        composeRule.onNodeWithTag(TierDetailTestTags.LIST_SETTINGS_SCREEN).assertExists()

        messages.trySend(UserMessage.PublishedListStillPublic)

        composeRule.mainClock.advanceTimeBy(SNACKBAR_IN_MS)
        composeRule.onRoot().captureRoboImage(
            "src/test/screenshots/settings_list_kept_public.png",
            roborazziOptions = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F)),
        )
        composeRule.onNode(hasText("Kept, not deleted", substring = true)).assertExists()
        composeRule.onNodeWithTag(TierDetailTestTags.LIST_SETTINGS_SCREEN).assertExists()
    }

    private companion object {
        const val SNACKBAR_IN_MS = 1_000L
    }
}
