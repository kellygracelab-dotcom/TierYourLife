package com.artiuillab.tieryourlife.feature.tier.board.share

import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** «Your list is live», with and without the line offering news (Design's brief of 11.12, П5). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-xhdpi")
class LiveSheetScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val calls = LiveSheetCalls(onShare = {}, onCopy = {}, onImage = {}, onOpen = {}, onDone = {})

    private fun capture(name: String, newsAsk: NewsAsk?) {
        composeRule.setContent {
            TierYourLifeTheme { LiveSheet(section = "Games", link = "https://tieryourlife.com/l/pub-1", calls = calls, newsAsk = newsAsk) }
        }
        composeRule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    @Test
    fun live() = capture("list_live", newsAsk = null)

    @Test
    fun live_offeringNews() = capture("list_live_news", newsAsk = NewsAsk(onTurnOn = {}, onNotNow = {}))

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))
    }
}
