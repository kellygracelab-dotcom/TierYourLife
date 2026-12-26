package com.artiuillab.tieryourlife.feature.tier.data.remote.api

import coil3.intercept.Interceptor
import coil3.request.ImageResult
import coil3.request.SuccessResult
import coil3.size.Precision
import coil3.size.Scale
import coil3.size.Size
import coil3.size.pxOrElse
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import kotlin.math.ceil

/** The web's copies of a published card picture, by width. */
internal val CARD_COPY_WIDTHS = listOf(200, 400, 800, 1200)

/** And of a section's or a topic's picture, uploaded at 1600×1000. */
internal val SECTION_COPY_WIDTHS = listOf(480, 800, 1600)

/** A copy's height is rounded on the server, a decoded size on the phone. */
private const val ROUNDING_PX = 1

/**
 * A published list's card picture comes as the smallest of the web's copies
 * that covers the tile on this screen, in pixels; bigger than the largest, it
 * stays the original. A full-size picture shown at a tile's size made a list
 * of 177 cards 28 MB on the site (Designer, 25.11). A copy that does not come,
 * missing or failed, gives way to the original, so no card stays grey.
 *
 * The copies are cut by width, so a wide picture cropped into a tall tile
 * needs a wider copy than the tile: the first one that came tells its shape,
 * and one that falls short is followed by the copy, or the original, that
 * does cover it, rather than stretched (Danylo, 28.11: "не мыльно").
 *
 * A section's and a topic's picture the same way: the original of a tile 484
 * pixels wide was up to 319 KB and left the web's cache after a minute, so on
 * a first launch the tiles filled after the covers under them (24.12).
 */
class SmallCardCopies : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val tile = Tile.of(chain.size)
        val path = (chain.request.data as? String)?.toHttpUrlOrNull()?.let(::copiedPath)
        val copy = if (tile != null && path != null) coveringCopy(chain, path, tile) else null
        return copy ?: chain.proceed()
    }

    /** Null where the original is to come instead. */
    private suspend fun coveringCopy(chain: Interceptor.Chain, path: String, tile: Tile): ImageResult? {
        val request = chain.request
        val widths = copyWidthsOf(path)
        var covering: ImageResult? = null
        var width = copyWidthFor(chain.size, widths, request.scale)
        while (width != null) {
            // Never enlarged on decoding, so the picture's own size tells whether it covers.
            val came = chain.withRequest(request.newBuilder().data(copyUrl(path, width)).precision(Precision.INEXACT).build()).proceed()
            val next = if (came is SuccessResult) nextFor(came.image.width, came.image.height, width, tile, request.scale, widths) else Cover.Original
            if (next == Cover.Enough) covering = came
            width = (next as? Cover.Copy)?.width
        }
        return covering
    }
}

internal data class Tile(val width: Int, val height: Int) {
    companion object {
        fun of(size: Size): Tile? {
            val width = size.width.pxOrElse { 0 }
            val height = size.height.pxOrElse { 0 }
            return if (width > 0 && height > 0) Tile(width, height) else null
        }
    }
}

internal sealed interface Cover {
    data object Enough : Cover
    data object Original : Cover
    data class Copy(val width: Int) : Cover
}

/** The widths the web keeps for this kind of picture; none for an avatar. */
internal fun copyWidthsOf(path: String): List<Int> = when (path.substringBefore('/')) {
    "published" -> CARD_COPY_WIDTHS
    "sections", "topics" -> SECTION_COPY_WIDTHS
    else -> emptyList()
}

/**
 * The first copy to ask for a tile of [size]: wide enough for its longer side,
 * which covers any picture no wider than it is tall, or as wide as the tile
 * where the picture is fitted whole; null for an unknown size or one past the
 * largest copy.
 */
internal fun copyWidthFor(size: Size, widths: List<Int> = CARD_COPY_WIDTHS, scale: Scale = Scale.FILL): Int? {
    val width = size.width.pxOrElse { 0 }
    val longer = maxOf(width, size.height.pxOrElse { 0 })
    if (longer <= 0) return null
    val needed = if (scale == Scale.FIT && width > 0) width else longer
    return widths.firstOrNull { needed <= it }
}

/**
 * After the copy [asked] wide came as [width]×[height]: whether it covers the
 * [tile] without being enlarged, and if not, the copy that would. A copy
 * narrower than asked is already the whole original.
 */
internal fun nextFor(width: Int, height: Int, asked: Int, tile: Tile, scale: Scale, widths: List<Int> = CARD_COPY_WIDTHS): Cover {
    if (width <= 0 || height <= 0) return Cover.Enough
    val covers = when (scale) {
        Scale.FILL -> width + ROUNDING_PX >= tile.width && height + ROUNDING_PX >= tile.height
        Scale.FIT -> width + ROUNDING_PX >= tile.width || height + ROUNDING_PX >= tile.height
    }
    if (covers || width < asked) return Cover.Enough
    val widthForHeight = ceil(tile.height.toDouble() * width / height).toInt()
    val needed = when (scale) {
        Scale.FILL -> maxOf(tile.width, widthForHeight)
        Scale.FIT -> minOf(tile.width, widthForHeight)
    }
    return widths.firstOrNull { it > asked && it >= needed }?.let { Cover.Copy(it) } ?: Cover.Original
}
