package com.artiuillab.tieryourlife.feature.community.data.picture

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import java.io.IOException
import java.io.InputStream

// The same as account's face reading (UprightCut there), which the module rules keep out of reach.

/** A rectangle in pixels, right and bottom excluded. */
internal data class PixelRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/** What to take of the picture as it stands upright and full size, and how far to shrink it while decoding. */
internal data class CutPlan(val cut: PixelRect, val sample: Int)

/** More than this many pixels at once is a whole large photo; decoding without a cut is shrunk below it. */
internal const val MAX_DECODED_PIXELS = 8_000_000L

private const val QUARTER_TURN = 90f
private const val HALF_TURN = 180f
private const val THREE_QUARTER_TURN = 270f

private class NothingToCut : IOException("Nothing to cut")

/**
 * Only the planned cut of the picture, upright and shrunk by its sample: a small cut of a large photo never
 * holds the whole photo in memory. [plan] is asked with the upright size; null when there is nothing to cut.
 */
internal fun decodeUprightCut(resolver: ContentResolver, uri: Uri, plan: (width: Int, height: Int) -> CutPlan?): Bitmap? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        try {
            // Turns the picture the way the camera held it, and decodes no more than the crop.
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                val width = info.size.width
                val height = info.size.height
                val (cut, sample) = plan(width, height) ?: throw NothingToCut()
                val shrunkWidth = (width / sample).coerceAtLeast(1)
                val shrunkHeight = (height / sample).coerceAtLeast(1)
                decoder.setTargetSize(shrunkWidth, shrunkHeight)
                decoder.crop = cut.shrunk(width, height, shrunkWidth, shrunkHeight).toRect()
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } catch (_: NothingToCut) {
            null
        } catch (_: ImageDecoder.DecodeException) {
            // Not a picture, or one broken partway: the same as the old decoder's null.
            null
        }
    } else {
        decodeUprightCutTheOldWay(plan) { resolver.openInputStream(uri) }
    }

/** The upright size, for a picture measured before it is cut; null when it cannot be read. */
internal fun uprightSizeOf(open: () -> InputStream?): Pair<Int, Int>? {
    val bounds = boundsOf(open) ?: return null
    val turned = orientationOf(open) in QUARTER_TURNS
    return if (turned) bounds.outHeight to bounds.outWidth else bounds.outWidth to bounds.outHeight
}

private fun decodeUprightCutTheOldWay(plan: (width: Int, height: Int) -> CutPlan?, open: () -> InputStream?): Bitmap? {
    val bounds = boundsOf(open) ?: return null
    val orientation = orientationOf(open)
    val turned = orientation in QUARTER_TURNS
    val (cut, sample) = plan(
        if (turned) bounds.outHeight else bounds.outWidth,
        if (turned) bounds.outWidth else bounds.outHeight,
    ) ?: return null
    val raw = cut.inRaw(orientation, bounds.outWidth, bounds.outHeight)
    val piece = decodeRegion(open, raw, sample) ?: decodeWithinBudget(open, raw, sample, bounds) ?: return null
    return turnUpright(piece, orientation)
}

private fun decodeRegion(open: () -> InputStream?, raw: PixelRect, sample: Int): Bitmap? {
    val region = try {
        @Suppress("DEPRECATION")
        open()?.use { BitmapRegionDecoder.newInstance(it, false) }
    } catch (_: IOException) {
        // Not a format with a region decoder: decoded whole, within the budget.
        null
    } ?: return null
    return try {
        region.decodeRegion(raw.toRect(), BitmapFactory.Options().apply { inSampleSize = sample })
    } finally {
        region.recycle()
    }
}

/** The whole picture, shrunk until it fits [MAX_DECODED_PIXELS], then the cut of it. */
private fun decodeWithinBudget(open: () -> InputStream?, raw: PixelRect, sample: Int, bounds: BitmapFactory.Options): Bitmap? {
    var shrink = sample
    while (bounds.outWidth.toLong() / shrink * (bounds.outHeight.toLong() / shrink) > MAX_DECODED_PIXELS) shrink *= 2
    val whole = open()?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = shrink }) } ?: return null
    val piece = raw.shrunk(bounds.outWidth, bounds.outHeight, whole.width, whole.height)
    val cut = Bitmap.createBitmap(whole, piece.left, piece.top, piece.width, piece.height)
    if (cut !== whole) whole.recycle()
    return cut
}

/** Measuring only, decodeStream always answers null; what counts is whether the file opened and had a size. */
private fun boundsOf(open: () -> InputStream?): BitmapFactory.Options? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open()?.use { BitmapFactory.decodeStream(it, null, bounds) }
    return bounds.takeIf { it.outWidth > 0 && it.outHeight > 0 }
}

private fun orientationOf(open: () -> InputStream?): Int =
    open()?.use { stream -> ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
        ?: ExifInterface.ORIENTATION_NORMAL

private val QUARTER_TURNS = setOf(
    ExifInterface.ORIENTATION_ROTATE_90,
    ExifInterface.ORIENTATION_ROTATE_270,
    ExifInterface.ORIENTATION_TRANSPOSE,
    ExifInterface.ORIENTATION_TRANSVERSE,
)

/**
 * Where a rectangle of the upright picture lies in the picture as stored, [rawWidth] by [rawHeight], before
 * [orientation] turns it: the cut is chosen upright, the old decoder reads the file as it is.
 */
internal fun PixelRect.inRaw(orientation: Int, rawWidth: Int, rawHeight: Int): PixelRect = when (orientation) {
    ExifInterface.ORIENTATION_ROTATE_90 -> PixelRect(top, rawHeight - right, bottom, rawHeight - left)
    ExifInterface.ORIENTATION_ROTATE_180 -> PixelRect(rawWidth - right, rawHeight - bottom, rawWidth - left, rawHeight - top)
    ExifInterface.ORIENTATION_ROTATE_270 -> PixelRect(rawWidth - bottom, left, rawWidth - top, right)
    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> PixelRect(rawWidth - right, top, rawWidth - left, bottom)
    ExifInterface.ORIENTATION_FLIP_VERTICAL -> PixelRect(left, rawHeight - bottom, right, rawHeight - top)
    ExifInterface.ORIENTATION_TRANSPOSE -> PixelRect(top, left, bottom, right)
    ExifInterface.ORIENTATION_TRANSVERSE -> PixelRect(rawWidth - bottom, rawHeight - right, rawWidth - top, rawHeight - left)
    else -> this
}

/** The same part of a picture [width] by [height] once it is [toWidth] by [toHeight], never empty and never outside. */
internal fun PixelRect.shrunk(width: Int, height: Int, toWidth: Int, toHeight: Int): PixelRect {
    val left = (left.toLong() * toWidth / width).toInt().coerceIn(0, toWidth - 1)
    val top = (top.toLong() * toHeight / height).toInt().coerceIn(0, toHeight - 1)
    val right = (right.toLong() * toWidth / width).toInt().coerceIn(left + 1, toWidth)
    val bottom = (bottom.toLong() * toHeight / height).toInt().coerceIn(top + 1, toHeight)
    return PixelRect(left, top, right, bottom)
}

private fun PixelRect.toRect() = Rect(left, top, right, bottom)

private fun turnUpright(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(QUARTER_TURN)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(HALF_TURN)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(THREE_QUARTER_TURN)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.postRotate(QUARTER_TURN)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.postRotate(THREE_QUARTER_TURN)
            matrix.postScale(-1f, 1f)
        }
        else -> return bitmap
    }
    val turned = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    if (turned !== bitmap) bitmap.recycle()
    return turned
}
