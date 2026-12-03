package com.artiuillab.tieryourlife.feature.account.presentation.rules

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.color.ThemeColour
import com.artiuillab.tieryourlife.feature.account.domain.repository.PUBLIC_RULES_VERSION
import com.artiuillab.tieryourlife.feature.account.domain.repository.PublicRulesConsent
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    private fun show(dark: Boolean = false, colour: ThemeColour = ThemeColour.Lavender) =
        composeRule.setContent { TierYourLifeTheme(darkTheme = dark, colour = colour) { PublicRulesHost(consent) } }

    private fun rulesScrollBy(): Float =
        composeRule.onNodeWithTag(PublicRulesTestTags.RULES).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].maxValue()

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

    /** Danylo's choice A of 03.12: on a 1080×2400 phone all of it shows at once, nothing to scroll. */
    @Test
    fun onAnOrdinaryPhone_theRulesFitWhole() {
        show()

        assertEquals(0f, rulesScrollBy())
    }

    @Config(qualifiers = "en-w320dp-h640dp-port-xhdpi")
    @Test
    fun onASmallScreen_theRulesScroll_toTheLastOne() {
        show()

        assertTrue(rulesScrollBy() > 0f)
        composeRule.onNodeWithTag(PublicRulesTestTags.RULES).performScrollToNode(hasText("Report anything", substring = true))
        composeRule.onNodeWithTag(PublicRulesTestTags.ACCEPT).performClick()
        assertEquals(listOf(true), consent.answers)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun publicRules_dark() {
        show(dark = true)
        composeRule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/public_rules_dark.png", roborazziOptions = OPTIONS)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun publicRules_colour() {
        show(colour = ThemeColour.FromHue(150))
        composeRule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/public_rules_colour.png", roborazziOptions = OPTIONS)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Config(qualifiers = "en-w320dp-h640dp-port-xhdpi")
    @Test
    fun publicRules_small() {
        show(dark = true)
        composeRule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/public_rules_small.png", roborazziOptions = OPTIONS)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Config(qualifiers = "en-w320dp-h640dp-port-xhdpi")
    @Test
    fun publicRules_small_readToTheEnd() {
        show(dark = true)
        repeat(3) { composeRule.onNodeWithTag(PublicRulesTestTags.RULES).performTouchInput { swipeUp() } }
        composeRule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/public_rules_small_end.png", roborazziOptions = OPTIONS)
    }

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))
    }
}
