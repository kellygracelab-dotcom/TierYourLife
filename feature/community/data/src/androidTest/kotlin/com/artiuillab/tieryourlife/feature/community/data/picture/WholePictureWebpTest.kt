package com.artiuillab.tieryourlife.feature.community.data.picture

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.artiuillab.tieryourlife.feature.community.domain.repository.PictureSize
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Codex AD14, on the emulator's own decoders (the region decoder on API 26, ImageDecoder later): a section's picture
 * goes up whole and upright, whichever way the camera stored it.
 */
@RunWith(AndroidJUnit4::class)
class WholePictureWebpTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = File(context.cacheDir, "section-source.jpg")

    @After
    fun forget() {
        file.delete()
    }

    /** An upright picture of four colours, red top left, green top right, blue bottom left, white bottom right, stored turned. */
    private fun storedTurned(orientation: Int): Uri {
        val width = UPRIGHT_WIDTH
        val height = UPRIGHT_HEIGHT
        val turned = orientation >= ExifInterface.ORIENTATION_TRANSPOSE
        val rawWidth = if (turned) height else width
        val rawHeight = if (turned) width else height
        val raw = IntArray(rawWidth * rawHeight)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val colour = when {
                    y < height / 2 && x < width / 2 -> Color.RED
                    y < height / 2 -> Color.GREEN
                    x < width / 2 -> Color.BLUE
                    else -> Color.WHITE
                }
                val (rx, ry) = when (orientation) {
                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> width - 1 - x to y
                    ExifInterface.ORIENTATION_ROTATE_180 -> width - 1 - x to height - 1 - y
                    ExifInterface.ORIENTATION_FLIP_VERTICAL -> x to height - 1 - y
                    ExifInterface.ORIENTATION_TRANSPOSE -> y to x
                    ExifInterface.ORIENTATION_ROTATE_90 -> y to width - 1 - x
                    ExifInterface.ORIENTATION_TRANSVERSE -> height - 1 - y to width - 1 - x
                    ExifInterface.ORIENTATION_ROTATE_270 -> height - 1 - y to x
                    else -> x to y
                }
                raw[ry * rawWidth + rx] = colour
            }
        }
        val bitmap = Bitmap.createBitmap(raw, rawWidth, rawHeight, Bitmap.Config.ARGB_8888)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
        ExifInterface(file.absolutePath).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
            saveAttributes()
        }
        return Uri.fromFile(file)
    }

    private fun decoded(webp: ByteArray?): Bitmap {
        assertNotNull(webp)
        val picture = BitmapFactory.decodeByteArray(webp, 0, webp!!.size)
        assertEquals(EXPORT_WIDTH, picture.width)
        assertEquals(EXPORT_HEIGHT, picture.height)
        return picture
    }

    private fun assertNear(expected: Int, actual: Int, orientation: Int) {
        val near = listOf(Color::red, Color::green, Color::blue).all { channel -> kotlin.math.abs(channel(expected) - channel(actual)) < TOLERANCE }
        assertEquals("orientation $orientation: ${Integer.toHexString(actual)}", true, near)
    }

    @Test
    fun theWholePicture_goesUpUpright_inEveryOrientation() {
        val resolver = context.contentResolver
        for (orientation in ExifInterface.ORIENTATION_NORMAL..ExifInterface.ORIENTATION_ROTATE_270) {
            val uri = storedTurned(orientation)

            assertEquals(UPRIGHT_WIDTH to UPRIGHT_HEIGHT, uprightSize(resolver, uri)?.let { it.width to it.height })
            val picture = decoded(wholePictureWebp(resolver, uri, PictureSize(EXPORT_WIDTH, EXPORT_HEIGHT)))
            assertNear(Color.RED, picture.getPixel(EXPORT_WIDTH / 4, EXPORT_HEIGHT / 4), orientation)
            assertNear(Color.GREEN, picture.getPixel(EXPORT_WIDTH * 3 / 4, EXPORT_HEIGHT / 4), orientation)
            assertNear(Color.WHITE, picture.getPixel(EXPORT_WIDTH * 3 / 4, EXPORT_HEIGHT * 3 / 4), orientation)
        }
    }

    private companion object {
        const val UPRIGHT_WIDTH = 2400
        const val UPRIGHT_HEIGHT = 1600

        // What wholePictureSize makes of 2400 by 1600: 1600 on the long side.
        const val EXPORT_WIDTH = 1600
        const val EXPORT_HEIGHT = 1067
        const val JPEG_QUALITY = 95
        const val TOLERANCE = 60
    }
}
