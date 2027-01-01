package com.artiuillab.tieryourlife.core.theme.layout

import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.ui.HomeTopBar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** What stands under a header stays where it is when the status bar is hidden. Before Android 11 an edge-to-edge window kept the room itself. */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 30)
class StatusBarRoomTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Composable
    private fun Content() = Box(Modifier.fillMaxSize().testTag(CONTENT))

    private fun staysWhenTheBarIsHidden(screen: @Composable () -> Unit) {
        composeRule.runOnUiThread { composeRule.activity.enableEdgeToEdge() }
        composeRule.setContent { TierYourLifeTheme { screen() } }
        composeRule.waitUntil(TIMEOUT) { statusBarTop() > 0 }
        composeRule.waitForIdle()
        val before = composeRule.onNodeWithTag(CONTENT).getBoundsInRoot()
        assertTrue("the content starts under the status bar", before.top > 0.dp)

        composeRule.runOnUiThread {
            val window = composeRule.activity.window
            WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.statusBars())
        }
        composeRule.waitUntil(TIMEOUT) { statusBarTop() == 0 }
        composeRule.waitForIdle()

        assertEquals(before, composeRule.onNodeWithTag(CONTENT).getBoundsInRoot())
    }

    private fun statusBarTop(): Int =
        ViewCompat.getRootWindowInsets(composeRule.activity.window.decorView)?.getInsets(WindowInsetsCompat.Type.statusBars())?.top ?: 0

    @Test
    fun aScreenUnderItsBar() = staysWhenTheBarIsHidden {
        BarredScreen(bar = { Box(Modifier.fillMaxWidth().height(56.dp)) }) { Content() }
    }

    @Test
    fun aHomeTab() = staysWhenTheBarIsHidden {
        Column {
            HomeTopBar(onSearchClick = {}, onSettingsClick = {})
            Content()
        }
    }

    @Test
    fun aScreenClearOfEverythingDrawnOverIt() = staysWhenTheBarIsHidden {
        Box(Modifier.windowInsetsPadding(WindowInsets.steadySafeDrawing.only(WindowInsetsSides.Top))) { Content() }
    }

    private companion object {
        const val CONTENT = "status_bar_room_content"
        const val TIMEOUT = 5_000L
    }
}
