package com.artiuillab.tieryourlife.feature.tier.board.components

import android.graphics.Bitmap
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import coil3.ColorImage
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePainter
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.roundToInt

/** A tile in Your lists shows its board's pictures as one, glued on the phone; until then, or when it cannot be, the mosaic. */
@OptIn(ExperimentalCoilApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ListArtBoardCollageTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val asked = mutableListOf<Any?>()
    private var drawings = 0

    private fun store(picturesCome: Boolean = true) = BoardCollages(folder.root, io = Dispatchers.Unconfined) { collage ->
        drawings++
        if (picturesCome) Bitmap.createBitmap(collage.width, collage.height, Bitmap.Config.ARGB_8888) else null
    }

    private fun show(collages: BoardCollages, focus: Map<String, CoverFocus> = emptyMap(), color: suspend (Any) -> Color = { Color.Gray }) {
        val pictures = object : AsyncImagePreviewHandler {
            override suspend fun handle(imageLoader: ImageLoader, request: ImageRequest): AsyncImagePainter.State {
                asked += request.data
                val pixel = color(request.data)
                return AsyncImagePreviewHandler { ColorImage(pixel.toArgb()) }.handle(imageLoader, request)
            }
        }
        composeRule.setContent {
            CompositionLocalProvider(
                LocalInspectionMode provides true,
                LocalAsyncImagePreviewHandler provides pictures,
                LocalBoardCollages provides collages,
            ) {
                TierYourLifeTheme {
                    ListArt(
                        coverImageUrl = null,
                        previewImages = PICTURES,
                        tierColors = emptyList(),
                        boardId = "7",
                        testTag = "tile",
                        pictureFocus = focus,
                        modifier = Modifier.size(WIDTH.dp, HEIGHT.dp),
                    )
                }
            }
        }
    }

    @Test
    fun theFirstOpen_drawsTheCollage_andShowsIt() {
        show(store())

        composeRule.waitUntil { composeRule.onAllNodes(hasBoardCollage).fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithTag(ListArtTestTags.MOSAIC).assertDoesNotExist()
        assertEquals(1, drawings)
    }

    @Test
    fun theSecondOpen_showsOnePicture_withoutAskingForTheSeparateOnes() {
        val kept = keptFromTheFirstOpen()

        show(store())

        composeRule.onNodeWithTag(ListArtTestTags.BOARD_COLLAGE).assertExists()
        composeRule.onNodeWithTag(ListArtTestTags.MOSAIC).assertDoesNotExist()
        composeRule.waitUntil { asked.isNotEmpty() }
        assertEquals(listOf<Any?>(kept), asked.distinct())
        assertEquals(1, drawings)
    }

    @Test
    fun whenItCannotBeDrawn_theMosaicStays() {
        show(store(picturesCome = false))

        composeRule.onNodeWithTag(ListArtTestTags.MOSAIC).assertExists()
        composeRule.onNodeWithTag(ListArtTestTags.BOARD_COLLAGE).assertDoesNotExist()
        composeRule.waitUntil { PICTURES.all { it in asked } }
        assertEquals(1, drawings)
    }

    @Test
    fun aVisibleMosaicStaysPaintedUntilItsReplacementFileDecodes() {
        val glue = CompletableDeferred<Unit>()
        val decode = CompletableDeferred<Unit>()
        val collages = BoardCollages(folder.root, io = Dispatchers.Unconfined) { collage ->
            glue.await()
            Bitmap.createBitmap(collage.width, collage.height, Bitmap.Config.ARGB_8888)
        }
        show(collages) { model ->
            if (model is File) {
                decode.await()
                Color.Blue
            } else {
                Color.Red
            }
        }
        val tile = composeRule.onNodeWithTag("tile")
        fun center(): Int = tile.captureToImage().toPixelMap().let { it[it.width / 2, it.height / 2].toArgb() }

        composeRule.waitUntil { PICTURES.all { it in asked } }
        composeRule.waitForIdle()
        assertEquals(Color.Red.toArgb(), center())
        glue.complete(Unit)
        composeRule.waitUntil { asked.any { it is File } }
        assertEquals(Color.Red.toArgb(), center())
        decode.complete(Unit)
        composeRule.waitUntil { composeRule.onAllNodes(hasTestTag(ListArtTestTags.MOSAIC)).fetchSemanticsNodes().isEmpty() }
        composeRule.waitForIdle()
        assertEquals(Color.Blue.toArgb(), center())
    }

    @Test
    fun returningWithANewCropShowsThePreviousFrameWhileTheNewPicturesLoad() {
        val allowPictures = CompletableDeferred<Unit>()
        val allowGlue = CompletableDeferred<Unit>()
        val collages = BoardCollages(folder.root, io = Dispatchers.Unconfined) { collage ->
            allowGlue.await()
            Bitmap.createBitmap(collage.width, collage.height, Bitmap.Config.ARGB_8888)
        }
        val context = RuntimeEnvironment.getApplication()
        val density = context.resources.displayMetrics.density
        val prior = requireNotNull(boardCollageOf("7", PICTURES, emptyMap(), (WIDTH * density).roundToInt(), (HEIGHT * density).roundToInt()))
        val key = MemoryCache.Key("prior-crop")
        val cache = requireNotNull(SingletonImageLoader.get(context).memoryCache)
        val bitmap = Bitmap.createBitmap(prior.width, prior.height, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.Green.toArgb()) }
        cache[key] = MemoryCache.Value(bitmap.asImage())
        collages.frameDecoded(prior, key)
        try {
            show(collages, mapOf(PICTURES.first() to CoverFocus(0.1f, 0.2f, 2f))) { model ->
                allowPictures.await()
                if (model is File) Color.Blue else Color.Red
            }
            composeRule.waitUntil { PICTURES.all { it in asked } }
            val tile = composeRule.onNodeWithTag("tile")
            fun center() = tile.captureToImage().toPixelMap().let { it[it.width / 2, it.height / 2].toArgb() }
            assertEquals(Color.Green.toArgb(), center())
            allowPictures.complete(Unit)
            allowGlue.complete(Unit)
            composeRule.waitUntil { asked.any { it is File } }
            composeRule.waitForIdle()
            assertEquals(Color.Blue.toArgb(), center())
        } finally {
            allowPictures.complete(Unit)
            allowGlue.complete(Unit)
            cache.remove(key)
        }
    }

    @Test
    fun editingAWarmBoardShowsItsNewMosaicBeforeTheDiskLookupFinishes() {
        val disk = StandardTestDispatcher()
        val collages = BoardCollages(folder.root, io = disk) { null }
        val density = RuntimeEnvironment.getApplication().resources.displayMetrics.density
        val previous = requireNotNull(boardCollageOf("7", PICTURES.reversed(), emptyMap(), (WIDTH * density).roundToInt(), (HEIGHT * density).roundToInt()))
        collages.frameDecoded(previous, MemoryCache.Key("previous-order"))
        show(collages)
        try {
            composeRule.waitUntil { PICTURES.all { it in asked } }
            composeRule.onNodeWithTag(ListArtTestTags.MOSAIC).assertExists()
        } finally {
            disk.scheduler.advanceUntilIdle()
        }
    }

    /** What the first open left on the phone, for a tile this size, as the app opened again finds it. */
    private fun keptFromTheFirstOpen(): File = runBlocking {
        val density = RuntimeEnvironment.getApplication().resources.displayMetrics.density
        val collage = requireNotNull(boardCollageOf("7", PICTURES, emptyMap(), (WIDTH * density).roundToInt(), (HEIGHT * density).roundToInt()))
        requireNotNull(store().make(collage))
    }

    private companion object {
        val PICTURES = listOf("https://p/1.jpg", "https://p/2.jpg", "https://p/3.jpg")
        const val WIDTH = 162
        const val HEIGHT = 120
        val hasBoardCollage = hasTestTag(ListArtTestTags.BOARD_COLLAGE)
    }
}
