package com.artiuillab.tieryourlife.feature.tier.board.components.picture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import java.io.IOException

/** Pictures without a network: "https://img.test/{width}x{height}/{name}.jpg" is drawn at that size, anything else fails. */
internal class DrawnPictures {
    val asked = mutableListOf<ImageRequest>()

    @OptIn(DelicateCoilApi::class)
    fun install(context: Context) = SingletonImageLoader.setUnsafe(
        ImageLoader.Builder(context).memoryCache(null).components {
            add(
                Interceptor { chain ->
                    synchronized(asked) { asked += chain.request }
                    val size = SIZED.find(chain.request.data.toString())
                    if (size == null) {
                        ErrorResult(null, chain.request, IOException("no such picture"))
                    } else {
                        val (width, height) = size.destructured
                        SuccessResult(drawn(width.toInt(), height.toInt()).asImage(), chain.request, DataSource.MEMORY)
                    }
                },
            )
        }.build(),
    )

    fun reset() = SingletonImageLoader.reset()

    /** A frame at the picture's very edge and a circle in it: a crop or a stretch shows at once. */
    private fun drawn(width: Int, height: Int): Bitmap = createBitmap(width, height).also { bitmap ->
        val edge = minOf(width, height) / 20f
        Canvas(bitmap).apply {
            drawColor(0xFF7FA7C9.toInt())
            drawCircle(width / 2f, height / 2f, minOf(width, height) / 3f, Paint().apply { color = 0xFFC98B4F.toInt() })
            drawRect(
                edge / 2, edge / 2, width - edge / 2, height - edge / 2,
                Paint().apply {
                    color = 0xFF22384D.toInt()
                    style = Paint.Style.STROKE
                    strokeWidth = edge
                },
            )
        }
    }

    private companion object {
        val SIZED = Regex("""img\.test/(\d+)x(\d+)/""")
    }
}
