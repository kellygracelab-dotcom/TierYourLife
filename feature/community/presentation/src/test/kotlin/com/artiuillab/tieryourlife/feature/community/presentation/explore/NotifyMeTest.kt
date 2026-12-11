package com.artiuillab.tieryourlife.feature.community.presentation.explore

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** «Notify me when it's made» under a search that found nothing (Design's brief of 11.12, П4). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h500dp-xhdpi")
class NotifyMeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val asked = mutableListOf<String>()
    private val cancelled = mutableListOf<String>()
    private var opened = 0

    private fun show(waiting: Set<String> = emptySet(), problem: NotifyProblem? = null, dark: Boolean = false) {
        val notifyMe = NotifyMe(waiting, problem, onNotify = { asked += it }, onCancel = { cancelled += it }, onOpenSettings = { opened++ })
        composeRule.setContent { TierYourLifeTheme(darkTheme = dark) { NotifyMeBlock("gta 5 cars", notifyMe) } }
    }

    @Test
    fun theButtonAsksForWhatWasTyped() {
        show()
        composeRule.onNodeWithTag(ExploreTestTags.NOTIFY_BUTTON).performClick()
        assertEquals(listOf("gta 5 cars"), asked)
    }

    @Test
    fun aWaitingSearchSaysSo_andCanBeCancelled() {
        show(waiting = setOf("gta 5 cars"))
        composeRule.onNodeWithTag(ExploreTestTags.NOTIFY_WAITING).assertIsDisplayed()
        composeRule.onNodeWithTag(ExploreTestTags.NOTIFY_BUTTON).assertDoesNotExist()
        composeRule.onNodeWithTag(ExploreTestTags.NOTIFY_CANCEL).performClick()
        assertEquals(listOf("gta 5 cars"), cancelled)
    }

    @Test
    fun refused_saysItCannotTell_andOpensTheSettings() {
        show(problem = NotifyProblem("GTA 5 Cars", NotifyProblem.Kind.Off))
        composeRule.onNodeWithTag(ExploreTestTags.NOTIFY_BUTTON).assertDoesNotExist()
        composeRule.onNodeWithTag(ExploreTestTags.NOTIFY_OPEN_SETTINGS).performClick()
        assertEquals(1, opened)
    }

    @Test
    fun aProblemWithAnotherSearch_isNotThisOnes() {
        show(problem = NotifyProblem("films", NotifyProblem.Kind.Off))
        composeRule.onNodeWithTag(ExploreTestTags.NOTIFY_BUTTON).assertIsDisplayed()
    }

    @Test
    fun screenshot_offered() {
        show()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/search_notify_me.png", roborazziOptions = OPTIONS)
    }

    @Test
    fun screenshot_waiting_dark() {
        show(waiting = setOf("gta 5 cars"), dark = true)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/search_notify_waiting_dark.png", roborazziOptions = OPTIONS)
    }

    @Test
    fun screenshot_off() {
        show(problem = NotifyProblem("gta 5 cars", NotifyProblem.Kind.Off))
        composeRule.onRoot().captureRoboImage("src/test/screenshots/search_notify_off.png", roborazziOptions = OPTIONS)
    }

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))
    }
}
