package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.intercept.Interceptor
import coil3.size.Size
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import kotlinx.coroutines.awaitCancellation
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Collections

/**
 * Design brief of 19.12, point 6: a tile asks for its picture at its size on screen, so the loader's small-copy
 * step can fetch the web's 200 or 400 px copy instead of the original.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TileRequestSizeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sizes = Collections.synchronizedList(mutableListOf<Size>())

    @OptIn(DelicateCoilApi::class)
    private fun recording() = SingletonImageLoader.setUnsafe(
        ImageLoader.Builder(ApplicationProvider.getApplicationContext<Context>()).memoryCache(null).components {
            add(
                Interceptor { chain ->
                    sizes += chain.size
                    awaitCancellation()
                },
            )
        }.build(),
    )

    @After
    fun reset() = SingletonImageLoader.reset()

    private fun tile(focus: CoverFocus? = null) = composeRule.setContent {
        TierYourLifeTheme {
            CompositionLocalProvider(LocalDensity provides Density(2f)) {
                ItemTile(TierItem(1, "Akira", "https://tieryourlife.com/img/original/published/abc/def", focus = focus), width = 52.dp, height = 76.dp)
            }
        }
    }

    @Test
    fun aPoolTile_asksAtItsSizeOnScreen() {
        recording()
        tile()
        composeRule.waitUntil(5_000) { sizes.isNotEmpty() }
        assertEquals(Size(104, 152), sizes.first())
    }

    @Test
    fun aCloseCrop_asksAsLargeAsItIsDrawn() {
        recording()
        tile(CoverFocus(0.5f, 0.5f, 2f))
        composeRule.waitUntil(5_000) { sizes.isNotEmpty() }
        assertEquals(Size(208, 304), sizes.first())
    }
}
