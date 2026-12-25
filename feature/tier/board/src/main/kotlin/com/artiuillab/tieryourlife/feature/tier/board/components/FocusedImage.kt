package com.artiuillab.tieryourlife.feature.tier.board.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.ScaleFactor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.decode.DataSource
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.crossfade
import coil3.size.Scale
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardPicturePreviews
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import com.artiuillab.tieryourlife.feature.tier.domain.model.orDefaultFor
import com.artiuillab.tieryourlife.feature.tier.domain.sync.PicturesArrived
import java.io.File
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * A cover picture cut to whatever frame it is given by the one formula every
 * platform uses ([com.artiuillab.tieryourlife.feature.tier.domain.model.coverFrame]):
 * the chosen point in the middle, as far in as chosen, never past an edge.
 * Without a focus it is the centre, or a little above it on a tall picture.
 */
@Composable
fun FocusedImage(
    model: Any?,
    focus: CoverFocus?,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    crossfadeMillis: Int = 0,
    onError: (() -> Unit)? = null,
    cardPicture: String? = null,
    cardPictureBefore: String? = null,
    onFailure: ((Throwable) -> Unit)? = null,
    onShown: ((DataSource) -> Unit)? = null,
) {
    val zoom = focus?.zoom ?: CoverFocus.MIN_ZOOM
    val context = LocalContext.current
    // A preview or a screenshot shows the picture as it ends up: Coil's fade runs on the wall clock, not the test's.
    val fadeMillis = if (LocalInspectionMode.current) 0 else crossfadeMillis
    val preview = remember(cardPicture, cardPictureBefore) { shownBefore(cardPicture, cardPictureBefore) }
    val success = successOf(cardPicture, onShown)
    val arrival = arrivalOf(model)
    val error = errorOf(arrival, onError, onFailure)
    // A board draws hundreds of cards at their picture's own size: measuring each first is kept for a close crop.
    if (zoom <= CoverFocus.MIN_ZOOM) {
        val request = remember(model, fadeMillis, preview) {
            ImageRequest.Builder(context).data(model).placeholderMemoryCacheKey(preview).apply { if (fadeMillis > 0) crossfade(fadeMillis) }.build()
        }
        key(arrival?.came) {
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                contentScale = focusScale(focus),
                alignment = focusAlignment(focus),
                modifier = modifier,
                onSuccess = success,
                onError = error,
            )
        }
        return
    }
    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val request = remember(model, zoom, width, height, fadeMillis, preview) {
            ImageRequest.Builder(context)
                .data(model)
                .placeholderMemoryCacheKey(preview)
                .apply {
                    // Decoded as large as the zoom shows it, or a close crop would be a blur.
                    if (constraints.hasBoundedWidth && constraints.hasBoundedHeight) {
                        size(ceil(width * zoom).toInt(), ceil(height * zoom).toInt())
                        scale(Scale.FILL)
                    }
                    if (fadeMillis > 0) crossfade(fadeMillis)
                }
                .build()
        }
        key(arrival?.came) {
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                contentScale = focusScale(focus),
                alignment = focusAlignment(focus),
                modifier = Modifier.fillMaxSize(),
                onSuccess = success,
                onError = error,
            )
        }
    }
}

/** One of this phone's own pictures that was not here when asked for: still on its way from the account. */
private class Arrival {
    var missed by mutableStateOf(false)

    /** Drawn anew once, not again: a file that is here and will not open would be asked for without end. */
    var came by mutableStateOf(false)
}

/** Null for a picture from the web, which nothing brings to this phone. */
@Composable
private fun arrivalOf(model: Any?): Arrival? {
    val path = (model as? String)?.takeIf { File(it).isAbsolute } ?: return null
    val arrival = remember(path) { Arrival() }
    if (arrival.missed && !arrival.came) {
        LaunchedEffect(arrival) {
            PicturesArrived.await(path)
            arrival.came = true
        }
    }
    return arrival
}

private fun errorOf(arrival: Arrival?, onError: (() -> Unit)?, onFailure: ((Throwable) -> Unit)?): ((AsyncImagePainter.State.Error) -> Unit)? {
    if (arrival == null && onError == null && onFailure == null) return null
    return { failed ->
        arrival?.missed = true
        onError?.invoke()
        onFailure?.invoke(failed.result.throwable)
    }
}

/** What a picture that came is told to: the board's preview of a card's picture, and whoever waits for it. */
private fun successOf(cardPicture: String?, onShown: ((DataSource) -> Unit)?): ((AsyncImagePainter.State.Success) -> Unit)? {
    if (cardPicture == null && onShown == null) return null
    return { state ->
        cardPicture?.let { recordCardPreview(it, state.result) }
        onShown?.invoke(state.result.dataSource)
    }
}

/** A card moved from a catalogue's address to our copy keeps what it showed until the copy arrives. */
internal fun shownBefore(address: String?, before: String?): MemoryCache.Key? =
    (address?.let(CardPicturePreviews::get) ?: before?.let(CardPicturePreviews::get))?.let { MemoryCache.Key(it.key, it.extras) }

/** Remember only Coil’s cache key. Eviction still releases the pixels, and the final request always uses the board URL. */
fun recordCardPreview(address: String, result: SuccessResult) {
    val key = result.memoryCacheKey ?: return
    CardPicturePreviews.put(address, key.key, key.extras)
}

/** The largest crop for the frame, [CoverFocus.zoom] times closer. */
fun focusScale(focus: CoverFocus?): ContentScale = object : ContentScale {
    override fun computeScaleFactor(srcSize: Size, dstSize: Size): ScaleFactor {
        val fill = max(dstSize.width / srcSize.width, dstSize.height / srcSize.height) * (focus?.zoom ?: CoverFocus.MIN_ZOOM)
        return ScaleFactor(fill, fill)
    }
}

/** The focus point in the middle of the frame, held back from showing past an edge. */
fun focusAlignment(focus: CoverFocus?): Alignment = Alignment { size, space, _: LayoutDirection ->
    val (x, y) = focus.orDefaultFor(size.width.toDouble(), size.height.toDouble())
    IntOffset(
        x = -(x * size.width - space.width / 2f).coerceIn(0f, max(0, size.width - space.width).toFloat()).roundToInt(),
        y = -(y * size.height - space.height / 2f).coerceIn(0f, max(0, size.height - space.height).toFloat()).roundToInt(),
    )
}
