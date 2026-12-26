package com.artiuillab.tieryourlife.feature.tier.board.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.ScaleFactor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.IntSize
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Precision
import coil3.size.Scale
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.Large
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.LocalLargePictures
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.asLarge
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.largeRequest
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import kotlin.math.min

/** A picture drawn past this many times its own pixels starts to blur: margins are better (Designer, 25.12). */
internal const val SHARP_UP_TO = 1.25f

/** The small copy under the large one while that is on its way, in pixels: about a tile. */
private const val SMALL_COPY_PX = 200

/** How long the sharp picture takes to come over the small one. */
private const val SHARPEN_MILLIS = 180

/**
 * A card's whole picture, never cropped: the small copy the tile already has at once, the large one over it when it
 * comes, and the small one alone if it never does. The large one fades in where the small one stands and, when it may
 * not be stretched that far, settles to its own size. One seen before is sharp at once. [closer] asks for
 * that many times the frame's pixels, for a picture zoomed into. [over] stands on the picture itself rather than on
 * the frame around it.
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
    val pictures = LocalLargePictures.current
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val seen = remember(address) { pictures?.inMemory(address) }
        val sharpening = remember(address) { Sharpening(seen) }
        sharpening.frame = Size(width.toFloat(), height.toFloat())
        val still = LocalInspectionMode.current
        LaunchedEffect(sharpening, sharpening.large != null) { if (sharpening.large != null) sharpening.settle(still) }
        if (!sharpening.isDone) {
            val preview = remember(address) { shownBefore(address, item.attribution?.originalUrl) }
            val request = remember(address, preview, returns) {
                ImageRequest.Builder(context).data(address).size(SMALL_COPY_PX).scale(Scale.FILL).precision(Precision.INEXACT)
                    .placeholderMemoryCacheKey(preview).build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().graphicsLayer { scaleBy(sharpening.smallScale) },
                onLoading = { state -> state.painter?.intrinsicSize?.takeIf { it.isDrawable() }?.let { sharpening.small = it } },
                onSuccess = { state -> sharpening.small = state.result.pixels() },
            )
        }
        if (sharpening.large != null || pictures?.isComing(address) != true) {
            val asked = pictures?.window?.takeIf { it != IntSize.Zero } ?: IntSize(width, height)
            val request = remember(address, asked, closer, returns) {
                largeRequest(context, address, asked.width * closer, asked.height * closer).placeholderMemoryCacheKey(sharpening.large?.key).build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = WholeAndSharp,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    alpha = sharpening.progress
                    scaleBy(sharpening.largeScale)
                },
                onSuccess = { state ->
                    val came = state.result.asLarge()
                    sharpening.large = came
                    if (closer == 1) pictures?.came(address, came)
                },
            )
        }
        sharpening.drawn?.let { drawn ->
            Box(with(LocalDensity.current) { Modifier.size(drawn.width.toDp(), drawn.height.toDp()) }, content = over)
        }
    }
}

private fun GraphicsLayerScope.scaleBy(scale: Float) {
    scaleX = scale
    scaleY = scale
}

/** The way from the small copy to the large one, both in the middle of [frame]; over at once for one [seen] before. */
@Stable
internal class Sharpening(seen: Large?) {
    private val way = Animatable(if (seen == null) 0f else 1f)
    var frame by mutableStateOf(Size.Zero)
    var small by mutableStateOf<Size?>(null)
    var large by mutableStateOf(seen)

    val progress: Float get() = way.value
    val isDone: Boolean by derivedStateOf { way.value == 1f }

    private val smallDrawn get() = small?.let { it * fitScale(it, frame) }
    private val largeDrawn get() = large?.let { it.pixels * sharpScale(it.pixels, frame) }

    /** The room the picture takes on the screen now. */
    val drawn: Size? get() {
        val to = largeDrawn ?: return smallDrawn
        return smallDrawn?.let { lerp(it, to, progress) } ?: to
    }

    /** What each copy is drawn at, of its own size, for both to stand in the same place all the way. */
    val smallScale: Float get() = scaleOf(smallDrawn)
    val largeScale: Float get() = scaleOf(largeDrawn)

    private fun scaleOf(own: Size?): Float {
        val now = drawn ?: return 1f
        return if (own == null || own.width <= 0f) 1f else now.width / own.width
    }

    suspend fun settle(still: Boolean) {
        if (still) way.snapTo(1f) else way.animateTo(1f, tween(SHARPEN_MILLIS))
    }
}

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
