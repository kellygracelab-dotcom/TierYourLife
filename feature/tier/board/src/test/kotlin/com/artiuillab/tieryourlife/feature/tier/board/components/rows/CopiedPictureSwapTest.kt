package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.Uri
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.domain.model.PictureAttribution
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Danylo 11.12: cards added from search went grey for a moment, then came
 * back. The account swaps a catalogue address for our copy, and the card
 * keeps showing what it showed until the copy has loaded.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp")
class CopiedPictureSwapTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val asked = CopyOnWriteArrayList<String>()
    private val copyArrives = CompletableDeferred<Unit>()

    private fun pictures() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val loader = ImageLoader.Builder(context).components {
            add(
                Fetcher.Factory<Uri> { data, _, _ ->
                    Fetcher {
                        val address = data.toString()
                        asked += address
                        if (address == COPY) copyArrives.await()
                        val color = if (address == COPY) Color.Blue else Color.Green
                        val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).apply { eraseColor(color.toArgb()) }
                        ImageFetchResult(bitmap.asImage(), isSampled = false, dataSource = DataSource.NETWORK)
                    }
                },
            )
        }.build()
        SingletonImageLoader.setUnsafe(loader)
    }

    @After
    fun resetLoader() {
        copyArrives.complete(Unit)
        SingletonImageLoader.reset()
    }

    @Test
    fun aCardMovedToOurCopy_keepsItsPicture_untilTheCopyHasLoaded() {
        pictures()
        val card = mutableStateOf(TierItem(1, "Akira", CATALOGUE))
        composeRule.setContent {
            TierYourLifeTheme {
                Box(Modifier.testTag(TILE)) { ItemTile(item = card.value, width = 72.dp, height = 96.dp, named = false) }
            }
        }
        val tile = composeRule.onNodeWithTag(TILE)
        fun center(): Int = tile.captureToImage().toPixelMap().let { it[it.width / 2, it.height / 2].toArgb() }
        composeRule.waitUntil(10_000) { center() == Color.Green.toArgb() }

        composeRule.runOnIdle {
            card.value = card.value.copy(imageUrl = COPY, attribution = PictureAttribution(source = "tmdb", originalUrl = CATALOGUE))
        }
        composeRule.waitUntil(10_000) {
            composeRule.waitForIdle()
            COPY in asked
        }
        assertEquals(Color.Green.toArgb(), center())

        copyArrives.complete(Unit)
        composeRule.waitUntil(10_000) { center() == Color.Blue.toArgb() }
    }

    private companion object {
        const val TILE = "tile"
        const val CATALOGUE = "https://image.tmdb.org/t/p/w342/akira.jpg"
        const val COPY = "https://tieryourlife.web.app/img/c/tmdb/akira.jpg"
    }
}
