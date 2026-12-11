package com.artiuillab.tieryourlife.feature.settings.presentation.notifications

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.push.domain.PushChannel
import com.artiuillab.tieryourlife.feature.push.domain.PushState
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Settings → Notifications (Design's brief of 11.12, П6). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-xhdpi")
class NotificationsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val chosen = mutableListOf<Pair<PushChannel, Boolean>>()
    private var opened = 0

    private fun setScreen(state: PushState, dark: Boolean = false) {
        composeRule.setContent {
            TierYourLifeTheme(darkTheme = dark) {
                NotificationsScreenContent(
                    state = state,
                    onBack = {},
                    onChoose = { channel, on -> chosen += channel to on },
                    onOpenSettings = { opened++ },
                )
            }
        }
    }

    @Test
    fun everyoneHasTwoSwitches_andAdminIsNotAmongThem() {
        setScreen(PushState(allowed = true, owner = false))
        composeRule.onNodeWithTag(NotificationsTestTags.switch(PushChannel.AskedFor)).assertIsOn()
        composeRule.onNodeWithTag(NotificationsTestTags.switch(PushChannel.News)).assertIsOn()
        composeRule.onNodeWithTag(NotificationsTestTags.switch(PushChannel.Admin)).assertDoesNotExist()
    }

    @Test
    fun theOwnerHasAdminToo_andASwitchSaysWhatItWasTurnedTo() {
        setScreen(PushState(allowed = true, owner = true, chosen = setOf(PushChannel.Admin, PushChannel.AskedFor)))
        composeRule.onNodeWithTag(NotificationsTestTags.switch(PushChannel.Admin)).assertIsOn()
        composeRule.onNodeWithTag(NotificationsTestTags.switch(PushChannel.News)).assertIsOff().performClick()
        composeRule.onNodeWithTag(NotificationsTestTags.switch(PushChannel.Admin)).performClick()
        assertEquals(listOf(PushChannel.News to true, PushChannel.Admin to false), chosen)
    }

    @Test
    fun aChannelTurnedOffInTheSystemShowsOff() {
        setScreen(PushState(allowed = true, blocked = setOf(PushChannel.News)))
        composeRule.onNodeWithTag(NotificationsTestTags.switch(PushChannel.News)).assertIsOff()
    }

    @Test
    fun withTheSystemsSwitchOff_oneLineAndTheWayToItsSettings() {
        setScreen(PushState(allowed = false, owner = true))
        composeRule.onNodeWithTag(NotificationsTestTags.SYSTEM_OFF).assertIsDisplayed()
        composeRule.onNodeWithTag(NotificationsTestTags.switch(PushChannel.News)).assertDoesNotExist()
        composeRule.onNodeWithTag(NotificationsTestTags.OPEN_SETTINGS).performClick()
        assertTrue(opened == 1)
    }

    @Test
    fun owner_screenshot() {
        setScreen(PushState(allowed = true, owner = true, chosen = setOf(PushChannel.Admin, PushChannel.AskedFor)))
        composeRule.onRoot().captureRoboImage("src/test/screenshots/notifications_owner.png", roborazziOptions = OPTIONS)
    }

    @Test
    fun owner_screenshot_dark() {
        setScreen(PushState(allowed = true, owner = true, chosen = setOf(PushChannel.Admin, PushChannel.AskedFor)), dark = true)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/notifications_owner_dark.png", roborazziOptions = OPTIONS)
    }

    @Test
    fun systemOff_screenshot() {
        setScreen(PushState(allowed = false))
        composeRule.onRoot().captureRoboImage("src/test/screenshots/notifications_system_off.png", roborazziOptions = OPTIONS)
    }

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))
    }
}
