package com.artiuillab.tieryourlife.feature.tier.board.components.picture

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.feature.tier.board.components.largeAddress
import com.artiuillab.tieryourlife.feature.tier.board.components.sharpScale
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.DetailsRoom
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.detailsRoom
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.tierColumns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LargePictureRulesTest {

    @Test
    fun aPicture_isWhole_andNeverPastItsPixelsByMoreThanAQuarter() {
        assertEquals(0.9f, sharpScale(Size(1200f, 1200f), Size(1080f, 1800f)), 0.001f)
        assertEquals(1.125f, sharpScale(Size(960f, 960f), Size(1080f, 1800f)), 0.001f)
        assertEquals(1.25f, sharpScale(Size(300f, 400f), Size(1080f, 1800f)), 0.001f)
    }

    @Test
    fun aTmdbAddress_growsToTheScreen_andAnyOtherStaysItself() {
        val tile = "https://image.tmdb.org/t/p/w342/akira.jpg"
        assertEquals("https://image.tmdb.org/t/p/w780/akira.jpg", largeAddress(tile, 720))
        assertEquals("https://image.tmdb.org/t/p/original/akira.jpg", largeAddress(tile, 1080))
        val large = "https://image.tmdb.org/t/p/w780/akira.jpg"
        assertEquals(large, largeAddress(large, 720))
        val whole = "https://image.tmdb.org/t/p/original/akira.jpg"
        assertEquals(whole, largeAddress(whole, 720))
        assertEquals("/data/pictures/own.jpg", largeAddress("/data/pictures/own.jpg", 1080))
    }

    @Test
    fun theTiers_standInEvenRows() {
        assertEquals("five letters on a small phone", 5, tierColumns(5, 14.dp, 280.dp))
        assertEquals("six do not fit there: three and three", 3, tierColumns(6, 14.dp, 280.dp))
        assertEquals("nine words, three by three", 3, tierColumns(9, 60.dp, 371.dp))
        assertEquals("a long name is cut rather than given a row", 2, tierColumns(4, 400.dp, 280.dp))
        assertEquals(1, tierColumns(1, 14.dp, 280.dp))
    }

    @Test
    fun shortOfHeight_thePictureGivesWayFirst_thenTheActions_andTheTiersLast() {
        fun room(available: Int, tiers: Int = 50) = detailsRoom(available, head = 80, tiers = tiers, actions = 200, picture = 96..250, actionsAtLeast = 64)
        assertEquals(DetailsRoom(250, 50, 200), room(1000))
        assertEquals(DetailsRoom(170, 50, 200), room(500))
        assertEquals(DetailsRoom(96, 50, 174), room(400))
        assertEquals(DetailsRoom(96, 240, 64), room(480, tiers = 600))
        assertEquals(DetailsRoom(250, 50, 200), room(Int.MAX_VALUE))
    }

    @Test
    fun zooming_keepsThePointUnderTheFinger_andNeverLeavesTheFrameUncovered() {
        val zoom = PictureZoom().apply { frame = Rect(0f, 100f, 1000f, 1100f) }
        zoom.toggle(Offset(750f, 600f))
        assertTrue(zoom.isClose)
        assertEquals("250 right of the middle stays there", 250f, 250f * zoom.scale + zoom.offset.x, 0.5f)

        zoom.change(1f, Offset(10_000f, 10_000f), Offset(500f, 600f))
        assertEquals(1000f * (zoom.scale - 1) / 2, zoom.offset.x, 0.5f)

        zoom.change(0.01f, Offset.Zero, Offset(500f, 600f))
        assertFalse(zoom.isClose)
        assertEquals(Offset.Zero, zoom.offset)
    }
}
