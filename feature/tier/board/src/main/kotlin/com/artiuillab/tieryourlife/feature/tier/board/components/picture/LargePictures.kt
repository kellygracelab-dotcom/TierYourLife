package com.artiuillab.tieryourlife.feature.tier.board.components.picture

import android.content.Context
import android.net.ConnectivityManager
import android.util.LruCache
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
import androidx.core.content.getSystemService
import coil3.SingletonImageLoader
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Precision
import coil3.size.Scale
import com.artiuillab.tieryourlife.feature.tier.board.components.largeAddress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A large copy that came: its own pixels, and where the loader keeps it. */
internal class Large(val pixels: Size, val key: MemoryCache.Key?)

internal fun SuccessResult.asLarge() = Large(Size(image.width.toFloat(), image.height.toFloat()), memoryCacheKey)

/** Pictures that turned out smaller than the screen, for as long as the app runs: a turned screen has their size at once. */
internal object SmallOriginals {
    private val sizes = LruCache<String, Size>(512)

    operator fun get(address: String): Size? = sizes[address]
    operator fun set(address: String, own: Size) {
        sizes.put(address, own)
    }
}

/** The large copy of [address] for a frame of [width] by [height] pixels. */
internal fun largeRequest(context: Context, address: String, width: Int, height: Int): ImageRequest.Builder =
    ImageRequest.Builder(context)
        .data(largeAddress(address, width))
        .size(width, height)
        .scale(Scale.FIT)
        // Under a key of its own: a small copy that came later took the large one's place in memory.
        .memoryCacheKeyExtra("copy", "large")
        // Never enlarged on decoding, so its own size tells how far it may be stretched.
        .precision(Precision.INEXACT)

/**
 * The board's large copies: asked for while a card is picked, or at the latest as a finger comes down on what opens one,
 * not when the screen is already open (Danylo, 26.12: blurred at first), and remembered, so one seen before is sharp at
 * once. Every one is asked for at the [window]'s size: a frame settles by a pixel or by a bar after its first layout,
 * and each time the download began anew.
 */
@Stable
internal class LargePictures(private val context: Context, val window: IntSize, private val scope: CoroutineScope) {
    private val coming = mutableStateSetOf<String>()
    private val came = HashMap<String, Large>()
    private val ahead = HashMap<String, Job>()

    /** It is about to be shown, so nothing cuts it short any more. */
    fun ask(address: String) {
        ahead -= address
        start(address)
    }

    /**
     * For as long as this runs the picture may be wanted: asked for after a moment, so that cards placed one after
     * another download nothing, and dropped with the call unless [ask] came in between. Not where data is saved.
     */
    suspend fun askAhead(address: String) {
        delay(AHEAD_AFTER_MILLIS)
        if (context.savesData()) return
        ahead[address] = start(address) ?: return
        try {
            awaitCancellation()
        } finally {
            ahead.remove(address)?.cancel()
        }
    }

    private fun start(address: String): Job? {
        if (window == IntSize.Zero || address in coming || inMemory(address) != null) return null
        coming += address
        // Undispatched: one cancelled before its first step still leaves [coming].
        return scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                val request = largeRequest(context, address, window.width, window.height).build()
                (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.let { came(address, it.asLarge()) }
            } finally {
                coming -= address
            }
        }
    }

    /** On its way: whoever shows it waits for that one rather than asking for a second. */
    fun isComing(address: String): Boolean = address in coming

    fun came(address: String, large: Large) {
        came[address] = large
        // Not enlarged on decoding: one that does not fill the window is the original itself.
        if (large.pixels.width < window.width && large.pixels.height < window.height) SmallOriginals[address] = large.pixels
    }

    fun inMemory(address: String): Large? = came[address]?.takeIf { large ->
        large.key != null && SingletonImageLoader.get(context).memoryCache?.get(large.key) != null
    }
}

/** The phone's own Data Saver, on a connection it counts. */
private fun Context.savesData(): Boolean = getSystemService<ConnectivityManager>()?.let {
    it.isActiveNetworkMetered && it.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
} ?: false

private const val AHEAD_AFTER_MILLIS = 300L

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
