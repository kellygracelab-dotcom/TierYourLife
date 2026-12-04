package com.artiuillab.tieryourlife.feature.tier.board.components.sheets

import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Codex AD21: Your photo opens the gallery itself, and the dialog after it only names what was picked. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ManualEntryGalleryFirstTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class Gallery(private val picked: List<Uri>) : ActivityResultRegistry() {
        var opened = 0

        override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
            opened++
            dispatchResult(requestCode, picked)
        }
    }

    private val saved = mutableListOf<List<String>>()
    private var dismissed = 0

    private fun show(gallery: Gallery) {
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry: ActivityResultRegistry = gallery
        }
        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                TierYourLifeTheme {
                    ManualEntryDialog(pickFirst = true, onDismiss = { dismissed++ }, onSave = { _, photos -> saved += photos })
                }
            }
        }
    }

    @Test
    fun backingOutOfTheGallery_addsNothing() {
        val gallery = Gallery(emptyList())
        show(gallery)

        composeRule.onNodeWithTag(TierDetailTestTags.MANUAL_ENTRY_DIALOG).assertDoesNotExist()
        composeRule.runOnIdle {
            assertEquals(1, gallery.opened)
            assertEquals(1, dismissed)
            assertTrue(saved.isEmpty())
        }
    }

    @Test
    fun twoPhotosPicked_areAddedWithOneTap() {
        val gallery = Gallery(listOf(Uri.parse("content://media/1"), Uri.parse("content://media/2")))
        show(gallery)

        composeRule.onNodeWithTag(TierDetailTestTags.MANUAL_ENTRY_DIALOG).assertIsDisplayed()
        composeRule.onNodeWithTag(TierDetailTestTags.MANUAL_ENTRY_SAVE).performClick()

        composeRule.runOnIdle {
            assertEquals(1, gallery.opened)
            assertEquals(listOf(listOf("content://media/1", "content://media/2")), saved)
            assertEquals(0, dismissed)
        }
    }
}
