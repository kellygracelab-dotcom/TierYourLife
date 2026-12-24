package com.artiuillab.tieryourlife.feature.tier.board.components

import android.graphics.Bitmap
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import com.artiuillab.tieryourlife.feature.tier.domain.sync.PicturesArrived
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File

/** On a new phone the lists are drawn before their pictures are here; each tile draws its own as it comes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class PictureOnItsWayTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private fun coverComesLater(focus: CoverFocus?) {
        val cover = File(folder.root, "cover")
        var missed = 0
        composeRule.setContent {
            TierYourLifeTheme {
                FocusedImage(model = cover.absolutePath, focus = focus, modifier = Modifier.size(80.dp).testTag(TILE), contentDescription = null, onError = { missed++ })
            }
        }
        composeRule.waitUntil(WAIT_MS) { missed == 1 }

        PicturesArrived.tell(File(folder.root, "another").absolutePath)
        composeRule.waitForIdle()
        assertEquals(1, missed)
        cover.writeBytes(redPicture())
        PicturesArrived.tell(cover.absolutePath)

        composeRule.waitUntil(WAIT_MS) { center() == Color.Red.toArgb() }
        assertEquals(1, missed)
    }

    private fun center(): Int = composeRule.onNodeWithTag(TILE).captureToImage().toPixelMap().let { it[it.width / 2, it.height / 2].toArgb() }

    @Test
    fun aCoverIsDrawn_onceItComesDown() = coverComesLater(focus = null)

    @Test
    fun aCoverCutCloser_isDrawnToo() = coverComesLater(focus = CoverFocus(0.5f, 0.5f, 2f))

    private fun redPicture(): ByteArray = ByteArrayOutputStream().also { out ->
        Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.Red.toArgb()) }.compress(Bitmap.CompressFormat.PNG, 100, out)
    }.toByteArray()

    private companion object {
        const val TILE = "tile"
        const val WAIT_MS = 10_000L
    }
}
