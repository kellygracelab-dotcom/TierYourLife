package com.artiuillab.tieryourlife.feature.community.data.picture

import android.content.ContentResolver
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.core.graphics.scale
import com.artiuillab.tieryourlife.feature.community.domain.model.PictureCrop
import com.artiuillab.tieryourlife.feature.community.domain.repository.PictureSize
import java.io.ByteArrayOutputStream

private const val WEBP_QUALITY = 85

/** The picture's size as it stands upright; null when it cannot be read. */
internal fun uprightSize(resolver: ContentResolver, uri: Uri): PictureSize? =
    uprightSizeOf { resolver.openInputStream(uri) }?.let { (width, height) -> PictureSize(width, height) }

/**
 * The cut as a WebP at quality 85, 1600 × 1000 at most and 960 × 600 at least; null when it cannot be decoded
 * or is too small. Only the cut is decoded, never the whole photo around it.
 */
internal fun sectionPictureWebp(resolver: ContentResolver, uri: Uri, crop: PictureCrop): ByteArray? {
    var export: PixelCut? = null
    val piece = decodeUprightCut(resolver, uri) { width, height ->
        sectionCut(width, height, crop)?.let { cut ->
            export = cut
            CutPlan(PixelRect(cut.left, cut.top, cut.left + cut.width, cut.top + cut.height), sectionSampleSize(width, crop))
        }
    } ?: return null
    val cut = export ?: return null
    val exported = if (piece.width == cut.exportWidth && piece.height == cut.exportHeight) piece else piece.scale(cut.exportWidth, cut.exportHeight)
    val out = ByteArrayOutputStream()
    val written = exported.compress(webp(), WEBP_QUALITY, out)
    return out.toByteArray().takeIf { written }
}

/**
 * The whole picture as a WebP at quality 85, at [target], its own shape; shrunk while decoding as far as
 * still holds [target]. Null when it cannot be decoded.
 */
internal fun wholePictureWebp(resolver: ContentResolver, uri: Uri, target: PictureSize): ByteArray? {
    val whole = decodeUprightCut(resolver, uri) { width, height ->
        CutPlan(PixelRect(0, 0, width, height), wholeSampleSize(width, height, target))
    } ?: return null
    val exported = if (whole.width == target.width && whole.height == target.height) whole else whole.scale(target.width, target.height)
    val out = ByteArrayOutputStream()
    val written = exported.compress(webp(), WEBP_QUALITY, out)
    return out.toByteArray().takeIf { written }
}

/** How far a [width] by [height] picture can shrink while decoding and still hold [target]. */
internal fun wholeSampleSize(width: Int, height: Int, target: PictureSize): Int {
    var sample = 1
    while (width / (sample * 2) >= target.width && height / (sample * 2) >= target.height) {
        sample *= 2
    }
    return sample
}

@Suppress("DEPRECATION")
private fun webp(): Bitmap.CompressFormat =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
