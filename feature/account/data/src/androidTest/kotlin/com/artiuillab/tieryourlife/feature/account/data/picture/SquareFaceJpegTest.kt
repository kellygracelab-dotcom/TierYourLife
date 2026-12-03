package com.artiuillab.tieryourlife.feature.account.data.picture

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.artiuillab.tieryourlife.feature.account.domain.model.FaceCrop
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Codex AD14, on the emulator's own decoders (the region decoder on API 26, ImageDecoder later): the face is the
 * square chosen on the upright photo, whichever way the camera stored it.
 */
@RunWith(AndroidJUnit4::class)
class SquareFaceJpegTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = File(context.cacheDir, "face-source.jpg")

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

    private fun middleOf(jpeg: ByteArray?): Int {
        assertNotNull(jpeg)
        val face = BitmapFactory.decodeByteArray(jpeg, 0, jpeg!!.size)
        assertEquals(FACE_EDGE_PX, face.width)
        assertEquals(FACE_EDGE_PX, face.height)
        return face.getPixel(FACE_EDGE_PX / 2, FACE_EDGE_PX / 2)
    }

    private fun assertNear(expected: Int, actual: Int, orientation: Int) {
        val near = listOf(Color::red, Color::green, Color::blue).all { channel -> kotlin.math.abs(channel(expected) - channel(actual)) < TOLERANCE }
        assertEquals("orientation $orientation: ${Integer.toHexString(actual)}", true, near)
    }

    @Test
    fun theChosenSquare_isTheFace_inEveryOrientation() {
        val resolver = context.contentResolver
        for (orientation in ExifInterface.ORIENTATION_NORMAL..ExifInterface.ORIENTATION_ROTATE_270) {
            val uri = storedTurned(orientation)
            val topLeft = FaceCrop(left = 0.1f, top = 0.1f, width = 0.25f, height = 0.25f * UPRIGHT_WIDTH / UPRIGHT_HEIGHT)
            val bottomRight = FaceCrop(left = 0.6f, top = 0.6f, width = 0.25f, height = 0.25f * UPRIGHT_WIDTH / UPRIGHT_HEIGHT)
            val topRight = FaceCrop(left = 0.65f, top = 0.05f, width = 0.25f, height = 0.25f * UPRIGHT_WIDTH / UPRIGHT_HEIGHT)

            assertNear(Color.RED, middleOf(squareFaceJpeg(resolver, uri, topLeft)), orientation)
            assertNear(Color.WHITE, middleOf(squareFaceJpeg(resolver, uri, bottomRight)), orientation)
            assertNear(Color.GREEN, middleOf(squareFaceJpeg(resolver, uri, topRight)), orientation)
        }
    }

    @Test
    fun noChoice_isTheMiddleSquare_andAPictureThatIsNot_isNull() {
        val resolver = context.contentResolver
        assertNotNull(squareFaceJpeg(resolver, storedTurned(ExifInterface.ORIENTATION_ROTATE_90), null))

        file.writeText("not a picture")
        assertEquals(null, squareFaceJpeg(resolver, Uri.fromFile(file), null))
    }

    private companion object {
        const val UPRIGHT_WIDTH = 1600
        const val UPRIGHT_HEIGHT = 1200
        const val JPEG_QUALITY = 95
        const val TOLERANCE = 60
    }
}
