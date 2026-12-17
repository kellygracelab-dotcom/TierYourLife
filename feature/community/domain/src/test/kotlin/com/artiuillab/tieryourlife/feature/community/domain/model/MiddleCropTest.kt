package com.artiuillab.tieryourlife.feature.community.domain.model

import com.artiuillab.tieryourlife.feature.community.domain.repository.PictureSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MiddleCropTest {

    @Test
    fun aWidePicture_keepsItsWholeHeight_andTheMiddleOfItsWidth() {
        val crop = middleCrop(PictureSize(3200, 1000))

        assertEquals(PictureCrop(left = 0.25f, top = 0f, width = 0.5f, height = 1f), crop)
    }

    @Test
    fun aTallPicture_keepsItsWholeWidth_andTheMiddleOfItsHeight() {
        val crop = middleCrop(PictureSize(1600, 2000))

        assertEquals(0f, crop.left, 1e-6f)
        assertEquals(1f, crop.width, 1e-6f)
        assertEquals(0.5f, crop.height, 1e-6f)
        assertEquals(0.25f, crop.top, 1e-6f)
    }

    @Test
    fun aLook_isOkOnlyWhenNeitherDimNorNarrow() {
        assertTrue(PictureLook(dim = false, narrow = false).ok)
        assertFalse(PictureLook(dim = true, narrow = false).ok)
        assertFalse(PictureLook(dim = false, narrow = true).ok)
    }
}
