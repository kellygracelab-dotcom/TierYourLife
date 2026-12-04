package com.artiuillab.tieryourlife.feature.tier.data.local.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardPicturePreviews
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(AndroidJUnit4::class)
class TierImageStoreTest {

    private lateinit var directory: File

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        directory = File(context.cacheDir, "tier_image_store_test_${System.nanoTime()}")
        directory.mkdirs()
    }

    @Test
    fun aCameraSizedPhoto_isStoredWithinTheEdgeLimit() {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
        val original = jpegBytes(width = 4000, height = 3000)
        val store = TierImageStore(directory, openSource = { ByteArrayInputStream(original) })

        val storedPath = store.copyToInternalStorage("content://gallery/photo")

        val stored = BitmapFactory.decodeFile(storedPath)
        assertEquals(MAX_STORED_EDGE_PX, maxOf(stored.width, stored.height))
        assertEquals(MAX_STORED_EDGE_PX * 3 / 4, minOf(stored.width, stored.height))
        assertTrue(
            "stored ${File(storedPath).length()} bytes vs original ${original.size}",
            File(storedPath).length() < original.size,
        )
    }

    @Test
    fun anAlreadySmallPicture_isNeverGrownByBeingStored() {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
        val original = jpegBytes(width = 120, height = 160)
        val store = TierImageStore(directory, openSource = { ByteArrayInputStream(original) })

        val storedPath = store.copyToInternalStorage("content://gallery/small")

        assertTrue(File(storedPath).length() <= original.size.toLong())
    }

    @Test
    fun galleryPreviewFollowsItsStoredFileAndKeepsTheDecodeExtras() {
        val source = "content://gallery/photo-with-preview"
        val original = jpegBytes(48, 64)
        val store = TierImageStore(directory, openSource = { ByteArrayInputStream(original) })
        val preview = CardPicturePreviews.Key("picker-request", mapOf("size" to "48x64"))
        CardPicturePreviews.put(source, preview.key, preview.extras)

        val stored = store.copyToInternalStorage(source)

        assertTrue(File(stored).isFile)
        assertEquals(preview, CardPicturePreviews.get(stored))
    }

    @Test
    fun undecodableBytes_areStoredExactlyAsTheyArrived() {
        val original = "not an image at all".toByteArray()
        val store = TierImageStore(directory, openSource = { ByteArrayInputStream(original) })

        val storedPath = store.copyToInternalStorage("content://gallery/nonsense")

        assertArrayEquals(original, File(storedPath).readBytes())
    }

    @Test
    fun sampleSize_staysAtOrAboveTheLimitRatherThanOvershooting() {
        assertEquals(1, sampleSizeFor(MAX_STORED_EDGE_PX))
        assertEquals(1, sampleSizeFor(MAX_STORED_EDGE_PX * 2 - 1))
        assertEquals(2, sampleSizeFor(MAX_STORED_EDGE_PX * 2))
        assertEquals(4, sampleSizeFor(MAX_STORED_EDGE_PX * 4))
    }

    private fun jpegBytes(width: Int, height: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(width * height) { (it * 2654435761u.toInt()) or 0xFF000000.toInt() }
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
            bitmap.recycle()
            out.toByteArray()
        }
    }
}
