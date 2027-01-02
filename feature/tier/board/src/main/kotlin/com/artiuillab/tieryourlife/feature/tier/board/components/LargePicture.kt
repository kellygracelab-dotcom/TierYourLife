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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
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
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.SmallOriginals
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
 * comes, and the small one alone if it never does. The large one fades in where the small one stands and keeps that
 * room, though it be a little soft: a jump is worse (Designer, 26.12). Nobody having seen the small one [onScreen], or
 * once it is seen again, it has its own size. [closer] asks for that many times the frame's pixels, for a picture
 * zoomed into. [onDrawn] is told the room the picture takes, in pixels. [over] stands on the picture itself rather than on the frame around it.
 */
@Composable
internal fun LargePicture(
    item: TierItem,
    modifier: Modifier = Modifier,
    closer: Int = 1,
    onScreen: Boolean = true,
    onDrawn: (Size) -> Unit = {},
    over: @Composable BoxScope.() -> Unit = {},
) {
    val address = item.imageUrl ?: return
    val context = LocalContext.current
    val returns = LocalNetworkReturns.current
    val pictures = LocalLargePictures.current
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        // Another window lays the screen out anew, and the picture with it.
        val sharpening = remember(address, pictures) { Sharpening(pictures?.inMemory(address), original = SmallOriginals[address]) }
        if (!onScreen) SideEffect { sharpening.outOfSight() }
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
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    scaleX = sharpening.smallScale
                    scaleY = sharpening.smallScale
                },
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
                    scaleX = sharpening.largeScale
                    scaleY = sharpening.largeScale
                },
                onSuccess = { state ->
                    val came = state.result.asLarge()
                    sharpening.came(came, onScreen)
                    if (closer == 1) pictures?.came(address, came)
                },
            )
        }
        sharpening.drawn?.let { drawn ->
            SideEffect { onDrawn(drawn) }
            Box(with(LocalDensity.current) { Modifier.size(drawn.width.toDp(), drawn.height.toDp()) }, content = over)
        }
    }
}

/**
 * The large copy over the small one, both in the middle of [frame]; there at once for one [seen] before. Where the
 * [original] is known to be a small one, the small copy takes no more room than it from the start.
 */
@Stable
internal class Sharpening(seen: Large?, private val original: Size? = null) {
    private val way = Animatable(if (seen == null) 0f else 1f)

    /** The room the small copy took is the large one's too, however far that stretches it: nothing moves under the eye. */
    private var held by mutableStateOf(false)
    var frame by mutableStateOf(Size.Zero)
    var small by mutableStateOf<Size?>(null)
    var large by mutableStateOf(seen)
        private set

    val progress: Float get() = way.value
    val isDone: Boolean by derivedStateOf { progress == 1f }

    private val smallDrawn get() = small?.let { it * fitScale(it, original?.let { own -> own * sharpScale(own, frame) } ?: frame) }

    /** The room the picture takes on the screen now. */
    val drawn: Size? get() = large?.let { it.pixels * sharpScale(it.pixels, frame) * largeScale } ?: smallDrawn

    /** What the small copy is drawn at, of the size that fills the frame. */
    val smallScale: Float get() = small?.let { copy -> smallDrawn?.let { it.width / (copy.width * fitScale(copy, frame)) } } ?: 1f

    /** What the large copy is drawn at, of the size it may be stretched to. */
    val largeScale: Float get() {
        val own = large?.pixels ?: return 1f
        val room = smallDrawn?.takeIf { held } ?: return 1f
        return fitScale(own, room) / sharpScale(own, frame)
    }

    /** [onScreen] when the small copy is looked at. */
    fun came(large: Large, onScreen: Boolean) {
        if (this.large == null) held = onScreen && small != null
        this.large = large
    }

    /** Out of sight it goes back to its own size, and is met at that. */
    fun outOfSight() {
        held = false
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
