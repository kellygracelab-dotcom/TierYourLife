package com.artiuillab.tieryourlife.feature.tier.board.share

import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.ui.PushAsk
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** «Your list is live», with and without the card asking for notifications (Design's brief of 12.12). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-xhdpi")
class LiveSheetScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val calls = LiveSheetCalls(onShare = {}, onCopy = {}, onImage = {}, onOpen = {}, onDone = {})

    private fun capture(name: String, pushAsk: PushAsk?) {
        composeRule.setContent {
            TierYourLifeTheme { LiveSheet(section = "Games", link = "https://tieryourlife.com/l/pub-1", calls = calls, pushAsk = pushAsk) }
        }
        composeRule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    @Test
    fun live() = capture("list_live", pushAsk = null)

    @Test
    fun live_askingForNotifications() = capture("list_live_ask", pushAsk = PushAsk(showing = true, grants = 0, onTurnOn = {}, onNotNow = {}))

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))
    }
}
