package com.artiuillab.tieryourlife.feature.tier.presentation.catalogue

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.intercept.Interceptor
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.components.drag.DraggableTile
import com.artiuillab.tieryourlife.feature.tier.board.components.drag.FloatingDragTile
import com.artiuillab.tieryourlife.feature.tier.board.components.drag.TierDragController
import com.artiuillab.tieryourlife.feature.tier.domain.model.CatalogueItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components.ResultsList
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

class CardPreviewContinuityTest {
    @get:Rule val compose = createComposeRule()

    @Test fun visibleSearchThumbnailStaysOnPoolAndMovedCardWhileFullPictureIsPending() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val thumbnail = File.createTempFile("catalogue-thumb", ".png", context.cacheDir)
        val full = File.createTempFile("catalogue-full", ".png", context.cacheDir)
        val gate = CompletableDeferred<Unit>()
        val loader = ImageLoader.Builder(context).components {
            add(
                Interceptor { chain ->
                    if (chain.request.data == full.path) gate.await()
                    chain.proceed()
                },
            )
        }.build()
        SingletonImageLoader.setUnsafe(loader)
        try {
            val bitmap = Bitmap.createBitmap(96, 128, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(android.graphics.Color.RED)
            thumbnail.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.eraseColor(android.graphics.Color.BLUE)
            full.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            val result = CatalogueItem(id = "catalogue:7", title = "Test picture", subtitle = null, imageUrl = full.path, thumbUrl = thumbnail.path)
            val selected = mutableStateOf<TierItem?>(null)
            val poolId = 2L
            val tierId = 1L
            val location = mutableLongStateOf(poolId)
            val cardId = 7L
            val focus = CoverFocus(0.4f, 0.6f, 1.2f)
            val drag = TierDragController().apply { setValidTargets(listOf(tierId, poolId), listOf(cardId)) }
            compose.setContent {
                TierYourLifeTheme {
                    val card = selected.value
                    if (card != null) {
                        Box(Modifier.fillMaxSize()) {
                            Column {
                                for (zone in listOf(tierId, poolId)) {
                                    Box(
                                        Modifier.size(160.dp, 120.dp).testTag("zone-$zone")
                                            .onGloballyPositioned { drag.registerRowBounds(zone, it.boundsInRoot()) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (location.longValue == zone) {
                                            DraggableTile(card, zone, 54.dp, 68.dp, drag, { _, to, _ -> location.longValue = to }, {})
                                        }
                                    }
                                }
                            }
                            FloatingDragTile(drag)
                        }
                    } else {
                        ResultsList(listOf(result), emptySet(), Color.Red, { selected.value = TierItem(cardId, it.title, it.imageUrl, focus = focus) })
                    }
                }
            }
            val tile = TierDetailTestTags.tile(cardId)
            val overlay = TierDetailTestTags.FLOATING_DRAG_TILE
            fun colour(tag: String): Color {
                val pixels = compose.onNodeWithTag(tag).captureToImage().toPixelMap()
                return pixels[pixels.width / 2, pixels.height / 2]
            }
            fun matches(pixel: Color, expected: Color) =
                kotlin.math.abs(pixel.red - expected.red) < 0.1f &&
                    kotlin.math.abs(pixel.blue - expected.blue) < 0.1f &&
                    pixel.green < 0.1f
            fun assertPicture(tag: String, expected: Color) {
                val actual = colour(tag)
                assertTrue("$tag expected $expected, got $actual", matches(actual, expected))
            }
            fun moveCard(to: Long, expected: Color) {
                val start = compose.onNodeWithTag(tile).fetchSemanticsNode().boundsInRoot.center
                val end = compose.onNodeWithTag("zone-$to").fetchSemanticsNode().boundsInRoot.center
                compose.onRoot().performTouchInput {
                    down(start)
                    advanceEventTime(250)
                    moveTo(start + Offset(2f, 0f))
                }
                assertEquals(focus, compose.runOnIdle { drag.draggedPayload?.focus })
                assertPicture(overlay, expected)
                compose.onRoot().performTouchInput { moveTo(end, delayMillis = 32) }
                compose.onRoot().performTouchInput { up() }
                assertEquals(to, compose.runOnIdle { location.longValue })
                assertPicture(tile, expected)
            }
            compose.waitUntil(10_000) {
                val image = compose.onNodeWithContentDescription(result.title, useUnmergedTree = true).captureToImage().toPixelMap()
                matches(image[image.width / 2, image.height / 2], Color.Red)
            }
            compose.onNodeWithTag(CatalogueSearchTestTags.itemSearchResult(result.id)).performClick()
            assertPicture(tile, Color.Red)
            moveCard(tierId, Color.Red)
            gate.complete(Unit)
            compose.waitUntil(10_000) { matches(colour(tile), Color.Blue) }
            moveCard(poolId, Color.Blue)
        } finally {
            gate.complete(Unit)
            loader.shutdown()
            SingletonImageLoader.reset()
            thumbnail.delete()
            full.delete()
        }
    }
}
