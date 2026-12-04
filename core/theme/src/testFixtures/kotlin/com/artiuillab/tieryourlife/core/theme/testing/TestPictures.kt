package com.artiuillab.tieryourlife.core.theme.testing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import coil3.ColorImage
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler

/**
 * Two pictures drawn the same on every run, for goldens that show a real
 * photograph's crop and sharpness rather than a name on a plain tile
 * (Codex D13): a tall poster, and a wide photo with a face at its right edge,
 * which a centred crop cuts.
 */
object TestPictures {
    const val POSTER = "https://test.invalid/poster.png"
    const val FACE_AT_EDGE = "https://test.invalid/face-at-edge.png"

    val poster: Bitmap by lazy { drawPoster() }
    val faceAtEdge: Bitmap by lazy { drawFaceAtEdge() }

    private const val OTHER = 0xFFDAD7E0.toInt()

    /** [content] with [POSTER] and [FACE_AT_EDGE] loaded at once; any other address is a plain grey picture. */
    @OptIn(ExperimentalCoilApi::class)
    @Composable
    fun Provide(content: @Composable () -> Unit) {
        CompositionLocalProvider(
            LocalInspectionMode provides true,
            LocalAsyncImagePreviewHandler provides AsyncImagePreviewHandler { request ->
                when (request.data) {
                    POSTER -> poster.asImage()
                    FACE_AT_EDGE -> faceAtEdge.asImage()
                    else -> ColorImage(OTHER)
                }
            },
            content = content,
        )
    }

    private fun drawPoster(): Bitmap {
        val bitmap = Bitmap.createBitmap(400, 600, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, 0f, 600f, 0xFF1A2A6C.toInt(), 0xFF6A1B4D.toInt(), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, 400f, 600f, paint)
        paint.shader = null
        paint.color = 0xFFF2994A.toInt()
        canvas.drawCircle(200f, 230f, 110f, paint)
        paint.color = 0xFF0B0F1E.toInt()
        canvas.drawPath(
            Path().apply {
                moveTo(0f, 420f)
                lineTo(110f, 300f)
                lineTo(190f, 380f)
                lineTo(290f, 270f)
                lineTo(400f, 400f)
                lineTo(400f, 600f)
                lineTo(0f, 600f)
                close()
            },
            paint,
        )
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawRoundRect(RectF(60f, 470f, 340f, 506f), 6f, 6f, paint)
        canvas.drawRoundRect(RectF(110f, 522f, 290f, 540f), 4f, 4f, paint)
        return bitmap
    }

    private fun drawFaceAtEdge(): Bitmap {
        val bitmap = Bitmap.createBitmap(600, 400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, 600f, 0f, 0xFF9CC9C1.toInt(), 0xFFE8E0C8.toInt(), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, 600f, 400f, paint)
        paint.shader = null
        paint.color = 0xFF3B2A20.toInt()
        canvas.drawCircle(505f, 170f, 118f, paint)
        canvas.drawRect(430f, 300f, 600f, 400f, paint)
        paint.color = 0xFFE0A884.toInt()
        canvas.drawOval(RectF(420f, 90f, 590f, 300f), paint)
        paint.color = 0xFF20140E.toInt()
        canvas.drawCircle(475f, 180f, 11f, paint)
        canvas.drawCircle(540f, 180f, 11f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 7f
        canvas.drawArc(RectF(472f, 210f, 545f, 262f), 20f, 140f, false, paint)
        return bitmap
    }
}
