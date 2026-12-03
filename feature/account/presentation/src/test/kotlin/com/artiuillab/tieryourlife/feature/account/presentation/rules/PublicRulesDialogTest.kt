package com.artiuillab.tieryourlife.feature.account.presentation.rules

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.account.domain.repository.PUBLIC_RULES_VERSION
import com.artiuillab.tieryourlife.feature.account.domain.repository.PublicRulesConsent
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Codex AD08: the rules come up over whatever screen waits for them, and the answer goes back to the action that waited. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-port-xhdpi")
class PublicRulesDialogTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private class Consent : PublicRulesConsent {
        override val asking = MutableStateFlow<String?>(PUBLIC_RULES_VERSION)
        val answers = mutableListOf<Boolean>()
        var attached = 0

        override fun answer(accepted: Boolean) {
            answers += accepted
            asking.value = null
        }

        override fun attach(): AutoCloseable {
            attached++
            return AutoCloseable { attached-- }
        }
    }

    private val consent = Consent()

    private fun show() = composeRule.setContent { TierYourLifeTheme { PublicRulesHost(consent) } }

    @Test
    fun theRulesAreShown_andAcceptingAnswersOnce() {
        show()

        composeRule.onNodeWithText("Rules for what you post on TierYourLife").assertExists()
        composeRule.onNodeWithText("No spam, scams or impersonation.").assertExists()
        assertEquals(1, consent.attached)
        composeRule.onNodeWithTag(PublicRulesTestTags.ACCEPT).performClick()

        assertEquals(listOf(true), consent.answers)
        composeRule.onNodeWithTag(PublicRulesTestTags.DIALOG).assertDoesNotExist()
    }

    @Test
    fun notNow_declines() {
        show()

        composeRule.onNodeWithTag(PublicRulesTestTags.DECLINE).performClick()

        assertEquals(listOf(false), consent.answers)
    }

    @Test
    fun nothingWaiting_showsNothing() {
        consent.asking.value = null
        show()

        composeRule.onNodeWithTag(PublicRulesTestTags.DIALOG).assertDoesNotExist()
        assertEquals(1, consent.attached)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun publicRules_light() {
        show()
        composeRule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/public_rules_light.png", roborazziOptions = OPTIONS)
    }

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))
    }
}
