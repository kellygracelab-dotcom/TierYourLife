package com.artiuillab.tieryourlife.feature.community.data.picture

import androidx.exifinterface.media.ExifInterface
import org.junit.Assert.assertEquals
import org.junit.Test

/** Codex AD14: a cut chosen on the upright picture is read from the same pixels of the file as stored. */
class UprightCutTest {

    /** Where an upright pixel is stored, by the EXIF table, for a picture [width] by [height] upright. */
    private fun stored(orientation: Int, x: Int, y: Int, width: Int, height: Int): Pair<Int, Int> = when (orientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> width - 1 - x to y
        ExifInterface.ORIENTATION_ROTATE_180 -> width - 1 - x to height - 1 - y
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> x to height - 1 - y
        ExifInterface.ORIENTATION_TRANSPOSE -> y to x
        ExifInterface.ORIENTATION_ROTATE_90 -> y to width - 1 - x
        ExifInterface.ORIENTATION_TRANSVERSE -> height - 1 - y to width - 1 - x
        ExifInterface.ORIENTATION_ROTATE_270 -> height - 1 - y to x
        else -> x to y
    }

    @Test
    fun everyOrientation_readsTheCutFromTheSamePixels() {
        val width = 40
        val height = 30
        val cut = PixelRect(left = 5, top = 3, right = 17, bottom = 15)
        for (orientation in ExifInterface.ORIENTATION_NORMAL..ExifInterface.ORIENTATION_ROTATE_270) {
            val turned = orientation >= ExifInterface.ORIENTATION_TRANSPOSE
            val rawWidth = if (turned) height else width
            val rawHeight = if (turned) width else height
            val pixels = (cut.left until cut.right).flatMap { x -> (cut.top until cut.bottom).map { y -> stored(orientation, x, y, width, height) } }

            val raw = cut.inRaw(orientation, rawWidth, rawHeight)

            assertEquals("orientation $orientation", pixels.minOf { it.first }, raw.left)
            assertEquals("orientation $orientation", pixels.minOf { it.second }, raw.top)
            assertEquals("orientation $orientation", pixels.maxOf { it.first } + 1, raw.right)
            assertEquals("orientation $orientation", pixels.maxOf { it.second } + 1, raw.bottom)
            assertEquals("orientation $orientation", pixels.size, raw.width * raw.height)
        }
    }

    @Test
    fun aShrunkCut_staysInside_andIsNeverEmpty() {
        assertEquals(PixelRect(250, 125, 500, 375), PixelRect(1000, 500, 2000, 1500).shrunk(4000, 3000, 1000, 750))
        assertEquals(PixelRect(999, 749, 1000, 750), PixelRect(3999, 2999, 4000, 3000).shrunk(4000, 3000, 1000, 750))
    }
}
