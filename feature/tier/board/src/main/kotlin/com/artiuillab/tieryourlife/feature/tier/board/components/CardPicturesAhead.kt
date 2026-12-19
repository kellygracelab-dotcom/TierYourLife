package com.artiuillab.tieryourlife.feature.tier.board.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.size.Scale
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.ceil

/** One card's picture as its tile asks for it: [zoom] as a close crop decodes it larger. */
data class CardAhead(val id: Long, val url: String, val tile: DpSize, val zoom: Float = CoverFocus.MIN_ZOOM)

/**
 * The cards' pictures in the order a reader meets them: the ranked rows' and the pool's taken in turn, as
 * both are on screen from the start (a list with nothing ranked is all pool, a ranked one has an empty pool).
 */
fun cardsInShownOrder(list: TierList, rowTile: DpSize, poolTile: DpSize): List<CardAhead> {
    fun ahead(tile: DpSize) = { item: TierItem ->
        item.imageUrl?.let { CardAhead(item.id, it, tile, item.focus?.zoom ?: CoverFocus.MIN_ZOOM) }
    }
    val ranked = list.tiers.filterNot { it.isPool }.flatMap { it.items }.mapNotNull(ahead(rowTile))
    val pool = list.tiers.filter { it.isPool }.flatMap { it.items }.mapNotNull(ahead(poolTile))
    return buildList(ranked.size + pool.size) {
        for (i in 0 until maxOf(ranked.size, pool.size)) {
            ranked.getOrNull(i)?.let(::add)
            pool.getOrNull(i)?.let(::add)
        }
    }
}

/**
 * How far into [ids] pictures are asked for: [ahead] cards past the furthest one drawn, so a list of
 * two thousand is fetched as it is scrolled to rather than all at once.
 */
class PicturesWindow(ids: List<Long>, private val ahead: Int) {
    private val position = HashMap<Long, Int>(ids.size).apply { ids.forEachIndexed { at, id -> putIfAbsent(id, at) } }
    private val count = ids.size
    private val mutableReach = MutableStateFlow(minOf(ahead, count))

    /** How many of the cards, from the first, may be fetched now. */
    val reach: StateFlow<Int> = mutableReach.asStateFlow()

    fun drawn(id: Long) {
        val at = position[id] ?: return
        mutableReach.update { maxOf(it, minOf(count, at + 1 + ahead)) }
    }
}

/** Fetches [count] things in their order, [parallel] at a time, each once [reach] has come past it. */
suspend fun fetchInOrder(count: Int, reach: StateFlow<Int>, parallel: Int, fetch: suspend (Int) -> Unit) = coroutineScope {
    val next = AtomicInteger(0)
    repeat(parallel) {
        launch {
            while (true) {
                val at = next.getAndIncrement()
                if (at >= count) break
                reach.first { it > at }
                fetch(at)
            }
        }
    }
}

/** Told of each card a tile draws, so pictures ahead of it are fetched; nothing where no board listens. */
val LocalCardDrawn = staticCompositionLocalOf<(Long) -> Unit> { {} }

/**
 * Asks for the cards' pictures ahead of the reader, at the size their tiles ask, so a scrolled-to tile
 * finds its picture in memory instead of starting then (Danylo 19.12: grey tiles while scrolling a pool).
 * Leaving the board cancels what is still on its way. Returns what a tile tells when drawn.
 */
@Composable
internal fun rememberCardPicturesAhead(boardId: Long, cards: List<CardAhead>): (Long) -> Unit {
    val context = LocalContext.current
    val density = LocalDensity.current
    val window = remember(boardId, cards) { PicturesWindow(cards.map { it.id }, CARDS_AHEAD) }
    LaunchedEffect(window, cards, density) {
        val loader = SingletonImageLoader.get(context)
        fetchInOrder(cards.size, window.reach, PARALLEL_PICTURES) { at ->
            val card = cards[at]
            val width = with(density) { card.tile.width.toPx() } * card.zoom
            val height = with(density) { card.tile.height.toPx() } * card.zoom
            // As ItemTile's FocusedImage asks: its size, cropped to fill.
            loader.execute(ImageRequest.Builder(context).data(card.url).size(ceil(width).toInt(), ceil(height).toInt()).scale(Scale.FILL).build())
        }
    }
    return window::drawn
}

/** A whole pool of an ordinary list (the design brief of 19.12), and a window over one of thousands. */
private const val CARDS_AHEAD = 300

/** As many as a phone's connection carries at once without starving the tiles on screen. */
private const val PARALLEL_PICTURES = 4
