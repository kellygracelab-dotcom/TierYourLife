package com.artiuillab.tieryourlife.feature.tier.board.components

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.size.Scale
import coil3.size.Size
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger

private val ROW = DpSize(64.dp, 90.dp)

private fun card(id: Long, url: String? = "https://img.test/$id.webp", focus: CoverFocus? = null) =
    TierItem(id = id, title = "Card $id", imageUrl = url, focus = focus)

private fun board(ranked: List<TierItem>, pool: List<TierItem>) = TierList(
    id = 7,
    title = "Board",
    tiers = listOf(
        Tier(id = 1, label = "S", colorLight = "#f00", colorDark = "#f00", items = ranked),
        Tier(id = 2, label = "", colorLight = "#000", colorDark = "#000", items = pool, isPool = true),
    ),
)

/** Danylo 19.12: a Community list's pool drew grey tiles while scrolled, its pictures asked for only once on screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CardPicturesAheadTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val asked = Collections.synchronizedList(mutableListOf<Triple<Any, Size, Scale>>())

    @OptIn(DelicateCoilApi::class)
    private fun recording() = SingletonImageLoader.setUnsafe(
        ImageLoader.Builder(context).components {
            add(
                Interceptor { chain ->
                    asked += Triple(chain.request.data, chain.size, chain.request.scale)
                    ErrorResult(null, chain.request, IllegalStateException("not fetched in a test"))
                },
            )
        }.build(),
    )

    @After
    fun reset() = SingletonImageLoader.reset()

    @Test
    fun theRowsAndThePool_takeTurns_inTheOrderAReaderMeetsThem() {
        val list = board(ranked = listOf(card(1), card(2), card(3, url = null)), pool = listOf(card(10), card(11), card(12), card(13)))

        val order = cardsInShownOrder(list, ROW, POOL_CARD)

        assertEquals(listOf(1L, 10L, 2L, 11L, 12L, 13L), order.map { it.id })
        assertEquals(ROW, order.first().tile)
        assertEquals(POOL_CARD, order[1].tile)
    }

    @Test
    fun aCloseCrop_isAskedForAsLargeAsItIsDrawn() {
        val list = board(ranked = emptyList(), pool = listOf(card(1, focus = CoverFocus(0.5f, 0.5f, 2f))))

        assertEquals(2f, cardsInShownOrder(list, ROW, POOL_CARD).single().zoom)
    }

    @Test
    fun theWindow_reachesAFixedWayPastTheFurthestCardDrawn_neverPastTheEnd() {
        val window = PicturesWindow((1L..300L).toList(), ahead = 120)
        assertEquals(120, window.reach.value)

        window.drawn(50)
        assertEquals(170, window.reach.value)
        window.drawn(30)
        assertEquals("not back for a card nearer the top", 170, window.reach.value)
        window.drawn(100)
        assertEquals(220, window.reach.value)
        window.drawn(299)
        assertEquals(300, window.reach.value)
        window.drawn(9_999)
        assertEquals(300, window.reach.value)
    }

    @Test
    fun fetching_goesInOrder_aFewAtATime_andWaitsForTheWindow() = runBlocking<Unit> {
        val reach = MutableStateFlow(5)
        val started = Collections.synchronizedList(mutableListOf<Int>())
        val running = AtomicInteger()
        var most = 0
        val gate = CompletableDeferred<Unit>()
        val job = launch {
            fetchInOrder(count = 8, reach = reach, parallel = 2) { at ->
                started += at
                most = maxOf(most, running.incrementAndGet())
                gate.await()
                running.decrementAndGet()
            }
        }
        withTimeout(5_000) { while (started.size < 2) yield() }
        assertEquals(listOf(0, 1), started.toList())

        gate.complete(Unit)
        withTimeout(5_000) { while (started.size < 5) yield() }
        repeat(20) { yield() }
        assertEquals("nothing past the window", (0..4).toList(), started.sorted())

        reach.value = 8
        job.join()
        assertEquals((0..7).toList(), started.sorted())
        assertTrue(most <= 2)
    }

    @Test
    fun aBoard_asksForTheFirstWindowOfPictures_atTheTilesSize_croppedAsTheTileDrawsIt() {
        recording()
        val pool = (1L..500L).map { card(it) }
        val cards = cardsInShownOrder(board(ranked = emptyList(), pool = pool), ROW, POOL_CARD)
        var drawn: (Long) -> Unit = {}
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f)) {
                drawn = rememberCardPicturesAhead(boardId = 7, cards = cards)
            }
        }

        composeRule.waitUntil(5_000) { asked.size >= 300 }
        composeRule.waitForIdle()
        assertEquals((1..300).map { "https://img.test/$it.webp" }, asked.map { it.first }.sortedBy { it.toString().filter(Char::isDigit).toInt() })
        asked.forEach { (_, size, scale) ->
            assertEquals(Size(104, 152), size)
            assertEquals(Scale.FILL, scale)
        }

        composeRule.runOnIdle { drawn(60) }
        composeRule.waitUntil(5_000) { asked.size >= 360 }
        composeRule.waitForIdle()
        assertEquals(360, asked.size)
    }
}
