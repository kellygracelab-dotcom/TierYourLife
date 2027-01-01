package com.artiuillab.tieryourlife.feature.tier.board.share

import android.content.Context
import android.graphics.Bitmap
import android.util.Size
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.size.Scale
import coil3.toBitmap
import com.artiuillab.tieryourlife.feature.tier.board.components.fetchInOrder
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardPicturePreviews
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.ceil

/** As many as the pictures' host is asked for at once; decoding has its own, lower bound in Coil. */
private const val COVERS_TOGETHER = 16

/** Nothing new for this long, as a tile on the board waits, and the rest are left as their names. */
internal const val STALLED_AFTER_MS = 8_000L

/** The site's smaller copies of a card's picture, one of which a tile shows. */
private const val SITE_COPIES = "$SHARE_LINK/img/"

/** Drawn up to this much larger than it is, a cover still looks sharp. */
private const val STRETCH_UNSEEN = 1.1f

/** A card's cover as a picture wants it: [width] by [height] pixels at least, of the part its focus shows. */
internal class WantedCover(val item: TierItem, val width: Float, val height: Float)

/**
 * Brings [wanted], each as it comes, and gives up on the rest once nothing new has come for [stalledAfterMs]. [tile] is
 * the board's own tile in pixels: asked for at that size the cover is the very copy the board keeps on the phone, so
 * only a card never shown goes to the network. [onCover] has it, or null, by its place in [wanted].
 */
internal suspend fun bringCovers(
    context: Context,
    wanted: List<WantedCover>,
    tile: Size,
    stalledAfterMs: Long = STALLED_AFTER_MS,
    onCover: suspend (at: Int, cover: Bitmap?) -> Unit,
) = coroutineScope {
    val loader = SingletonImageLoader.get(context)
    val done = MutableStateFlow(0)
    val work = launch {
        fetchInOrder(wanted.size, MutableStateFlow(wanted.size), COVERS_TOGETHER) { at ->
            onCover(at, loader.cover(context, wanted[at], tile))
            done.update { it + 1 }
        }
    }
    val watch = launch {
        done.collectLatest {
            delay(stalledAfterMs)
            work.cancel()
        }
    }
    work.join()
    watch.cancel()
}

/** Draws every cover of [picture] as it comes, and names the cards left without one. [onDrawn] hears how many are done. */
internal suspend fun drawCovers(
    context: Context,
    picture: WholePicture,
    tile: Size,
    stalledAfterMs: Long = STALLED_AFTER_MS,
    onDrawn: (Int) -> Unit,
) {
    val withCover = picture.cells.filter { it.item.imageUrl != null }
    val drawn = ConcurrentHashMap.newKeySet<WholePicture.Cell>()
    val done = AtomicInteger()
    bringCovers(context, withCover.map { it.wanted }, tile, stalledAfterMs) { at, cover ->
        if (cover != null) {
            withContext(Dispatchers.Default) { picture.put(withCover[at], cover) }
            // Nobody else has it: left to the collector, hundreds of them stood in memory at once.
            cover.recycle()
            drawn += withCover[at]
        }
        onDrawn(done.incrementAndGet())
    }
    withContext(Dispatchers.Default) { picture.cells.filterNot { it in drawn }.forEach(picture::putName) }
}

/**
 * The copy of it the board has shown, decoded for its place on the picture. Where that place is larger than a tile the
 * same file is read again, larger; the network is asked for a bigger copy only if this one would be stretched.
 */
internal suspend fun ImageLoader.cover(context: Context, wanted: WantedCover, tile: Size): Bitmap? {
    val address = wanted.item.imageUrl ?: return null
    val zoom = wanted.item.focus?.zoom ?: CoverFocus.MIN_ZOOM
    val onTile = Size(ceil(tile.width * zoom).toInt(), ceil(tile.height * zoom).toInt())
    val onPicture = Size(ceil(wanted.width * zoom).toInt(), ceil(wanted.height * zoom).toInt())
    val shown = CardPicturePreviews.get(address)?.key?.takeIf { it.startsWith(SITE_COPIES) }

    val came = (shown?.let { load(context, it, onPicture) } ?: load(context, address, onTile))?.let { first ->
        if (first.covers(onPicture)) first else load(context, first.request.data, onPicture) ?: first
    }
    val sharp = came?.takeIf { it.covers(onPicture) || it.request.data == address } ?: load(context, address, onPicture) ?: came
    return sharp?.image?.toBitmap()
}

private fun SuccessResult.covers(size: Size): Boolean =
    maxOf(size.width / image.width.toFloat(), size.height / image.height.toFloat()) <= STRETCH_UNSEEN

private suspend fun ImageLoader.load(context: Context, data: Any, size: Size): SuccessResult? {
    val request = ImageRequest.Builder(context)
        .data(data)
        .size(size.width, size.height)
        .scale(Scale.FILL)
        // Never enlarged on decoding, so its own size tells whether it is sharp here.
        .precision(Precision.INEXACT)
        // A hardware bitmap cannot be drawn onto a software canvas, and the board's own stay in memory: hundreds more would push them out.
        .allowHardware(false)
        .memoryCachePolicy(CachePolicy.DISABLED)
        .build()
    return execute(request) as? SuccessResult
}
