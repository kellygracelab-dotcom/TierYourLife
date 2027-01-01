package com.artiuillab.tieryourlife.feature.tier.board

import android.app.Dialog
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.artiuillab.tieryourlife.feature.tier.board.components.previewTierList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

/**
 * Danylo, 01.01.2027, on a Flip6: Samsung's share window hides the status bar, and the board behind it jumped up.
 * Before Android 11 an edge-to-edge window kept the bar's room itself.
 */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 30)
class BoardUnderAHiddenStatusBarTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun open() {
        composeRule.runOnUiThread { composeRule.activity.enableEdgeToEdge() }
        composeRule.setContent { BoardTestTheme { TierDetailScreenContent(state = TierDetailUiState.Success(previewTierList)) } }
        composeRule.waitUntil(TIMEOUT) { statusBarTop() > 0 }
        composeRule.waitForIdle()
        assertTrue("the header starts under the status bar", headerAndFirstTier().first().top > 0.dp)
    }

    private fun statusBarTop(): Int =
        ViewCompat.getRootWindowInsets(composeRule.activity.window.decorView)?.getInsets(WindowInsetsCompat.Type.statusBars())?.top ?: 0

    private fun headerAndFirstTier(): List<DpRect> = listOf(
        composeRule.onNodeWithContentDescription(composeRule.activity.getString(ThemeR.string.tier_detail_content_description_back)),
        composeRule.onNodeWithTag(TierDetailTestTags.tierRow(previewTierList.tiers.first().id)),
    ).map { it.getBoundsInRoot() }

    private fun hideStatusBar(window: Window) =
        WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.statusBars())

    private fun waitForTheBar(shown: Boolean) {
        composeRule.waitUntil(TIMEOUT) { (statusBarTop() > 0) == shown }
        composeRule.waitForIdle()
    }

    @Test
    fun theBoardStays_whenItsOwnWindowHidesTheBar() {
        open()
        val before = headerAndFirstTier()

        composeRule.runOnUiThread { hideStatusBar(composeRule.activity.window) }
        waitForTheBar(shown = false)

        assertEquals(before, headerAndFirstTier())
    }

    @Test
    fun theBoardStays_whileAWindowOverItHidesTheBar_andAfterItCloses() {
        open()
        val before = headerAndFirstTier()

        lateinit var over: Dialog
        composeRule.runOnUiThread {
            over = Dialog(composeRule.activity, android.R.style.Theme_Translucent_NoTitleBar)
            over.show()
            over.window?.let(::hideStatusBar)
        }
        waitForTheBar(shown = false)
        assertEquals("while it is open", before, headerAndFirstTier())

        composeRule.runOnUiThread { over.dismiss() }
        waitForTheBar(shown = true)
        assertEquals("once it is closed", before, headerAndFirstTier())
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
