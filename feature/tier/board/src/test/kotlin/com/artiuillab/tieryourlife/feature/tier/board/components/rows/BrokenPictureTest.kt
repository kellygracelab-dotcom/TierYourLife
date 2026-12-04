package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.SuccessResult
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.board.components.LocalNetworkReturns
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

/** QA 14.11: a picture its source took away leaves the card's name, as on the website, not an empty tile. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp")
class BrokenPictureTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun aPictureThatWillNotLoad_showsTheCardsName() {
        composeRule.setContent {
            TierYourLifeTheme {
                ItemTile(item = TierItem(1, "Spirited Away", "file:///gone/spirited-away.jpg"), width = 72.dp, height = 96.dp)
            }
        }

        composeRule.waitUntil(10_000) { composeRule.onAllNodesWithText("Spirited Away").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun aPictureThatWillNotLoad_isReported_soACopyCanAskItsOriginal() {
        val lost = mutableListOf<TierItem>()
        val card = TierItem(2, "NES", "file:///gone/nes.jpg", sourceIndex = 0)
        composeRule.setContent {
            TierYourLifeTheme {
                CompositionLocalProvider(LocalPictureLost provides { lost += it }) {
                    ItemTile(item = card, width = 72.dp, height = 96.dp)
                }
            }
        }

        composeRule.waitUntil(10_000) { lost.isNotEmpty() }
        composeRule.waitForIdle()
        assertEquals(listOf(card), lost)
    }

    private var online = false
    private var answered = 0

    private fun network(failure: () -> Throwable) {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val loader = ImageLoader.Builder(context).memoryCache(null).components {
            add(
                Interceptor { chain ->
                    answered++
                    if (online) {
                        SuccessResult(Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).asImage(), chain.request, DataSource.NETWORK)
                    } else {
                        ErrorResult(null, chain.request, failure())
                    }
                },
            )
        }.build()
        SingletonImageLoader.setUnsafe(loader)
    }

    @After
    fun resetLoader() = SingletonImageLoader.reset()

    /** Codex AD34: offline, the card shows its name; once the network is back, its picture, with the card never leaving the screen. */
    @Test
    fun aPictureThatFailedOffline_comesBackWithTheNetwork_andIsNotReportedLost() {
        network { IOException("offline") }
        val returns = mutableIntStateOf(0)
        val lost = mutableListOf<TierItem>()
        composeRule.setContent {
            TierYourLifeTheme {
                CompositionLocalProvider(LocalPictureLost provides { lost += it }, LocalNetworkReturns provides returns.intValue) {
                    ItemTile(item = TierItem(3, "Akira", "https://img.test/akira.jpg"), width = 72.dp, height = 96.dp)
                }
            }
        }
        composeRule.waitUntil(10_000) { composeRule.onAllNodesWithText("Akira").fetchSemanticsNodes().isNotEmpty() }

        online = true
        composeRule.runOnIdle { returns.intValue++ }

        composeRule.waitUntil(10_000) { composeRule.onAllNodesWithText("Akira").fetchSemanticsNodes().isEmpty() }
        assertEquals(1, composeRule.onAllNodesWithContentDescription("Akira").fetchSemanticsNodes().size)
        assertEquals(2, answered)
        assertTrue(lost.isEmpty())
    }

    @Test
    fun aPictureItsAddressNoLongerServes_staysTheName_whenTheNetworkReturns() {
        network { IllegalStateException("HTTP 404") }
        val returns = mutableIntStateOf(0)
        val lost = mutableListOf<TierItem>()
        val card = TierItem(4, "Ran", "https://img.test/ran.jpg")
        composeRule.setContent {
            TierYourLifeTheme {
                CompositionLocalProvider(LocalPictureLost provides { lost += it }, LocalNetworkReturns provides returns.intValue) {
                    ItemTile(item = card, width = 72.dp, height = 96.dp)
                }
            }
        }
        composeRule.waitUntil(10_000) { lost.isNotEmpty() }

        online = true
        composeRule.runOnIdle { returns.intValue++ }
        composeRule.waitForIdle()

        assertEquals(1, composeRule.onAllNodesWithText("Ran").fetchSemanticsNodes().size)
        assertEquals(1, answered)
        assertEquals(listOf(card), lost)
    }
}
