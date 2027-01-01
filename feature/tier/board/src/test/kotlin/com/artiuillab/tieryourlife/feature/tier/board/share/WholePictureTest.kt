package com.artiuillab.tieryourlife.feature.tier.board.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.util.Size
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.roundToInt

/** The picture with every ranked card on it (the Designer's layout of 01.01.2027). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class WholePictureTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val tile = Size(132, 192)

    @After
    fun tearDown() = SingletonImageLoader.reset()

    private fun board(sizes: List<Int>, title: String = "Films and series I've seen", inDeck: Int = 0): TierList {
        var id = 0L
        fun cards(n: Int) = List(n) { TierItem(++id, "Card $id", "https://img.test/$id.jpg") }
        val tiers = sizes.mapIndexed { i, n -> Tier(i + 1L, "SABCDEF"[i].toString(), "#B03A32", COLOURS[i % COLOURS.size], cards(n)) }
        return TierList(1, title, tiers + Tier(99, "Pool", "#DAD7E0", "#46464F", cards(inDeck), isPool = true))
    }

    private fun picture(list: TierList, names: Boolean = true) = WholePicture(list, pictureWords(context.resources, list, "Mia"), names)

    private fun loader(answer: suspend (ImageRequest) -> Bitmap?) {
        val interceptor = Interceptor { chain ->
            val request = chain.request
            answer(request)?.let { SuccessResult(it.asImage(), request, DataSource.DISK) } ?: ErrorResult(null, request, IllegalStateException("none"))
        }
        SingletonImageLoader.setUnsafe(ImageLoader.Builder(context).components { add(interceptor) }.build())
    }

    private fun plain(color: Int) = Bitmap.createBitmap(tile.width, tile.height, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }

    @Test
    fun theLayout_isTheDesigners() {
        fun of(vararg sizes: Int) = WholeLayout.of(sizes.toList(), titleLines = 1).let { Triple(it.perLine, it.cardWidth.roundToInt(), it.height) }

        assertEquals(Triple(9, 96, 1271), of(4, 10, 8, 5, 3))
        assertEquals(Triple(14, 60, 1325), of(13, 29, 34, 19, 12))
        assertEquals(Triple(15, 56, 2121), of(26, 36, 109, 73, 23))
    }

    @Test
    fun aListOfAnyLength_fitsThePicture_andSixHundredStayVisible() {
        for (cards in listOf(1, 5, 24, 40, 41, 150, 300, 450, WholeLayout.MOST_CARDS)) {
            val layout = WholeLayout.of(listOf(cards / 2, cards - cards / 2, 0), titleLines = 2)
            assertTrue("$cards cards: ${layout.height}", layout.height in 1080..2160)
            assertTrue("$cards cards: ${layout.cardWidth}", layout.cardWidth >= 36f)
        }
    }

    @Test
    fun everyRankedCard_isOnIt_insideItsRow_andTheDeckIsNot() {
        val picture = picture(board(listOf(26, 36, 109, 73, 23), inDeck = 9))

        assertEquals((1L..267L).toList(), picture.cells.map { it.item.id })
        assertTrue(picture.cells.all { it.frame.right <= 1080 - 44 && it.frame.bottom < picture.bitmap.height - 44 })
        val places = picture.cells.map { it.frame.left.roundToInt() to it.frame.top.roundToInt() }
        assertEquals("no two in one place", places.size, places.distinct().size)
    }

    @Test
    fun aCover_isAskedForAsTheBoardAsks_soItsOwnCopyOnThePhoneServes() = runBlocking {
        val asked = ConcurrentLinkedQueue<ImageRequest>()
        loader {
            asked += it
            plain(Color.RED)
        }
        var done = 0
        drawCovers(context, picture(board(listOf(26, 36, 109, 73, 23))), tile) { done = it }

        assertEquals(267, done)
        assertEquals("each once", 267, asked.map { it.data }.distinct().size)
        assertEquals(267, asked.size)
        assertEquals(setOf(coil3.size.Size(tile.width, tile.height)), asked.map { it.sizeResolver.size() }.toSet())
    }

    @Test
    fun aCoverThatDidNotCome_leavesTheCardsName_andTheRestAreDrawn() = runBlocking {
        loader { if (it.data == "https://img.test/2.jpg") null else plain(Color.RED) }
        val picture = picture(board(listOf(60)), names = false)
        drawCovers(context, picture, tile) {}

        assertEquals(Color.RED, picture.at(0))
        assertNotEquals(Color.RED, picture.at(1))
        assertEquals(Color.RED, picture.at(59))
    }

    @Test
    fun coversThatNeverCome_areWaitedForOnlyWhileOthersDo() = runBlocking {
        loader { if (it.data == "https://img.test/3.jpg") awaitCancellation() else plain(Color.RED) }
        val picture = picture(board(listOf(60)), names = false)
        drawCovers(context, picture, tile, stalledAfterMs = 1_500) {}

        assertEquals(Color.RED, picture.at(59))
        assertNotEquals(Color.RED, picture.at(2))
    }

    @Test
    fun asItLooks() {
        val picture = picture(board(listOf(13, 29, 34, 0, 12), title = "Brawl Stars brawlers"))
        picture.cells.forEachIndexed { at, cell ->
            if (at % 7 == 6) picture.putName(cell) else picture.put(cell, plain(Color.HSVToColor(floatArrayOf(at * 37f % 360, .5f, .7f))))
        }
        picture.bitmap.captureRoboImage("src/test/screenshots/whole_picture.png")
    }

    @Test
    fun aShorterOne_hasNamesOnItsCards() {
        val picture = picture(board(listOf(4, 10, 8, 5, 3), title = "A name so long that it takes two lines of the picture"))
        picture.cells.forEachIndexed { at, cell -> picture.put(cell, plain(Color.HSVToColor(floatArrayOf(at * 37f % 360, .5f, .7f)))) }
        picture.bitmap.captureRoboImage("src/test/screenshots/whole_picture_named.png")
    }

    private fun WholePicture.at(index: Int) = cells[index].frame.let { bitmap.getPixel(it.centerX().toInt(), it.centerY().toInt()) }

    private companion object {
        val COLOURS = listOf("#F1948C", "#E8A76A", "#D6C15C", "#82C495", "#85B7DC")
    }
}
