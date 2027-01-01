package com.artiuillab.tieryourlife.feature.tier.board.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.util.Size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.ItemTile
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TierRowDensity
import com.artiuillab.tieryourlife.feature.tier.data.di.ImageLoaderModule
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardPicturePreviews
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.roundToInt

/** Danylo, 01.01.2027: the picture is sharp, and covers the board has shown are not downloaded again to share it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-420dpi")
class ShareAfterBoardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val asked = ConcurrentLinkedQueue<String>()
    private lateinit var loader: ImageLoader

    /** The site: a copy is as wide as its address says, a poster 2:3 and a photograph 3:2. */
    private val site = OkHttpClient.Builder().addInterceptor { chain ->
        val url = chain.request().url
        asked += url.toString()
        val width = url.pathSegments[1].toIntOrNull() ?: ORIGINAL
        val height = if (url.pathSegments.last().startsWith("photo")) width * 2 / 3 else width * 3 / 2
        val bytes = ByteArrayOutputStream().also {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }.compress(Bitmap.CompressFormat.JPEG, 90, it)
        }.toByteArray()
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
            .body(bytes.toResponseBody("image/jpeg".toMediaType())).build()
    }.build()

    @Before
    fun setUp() {
        loader = ImageLoaderModule.provideImageLoader(context, site)
        SingletonImageLoader.setUnsafe(loader)
    }

    @After
    fun tearDown() {
        loader.diskCache?.clear()
        SingletonImageLoader.reset()
    }

    private fun board(name: String, sizes: List<Int>, photos: Boolean = true): TierList {
        var at = 0
        return TierList(
            1,
            name,
            sizes.mapIndexed { i, n ->
                val cards = List(n) {
                    val kind = if (photos && at % 3 == 0) "photo" else "poster"
                    TierItem(++at + 0L, "Card $at", "https://tieryourlife.com/img/original/published/$name/$kind-$at")
                }
                Tier(i + 1L, "SABCD"[i].toString(), "#B03A32", "#F1948C", cards)
            },
        )
    }

    private fun tile(density: Density) = TierRowDensity.Regular.let { with(density) { Size(it.tileWidth.toPx().roundToInt(), it.tileHeight.toPx().roundToInt()) } }

    @OptIn(ExperimentalLayoutApi::class)
    private fun show(list: TierList, over: @Composable () -> Unit = {}) {
        val cards = list.tiers.flatMap { it.items }
        composeRule.setContent {
            TierYourLifeTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    FlowRow { cards.forEach { ItemTile(it, TierRowDensity.Regular.tileWidth, TierRowDensity.Regular.tileHeight) } }
                }
                over()
            }
        }
        composeRule.waitUntil(LOADED_MS) { cards.all { CardPicturePreviews.get(it.imageUrl!!) != null } }
    }

    private fun share(list: TierList): WholePicture = runBlocking {
        val picture = WholePicture(list, pictureWords(context.resources, list, "Mia"), names = false)
        drawCovers(context, picture, tile(composeRule.density)) {}
        picture
    }

    private fun WholePicture.assertAllDrawn() = cells.forEach {
        val middle = bitmap.getPixel(it.frame.centerX().toInt(), it.frame.centerY().toInt())
        assertTrue("${it.item.title}: ${Integer.toHexString(middle)}", Color.red(middle) > 240 && Color.green(middle) < 20)
    }

    @Test
    fun aBoardSeen_isSharedWithoutASingleRequest() {
        val list = board("seen", listOf(13, 29, 34, 19, 12))
        show(list)
        asked.clear()

        share(list).assertAllDrawn()

        assertEquals(emptyList<String>(), asked.toList())
    }

    /** The window itself, opened over the board: the whole picture and then the short one. */
    @Test
    fun theWindow_opensBothPictures_withoutASingleRequest() {
        val list = board("window", listOf(13, 29, 34, 19, 12))
        var sharing by mutableStateOf(false)
        show(list) { if (sharing) ShareWindow(list, ShareBeside.NotOut(onPublish = {}), onDone = {}) }
        asked.clear()

        composeRule.runOnIdle { sharing = true }
        waitForThePicture()
        composeRule.onNodeWithTag(ShareTestTags.SHORT).performClick()
        waitForThePicture()

        assertEquals(emptyList<String>(), asked.toList())
    }

    /** All of it is drawn: what is left to say is that this module has no provider to lend the file out. */
    private fun waitForThePicture() {
        composeRule.waitForIdle()
        composeRule.waitUntil(LOADED_MS) {
            composeRule.onAllNodesWithText(context.getString(R.string.share_failed)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun thirtyCards_largerThanTheirTiles_areSharp_andStillWithoutARequest() {
        val list = board("thirty", listOf(4, 10, 8, 5, 3))
        show(list)
        asked.clear()

        val picture = share(list)

        picture.assertAllDrawn()
        assertEquals(emptyList<String>(), asked.toList())
        picture.assertSharp()
    }

    @Test
    fun aBoardNotSeen_fetchesTheCopiesItsTilesWouldShow_once() {
        val list = board("unseen", listOf(13, 29, 34, 19, 12))

        share(list).assertAllDrawn()
        assertEquals("each once", asked.toSet().size, asked.size)
        asked.clear()

        show(list)
        share(list)
        assertEquals("the board and a second picture have them", emptyList<String>(), asked.toList())
    }

    @Test
    fun aFewPosters_drawnAtTheirLargest_areSharp_withoutARequest() {
        val list = board("few", listOf(2, 3), photos = false)
        show(list)
        asked.clear()

        share(list).assertSharp()

        assertEquals(emptyList<String>(), asked.toList())
    }

    /** A wide photograph's copy has too little height for the largest cards: a bigger one comes rather than a blur. */
    @Test
    fun aFewPhotographs_atTheirLargest_areSharpToo() {
        val list = board("photos", listOf(2, 3))
        show(list)

        share(list).assertSharp()
    }

    private fun WholePicture.assertSharp() = runBlocking {
        cells.forEach { cell ->
            val cover = loader.cover(context, cell.wanted, tile(composeRule.density))!!
            val stretched = maxOf(cell.frame.width() / cover.width, cell.frame.height() / cover.height)
            assertTrue("${cell.item.title} drawn $stretched times its size", stretched <= 1.1f)
        }
    }

    private companion object {
        const val ORIGINAL = 1200
        const val LOADED_MS = 30_000L
    }
}
