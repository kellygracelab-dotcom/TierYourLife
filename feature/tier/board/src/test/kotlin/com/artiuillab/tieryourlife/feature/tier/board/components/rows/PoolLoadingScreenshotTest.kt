package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.SuccessResult
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.awaitCancellation
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val NAMES = listOf(
    "Akira", "Ran", "Ikiru", "Yojimbo", "Rashomon", "Dreams", "Kagemusha", "Sanjuro",
    "Red Beard", "Madadayo", "Dodes'ka-den", "High and Low", "Stray Dog", "Drunken Angel", "Throne of Blood",
)

private val COLOURS = intArrayOf(0xFF8E3B46.toInt(), 0xFF3B5B8E.toInt(), 0xFF3B8E6A.toInt(), 0xFFB5833A.toInt(), 0xFF6A3B8E.toInt())

/** The design brief of 19.12, for the designer to approve: a pool waiting, come, and with one picture that never came. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h300dp-xhdpi")
class PoolLoadingScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @OptIn(DelicateCoilApi::class)
    private fun pictures(answer: suspend (index: Int) -> Boolean?) = SingletonImageLoader.setUnsafe(
        ImageLoader.Builder(context).memoryCache(null).diskCache(null).components {
            add(
                Interceptor { chain ->
                    val index = chain.request.data.toString().substringAfterLast('/').toInt()
                    when (answer(index)) {
                        true -> SuccessResult(
                            Bitmap.createBitmap(52, 76, Bitmap.Config.ARGB_8888).apply { eraseColor(COLOURS[index % COLOURS.size]) }.asImage(),
                            chain.request,
                            DataSource.NETWORK,
                        )
                        false -> ErrorResult(null, chain.request, IllegalStateException("HTTP 404"))
                        null -> awaitCancellation()
                    }
                },
            )
        }.build(),
    )

    @After
    fun reset() = SingletonImageLoader.reset()

    private fun capture(name: String, dark: Boolean = false) {
        composeRule.setContent {
            TierYourLifeTheme(darkTheme = dark) {
                FlowRow(
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    NAMES.forEachIndexed { index, title ->
                        ItemTile(TierItem(index.toLong(), title, "https://img.test/$index"), width = 52.dp, height = 76.dp, named = false)
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    @Test
    fun aPoolWaitingForItsPictures() {
        pictures { null }
        capture("pool_waiting")
    }

    @Test
    fun aPoolWaitingForItsPictures_dark() {
        pictures { null }
        capture("pool_waiting_dark", dark = true)
    }

    @Test
    fun aPoolWithItsPictures() {
        pictures { true }
        capture("pool_loaded")
    }

    @Test
    fun aPoolWithOnePictureThatNeverCame() {
        pictures { it != 4 }
        capture("pool_one_missing")
    }

    @Test
    fun aPoolWithOnePictureThatNeverCame_dark() {
        pictures { it != 4 }
        capture("pool_one_missing_dark", dark = true)
    }

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))
    }
}
