package com.artiuillab.tieryourlife.feature.community.domain.model

import com.artiuillab.tieryourlife.feature.community.domain.repository.PictureSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WholePictureSizeTest {

    @Test
    fun `a large picture keeps its shape, 1600 on its long side`() {
        assertEquals(PictureSize(1600, 1200), wholePictureSize(PictureSize(4000, 3000)))
        assertEquals(PictureSize(1000, 1600), wholePictureSize(PictureSize(2000, 3200)))
        assertEquals(PictureSize(1600, 1000), wholePictureSize(PictureSize(3200, 2000)))
    }

    @Test
    fun `a panorama never goes under 600 high, and a small one is not grown`() {
        assertEquals(PictureSize(1800, 600), wholePictureSize(PictureSize(3600, 1200)))
        assertEquals(PictureSize(1200, 900), wholePictureSize(PictureSize(1200, 900)))
    }

    @Test
    fun `under 960 wide or 600 high is too small`() {
        assertTrue(PictureSize(900, 700).tooSmallForSection())
        assertTrue(PictureSize(1200, 590).tooSmallForSection())
        assertFalse(PictureSize(960, 600).tooSmallForSection())
    }
}
