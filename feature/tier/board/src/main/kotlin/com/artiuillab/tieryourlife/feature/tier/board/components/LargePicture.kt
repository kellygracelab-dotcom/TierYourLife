package com.artiuillab.tieryourlife.feature.tier.board.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.ScaleFactor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import coil3.compose.AsyncImage
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Precision
import coil3.size.Scale
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import kotlin.math.min

/** A picture drawn past this many times its own pixels starts to blur: margins are better (Designer, 25.12). */
internal const val SHARP_UP_TO = 1.25f

/** The small copy under the large one while that is on its way, in pixels: about a tile. */
private const val SMALL_COPY_PX = 200

/**
 * A card's whole picture, never cropped: the small copy the tile already has at once, the large one over it when it
 * comes, and the small one alone if it never does. [closer] asks for that many times the frame's pixels, for a
 * picture zoomed into. [over] stands on the picture itself rather than on the frame around it.
 */
@Composable
internal fun LargePicture(
    item: TierItem,
    modifier: Modifier = Modifier,
    closer: Int = 1,
    over: @Composable BoxScope.() -> Unit = {},
) {
    val address = item.imageUrl ?: return
    val context = LocalContext.current
    val returns = LocalNetworkReturns.current
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val frame = Size(width.toFloat(), height.toFloat())
        var small by remember(address) { mutableStateOf<Size?>(null) }
        var large by remember(address) { mutableStateOf<Large?>(null) }
        if (large == null) {
            val preview = remember(address) { shownBefore(address, item.attribution?.originalUrl) }
            val request = remember(address, preview, returns) {
                ImageRequest.Builder(context).data(address).size(SMALL_COPY_PX).scale(Scale.FILL).precision(Precision.INEXACT)
                    .placeholderMemoryCacheKey(preview).build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
                onLoading = { state -> state.painter?.intrinsicSize?.takeIf { it.isDrawable() }?.let { small = it } },
                onSuccess = { state -> small = state.result.pixels() },
            )
        }
        val request = remember(address, width, height, closer, returns) {
            ImageRequest.Builder(context)
                .data(largeAddress(address, width * closer))
                .size(width * closer, height * closer)
                .scale(Scale.FIT)
                // Never enlarged on decoding, so its own size tells how far it may be stretched.
                .precision(Precision.INEXACT)
                .placeholderMemoryCacheKey(large?.key)
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = WholeAndSharp,
            modifier = Modifier.fillMaxSize(),
            onSuccess = { state -> large = Large(state.result.pixels(), state.result.memoryCacheKey) },
        )
        val drawn = large?.let { it.pixels * sharpScale(it.pixels, frame) } ?: small?.let { it * fitScale(it, frame) }
        if (drawn != null) {
            Box(with(LocalDensity.current) { Modifier.size(drawn.width.toDp(), drawn.height.toDp()) }, content = over)
        }
    }
}

private class Large(val pixels: Size, val key: MemoryCache.Key?)

private fun SuccessResult.pixels() = Size(image.width.toFloat(), image.height.toFloat())

private fun Size.isDrawable() = this != Size.Unspecified && width > 0f && height > 0f

private fun fitScale(picture: Size, frame: Size): Float = min(frame.width / picture.width, frame.height / picture.height)

/** Whole in the frame, and no more than [SHARP_UP_TO] of its own pixels. */
internal fun sharpScale(picture: Size, frame: Size): Float = min(fitScale(picture, frame), SHARP_UP_TO)

private object WholeAndSharp : ContentScale {
    override fun computeScaleFactor(srcSize: Size, dstSize: Size): ScaleFactor = sharpScale(srcSize, dstSize).let { ScaleFactor(it, it) }
}

/**
 * Where the large copy is. Our own pictures keep their address: the loader takes the web's copy that covers the size
 * asked for, or the original. A TMDB address names its size, and the board keeps a tile's.
 */
internal fun largeAddress(address: String, widthPx: Int): String {
    val named = TMDB_SIZED.matchEntire(address) ?: return address
    val (host, size, file) = named.destructured
    val now = size.removePrefix("w").toIntOrNull() ?: return address
    val larger = if (widthPx <= TMDB_LARGE) "w$TMDB_LARGE" else "original"
    return if (now >= widthPx) address else "$host$larger/$file"
}

private const val TMDB_LARGE = 780
private val TMDB_SIZED = Regex("""(https://image\.tmdb\.org/t/p/)(w\d+|original)/([^/]+)""")
