package com.artiuillab.tieryourlife.feature.account.data.picture

import android.content.ContentResolver
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.graphics.scale
import com.artiuillab.tieryourlife.feature.account.domain.model.FaceCrop
import java.io.ByteArrayOutputStream

internal const val FACE_EDGE_PX = 512

private const val JPEG_QUALITY = 85

/**
 * The photo as a [FACE_EDGE_PX] square JPEG: the square the person chose, or
 * the middle one when they chose none. Null when the picture cannot be decoded.
 * Only that square is decoded, never the whole photo around it.
 */
internal fun squareFaceJpeg(resolver: ContentResolver, uri: Uri, crop: FaceCrop?): ByteArray? {
    val cut = decodeUprightCut(resolver, uri) { width, height ->
        val square = faceSquare(width, height, crop)
        CutPlan(
            cut = PixelRect(square.left, square.top, square.left + square.side, square.top + square.side),
            sample = faceSampleSize(width, height, crop),
        )
    } ?: return null
    val face = if (cut.width == FACE_EDGE_PX && cut.height == FACE_EDGE_PX) cut else cut.scale(FACE_EDGE_PX, FACE_EDGE_PX)
    val out = ByteArrayOutputStream()
    val written = face.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
    return out.toByteArray().takeIf { written }
}
