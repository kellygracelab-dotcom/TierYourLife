package com.artiuillab.tieryourlife.feature.community.presentation.explore

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.feature.community.domain.model.Section
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What is loaded ahead asks for the size the tile is then drawn at, or the picture is fetched twice. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1200dp-h900dp")
class HomeSizesTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun onAPhone() = drawnAsLoaded(HomeLayout.Portrait, 411.dp)

    @Test fun onAShortWindow() = drawnAsLoaded(HomeLayout.CompactHeight, 800.dp)

    @Test fun onACover() = drawnAsLoaded(HomeLayout.Cover, 360.dp)

    @Test fun onATablet() = drawnAsLoaded(HomeLayout.Medium, 720.dp)

    @Test fun onAWideWindow() = drawnAsLoaded(HomeLayout.Wide, 1000.dp)

    private fun drawnAsLoaded(layout: HomeLayout, content: Dp) {
        val sections = listOf("films", "games", "food", "music").map { Section(id = it, name = it) }
        compose.setContent {
            TilesBlock(layout, sections, TileActions(), Modifier.width(content - gridSide(layout) * 2))
        }
        val size = tileSize(layout, content)
        val drawn = compose.onNodeWithTag(ExploreTestTags.tile("films")).fetchSemanticsNode().size
        // The row shares out what is left over by whole pixels.
        with(compose.density) {
            assertEquals(size.width.toPx(), drawn.width.toFloat(), 1f)
            assertEquals(size.height.toPx(), drawn.height.toFloat(), 1f)
        }
    }
}
