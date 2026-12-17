package com.artiuillab.tieryourlife.feature.community.data.picture

import com.artiuillab.tieryourlife.feature.community.domain.repository.PictureSize
import org.junit.Assert.assertEquals
import org.junit.Test

/** A section's picture goes up whole: decoded shrunk only as far as the size it goes up at still fits. */
class WholeSampleSizeTest {

    @Test
    fun aWholePicture_isDecodedShrunkOnlyAsFarAsItsSizeAllows() {
        assertEquals(2, wholeSampleSize(4000, 3000, PictureSize(1600, 1200)))
        assertEquals(1, wholeSampleSize(3000, 1000, PictureSize(1800, 600)))
        assertEquals(4, wholeSampleSize(8000, 6000, PictureSize(1600, 1200)))
        assertEquals(1, wholeSampleSize(1200, 900, PictureSize(1200, 900)))
    }
}
