package com.artiuillab.tieryourlife.feature.tier.board.components.picture

import android.content.Context
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntSize
import coil3.SingletonImageLoader
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Precision
import coil3.size.Scale
import com.artiuillab.tieryourlife.feature.tier.board.components.largeAddress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** A large copy that came: its own pixels, where the loader keeps it, and the frame it was asked for. */
internal class Large(val pixels: Size, val key: MemoryCache.Key?, val frame: IntSize)

internal fun SuccessResult.asLarge(frame: IntSize) = Large(Size(image.width.toFloat(), image.height.toFloat()), memoryCacheKey, frame)

/** The large copy of [address] for a frame of [width] by [height] pixels. */
internal fun largeRequest(context: Context, address: String, width: Int, height: Int): ImageRequest.Builder =
    ImageRequest.Builder(context)
        .data(largeAddress(address, width))
        .size(width, height)
        .scale(Scale.FIT)
        // Never enlarged on decoding, so its own size tells how far it may be stretched.
        .precision(Precision.INEXACT)

/**
 * The board's large copies: asked for as a finger comes down on what opens one, not when the screen is already open
 * (Danylo, 26.12: blurred at first), and remembered, so one seen before is sharp at once.
 */
@Stable
internal class LargePictures(private val context: Context, private val window: IntSize, private val scope: CoroutineScope) {
    private val coming = mutableStateSetOf<String>()
    private val came = HashMap<String, Large>()

    fun ask(address: String) {
        if (window == IntSize.Zero || address in coming || inMemory(address, window) != null) return
        coming += address
        scope.launch {
            try {
                val request = largeRequest(context, address, window.width, window.height).build()
                (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.let { came(address, it.asLarge(window)) }
            } finally {
                coming -= address
            }
        }
    }

    /** On its way: whoever shows it waits for that one rather than asking for a second. */
    fun isComing(address: String): Boolean = address in coming

    fun came(address: String, large: Large) {
        came[address] = large
    }

    /** One seen before and still kept, if it was asked for no smaller a [frame]: the details' own is too small for the whole screen. */
    fun inMemory(address: String, frame: IntSize): Large? = came[address]?.takeIf { large ->
        large.key != null && large.frame.width >= frame.width && large.frame.height >= frame.height && SingletonImageLoader.get(context).memoryCache?.get(large.key) != null
    }
}

@Composable
internal fun rememberLargePictures(): LargePictures {
    val context = LocalContext.current
    val window = LocalWindowInfo.current.containerSize
    val scope = rememberCoroutineScope()
    return remember(context, window, scope) { LargePictures(context, window, scope) }
}

/** Null where no board stands around the picture. */
internal val LocalLargePictures = staticCompositionLocalOf<LargePictures?> { null }

/** Calls [onPress] as a finger comes down, and leaves the touch to whoever it is for. */
internal fun Modifier.onPress(key: Any?, onPress: () -> Unit): Modifier = pointerInput(key) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        onPress()
    }
}
