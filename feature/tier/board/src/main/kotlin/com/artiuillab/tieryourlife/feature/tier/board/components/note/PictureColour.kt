package com.artiuillab.tieryourlife.feature.tier.board.components.note

import android.content.Context
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What is known of a picture's colour: [read] once it was looked at, with no [colour] for a grey one. */
@Immutable
internal class PictureColour(val read: Boolean, val colour: Color? = null)

private val kept = LruCache<String, PictureColour>(256)
private val Unread = PictureColour(read = false)

/** The mean of the coloured parts of the picture at [address]; of no address, that there is none. */
@Composable
internal fun pictureColour(address: String?): State<PictureColour> {
    val context = LocalContext.current
    return produceState(initialValue = knownColour(address), address) {
        value = knownColour(address)
        if (!value.read && address != null) value = read(context, address).also { kept.put(address, it) }
    }
}

/** What is known already, without looking. */
internal fun knownColour(address: String?): PictureColour = if (address == null) PictureColour(read = true) else kept[address] ?: Unread

private suspend fun read(context: Context, address: String): PictureColour {
    val request = ImageRequest.Builder(context)
        .data(address)
        .size(LOOKED_AT_PX)
        .precision(Precision.INEXACT)
        .allowHardware(false)
        .memoryCacheKeyExtra("copy", "colour")
        .build()
    val image = (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image ?: return PictureColour(read = true)
    return withContext(Dispatchers.Default) {
        val bitmap = image.toBitmap()
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        PictureColour(read = true, meanColour(pixels))
    }
}

/** Black, white and grey are left out; a picture that is hardly anything else has no colour. */
internal fun meanColour(pixels: IntArray): Color? {
    var coloured = 0
    var (red, green, blue) = longArrayOf(0, 0, 0)
    pixels.forEach { pixel ->
        val r = pixel shr 16 and 0xFF
        val g = pixel shr 8 and 0xFF
        val b = pixel and 0xFF
        val opaque = pixel ushr 24 >= 0x80
        if (opaque && maxOf(r, g, b) - minOf(r, g, b) >= COLOURED_FROM) {
            coloured++
            red += r
            green += g
            blue += b
        }
    }
    if (coloured == 0 || coloured < pixels.size * COLOURED_SHARE) return null
    return Color((red / coloured).toInt(), (green / coloured).toInt(), (blue / coloured).toInt())
}

private const val LOOKED_AT_PX = 64

/** Between the strongest and the weakest of red, green and blue. */
private const val COLOURED_FROM = 40
private const val COLOURED_SHARE = 0.03f
