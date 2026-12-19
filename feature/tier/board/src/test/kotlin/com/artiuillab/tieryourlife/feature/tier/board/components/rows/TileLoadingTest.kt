package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.SuccessResult
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.components.TileReveal
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

/** The design brief of 19.12 for a card's picture on its way, slow, failed and come. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp")
class TileLoadingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val asked = AtomicInteger()

    @OptIn(DelicateCoilApi::class)
    private fun network(answer: suspend (Int) -> Boolean) = SingletonImageLoader.setUnsafe(
        ImageLoader.Builder(context).memoryCache(null).components {
            add(
                Interceptor { chain ->
                    if (answer(asked.incrementAndGet())) {
                        SuccessResult(Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).asImage(), chain.request, DataSource.NETWORK)
                    } else {
                        ErrorResult(null, chain.request, IOException("offline"))
                    }
                },
            )
        }.build(),
    )

    @After
    fun reset() = SingletonImageLoader.reset()

    private fun tile(title: String = "Akira") = composeRule.setContent {
        TierYourLifeTheme { ItemTile(item = TierItem(1, title, "https://img.test/akira.jpg"), width = 72.dp, height = 96.dp, named = false) }
    }

    @Test
    fun aSlowPicture_waitsWithoutAWord_thenAfterEightSecondsLeavesTheName() {
        val never = CompletableDeferred<Boolean>()
        network { never.await() }
        composeRule.mainClock.autoAdvance = false
        tile()

        composeRule.mainClock.advanceTimeBy(7_000)
        composeRule.onAllNodesWithText("Akira").assertCountEquals(0)

        composeRule.mainClock.advanceTimeBy(1_100)
        composeRule.onAllNodesWithText("Akira").assertCountEquals(1)
    }

    @Test
    fun aFailedPicture_leavesTheName_andATapAsksAgain() {
        network { it > 1 }
        tile()
        composeRule.waitUntil(10_000) { composeRule.onAllNodesWithText("Akira").fetchSemanticsNodes().isNotEmpty() }

        composeRule.onNodeWithTag(TierDetailTestTags.TILE_RETRY, useUnmergedTree = true).performClick()

        composeRule.waitUntil(10_000) { composeRule.onAllNodesWithText("Akira").fetchSemanticsNodes().isEmpty() }
        assertEquals(2, asked.get())
        composeRule.onAllNodesWithContentDescription("Akira").assertCountEquals(1)
    }

    @Test
    fun theFirstScreen_opensOnceEveryPictureOnItHasSettled_orASecondHasPassed() {
        val reveal = TileReveal()
        reveal.started(1)
        reveal.started(2)
        reveal.frameDrawn()
        assertFalse(reveal.open)
        reveal.settled(1)
        assertFalse(reveal.open)
        reveal.settled(2)
        assertTrue(reveal.open)
        assertEquals(0, reveal.waiting)

        val slow = TileReveal()
        slow.started(1)
        slow.frameDrawn()
        slow.timeUp()
        assertTrue(slow.open)
        slow.started(9)
        slow.settled(1)
        assertEquals("a tile after the first screen waits on its own", 1, slow.waiting)
    }
}
