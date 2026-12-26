package com.artiuillab.tieryourlife.feature.tier.board.components.picture

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.core.graphics.createBitmap
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.Uri
import coil3.annotation.DelicateCoilApi
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.memory.MemoryCache
import coil3.size.Scale
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailActions
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailScreenContent
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.board.components.LargePicture
import com.artiuillab.tieryourlife.feature.tier.board.components.Sharpening
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.IOException

/** Danylo, 26.12: a card's picture opened blurred and turned sharp only later. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-420dpi")
class LargePicturesTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val server = Server()

    @Before
    fun up() = server.install(composeRule.activity)

    @After
    fun down() = SingletonImageLoader.reset()

    @Test
    fun aPickedCard_asksForNothingLarge_untilAFingerComesDownOnItsButton() {
        setBoard()
        node(TierDetailTestTags.tile(FIRST)).performClick()
        settle()
        assertEquals(emptyList<String>(), server.large())

        node(TierDetailTestTags.VIEW_PICTURE).performTouchInput { down(center) }
        awaitLarge(FIRST)
        assertEquals(listOf(url(FIRST)), server.large())
    }

    @Test
    fun theOneOnItsWay_isWaitedFor_notAskedForAgain() {
        server.gate = CompletableDeferred()
        setBoard()
        node(TierDetailTestTags.tile(FIRST)).performClick()
        node(TierDetailTestTags.VIEW_PICTURE).performTouchInput { click() }
        awaitLarge(FIRST)
        node(TierDetailTestTags.PICTURE_VIEWER).assertExists()
        assertEquals(1, server.large().count { it == url(FIRST) })

        server.gate?.complete(Unit)
        awaitThat { server.answered(url(FIRST)) == 1 }
        assertEquals("then it comes from memory", 1, server.large().count { it == url(FIRST) })
    }

    @Test
    fun theDetails_bringTheWholeScreensPicture_once() {
        setBoard()
        node(TierDetailTestTags.tile(FIRST)).performTouchInput { doubleClick() }
        awaitLarge(FIRST)
        assertEquals(listOf(url(FIRST)), server.large())

        node(TierDetailTestTags.MOVE_SHEET_PICTURE).performClick()
        settle()
        assertEquals(1, server.large().count { it == url(FIRST) })
    }

    @Test
    fun whereATapOpensThePicture_theFingerComingDownAsksForIt() {
        setBoard(readOnly = true)
        node(TierDetailTestTags.tile(SECOND)).performTouchInput { down(center) }
        awaitLarge(SECOND)
        assertEquals(listOf(url(SECOND)), server.large())
    }

    @Test
    fun onePictureThatDidNotCome_isAskedForAgain_byTheScreenThatShowsIt() {
        server.down = true
        setBoard()
        node(TierDetailTestTags.tile(FIRST)).performClick()
        node(TierDetailTestTags.VIEW_PICTURE).performTouchInput { down(center) }
        // Refused for certain before the network is back.
        awaitThat { server.answered(url(FIRST)) == 1 }
        server.down = false
        node(TierDetailTestTags.VIEW_PICTURE).performTouchInput { up() }
        awaitLarge(FIRST, times = 2)
        assertEquals(2, server.large().count { it == url(FIRST) })
    }

    @Test
    fun onceSeen_itIsSharpAtOnce_withNoFade_andTheNetworkGone() {
        var shown by mutableStateOf(true)
        lateinit var pictures: LargePictures
        composeRule.setContent {
            pictures = rememberLargePictures()
            CompositionLocalProvider(LocalLargePictures provides pictures) {
                Box(Modifier.fillMaxSize()) { if (shown) LargePicture(card(FIRST)) }
            }
        }
        awaitThat { pictures.inMemory(url(FIRST)) != null }
        shown = false
        settle()
        server.down = true
        val asked = server.asked.size

        composeRule.mainClock.autoAdvance = false
        shown = true
        // The first frame lays the picture out, the next one draws it.
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onRoot().captureToImage()
        composeRule.mainClock.advanceTimeByFrame()
        val drawn = composeRule.onRoot().captureToImage().toPixelMap()
        assertEquals("the large copy itself", SHARP, drawn[drawn.width / 2, drawn.height / 2].toArgb())

        composeRule.mainClock.autoAdvance = true
        settle()
        assertEquals("neither the small copy nor the large is fetched", asked, server.asked.size)
    }

    // The frame settles after its first layout; each change of it cut the download short and began another.
    @Test
    fun theNeighbour_isAskedForOnce_whileTheScreenSettles() {
        server.gate = CompletableDeferred()
        setBoard()
        node(TierDetailTestTags.tile(FIRST)).performClick()
        node(TierDetailTestTags.VIEW_PICTURE).performClick()
        awaitLarge(SECOND)
        assertEquals(1, server.large().count { it == url(SECOND) })
    }

    @Test
    fun aSmallOriginal_leavesFromWhereItsSmallCopyStood_withoutAJump() {
        val sharpening = Sharpening(seen = null).apply {
            frame = Size(1000f, 1500f)
            small = Size(200f, 300f)
        }
        assertEquals(Size(1000f, 1500f), sharpening.drawn)

        sharpening.large = Large(Size(400f, 600f), key = null)
        assertEquals("the first frame of the large one stands exactly where the small one did", Size(1000f, 1500f), sharpening.drawn)
        assertEquals(1f, sharpening.smallScale, 0.001f)
        assertEquals("a quarter past its pixels is 500 wide", 2f, sharpening.largeScale, 0.001f)
        assertEquals(0f, sharpening.progress, 0f)
    }

    private fun awaitLarge(id: Long, times: Int = 1) = awaitThat { server.large().count { it == url(id) } >= times }

    /** However slow the machine, and then a little longer, for anything that should not follow. */
    private fun awaitThat(done: () -> Boolean) {
        composeRule.waitUntil(WAIT_MS) {
            ShadowLooper.idleMainLooper()
            done()
        }
        settle()
    }

    private fun settle() {
        repeat(SETTLING) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(10)
            composeRule.waitForIdle()
        }
    }

    private fun node(tag: String) = composeRule.onNodeWithTag(tag, useUnmergedTree = true)

    private fun setBoard(readOnly: Boolean = false) {
        val s = Tier(1, "S", "#B03A32", "#F1948C", listOf(card(FIRST), card(SECOND)))
        val list = TierList(1, "Cats", listOf(s, Tier(2, "Pool", "#B03A32", "#F1948C", emptyList(), isPool = true)))
        composeRule.setContent {
            TierYourLifeTheme { TierDetailScreenContent(state = TierDetailUiState.Success(list), actions = TierDetailActions(), readOnly = readOnly) }
        }
        settle()
    }

    private fun card(id: Long) = TierItem(id = id, title = "Card $id", imageUrl = url(id))

    private fun url(id: Long) = "https://img.test/$id.jpg"

    /** Every fetch the loader could not answer from memory; a large one waits for [gate], and none comes while [down]. */
    private class Server {
        val asked = mutableListOf<Pair<String, Scale>>()
        private val answered = mutableListOf<String>()
        var gate: CompletableDeferred<Unit>? = null
        var down = false

        @OptIn(DelicateCoilApi::class)
        fun install(context: Context) = SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(context).memoryCache { MemoryCache.Builder().maxSizeBytes(MEMORY).build() }.diskCache(null).components {
                add(Fetcher.Factory<Uri> { data, options, _ -> Fetcher { answer(data.toString(), options.scale) } })
            }.build(),
        )

        private suspend fun answer(address: String, scale: Scale): ImageFetchResult {
            synchronized(asked) { asked += address to scale }
            if (scale == Scale.FIT) gate?.await()
            val refused = down
            if (scale == Scale.FIT) synchronized(asked) { answered += address }
            if (refused) throw IOException("no network")
            val bitmap = if (scale == Scale.FIT) createBitmap(900, 1200).apply { eraseColor(SHARP) } else createBitmap(200, 267)
            // A tile's copy is a smaller one, and does not do for the whole screen.
            return ImageFetchResult(bitmap.asImage(), isSampled = scale != Scale.FIT, dataSource = DataSource.NETWORK)
        }

        fun answered(address: String): Int = synchronized(asked) { answered.count { it == address } }

        fun large(): List<String> = synchronized(asked) { asked.filter { it.second == Scale.FIT }.map { it.first } }
    }

    private companion object {
        const val FIRST = 100L
        const val SECOND = 101L
        const val SETTLING = 12
        const val WAIT_MS = 10_000L
        const val SHARP = 0xFF2E7D32.toInt()
        const val MEMORY = 64L * 1024 * 1024
    }
}
