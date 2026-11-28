package com.artiuillab.tieryourlife.feature.tier.board.components

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.intercept.Interceptor
import coil3.size.Scale
import coil3.size.Size
import kotlinx.coroutines.awaitCancellation
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Collections

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PicturesAheadTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val asked = Collections.synchronizedList(mutableListOf<Triple<Any, Size, Scale>>())

    @OptIn(DelicateCoilApi::class)
    private fun recording() = SingletonImageLoader.setUnsafe(
        ImageLoader.Builder(context).components {
            add(
                Interceptor { chain ->
                    asked += Triple(chain.request.data, chain.size, chain.request.scale)
                    awaitCancellation()
                },
            )
        }.build(),
    )

    @After
    fun reset() = SingletonImageLoader.reset()

    @Test
    fun eachPicture_isAskedForOnce_atTheTilesSize_croppedAsTheTileDrawsIt() {
        recording()
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f)) {
                PicturesAhead(listOf("https://img.test/1.webp", "https://img.test/2.webp", "https://img.test/1.webp"), DpSize(44.dp, 64.dp))
            }
        }

        composeRule.waitUntil { asked.size >= 2 }
        composeRule.waitForIdle()
        assertEquals(listOf("https://img.test/1.webp", "https://img.test/2.webp"), asked.map { it.first }.sortedBy { it.toString() })
        asked.forEach { (_, size, scale) ->
            assertEquals(Size(88, 128), size)
            assertEquals(Scale.FILL, scale)
        }
    }

    @Test
    fun noPictures_asksForNothing() {
        recording()
        composeRule.setContent { PicturesAhead(emptyList(), POOL_CARD) }

        composeRule.waitForIdle()
        assertEquals(0, asked.size)
    }
}
