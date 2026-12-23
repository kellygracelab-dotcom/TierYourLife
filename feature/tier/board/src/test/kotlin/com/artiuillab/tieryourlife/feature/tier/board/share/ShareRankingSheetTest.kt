package com.artiuillab.tieryourlife.feature.tier.board.share

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.LocalBoardLayoutMemory
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Share on a saved copy of someone else's list (UX review 23.12, item 1). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-mdpi")
class ShareRankingSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val told = mutableListOf<String>()

    private val pizzas = TierList(
        id = 1,
        title = "Pizza styles",
        takenFrom = "source",
        tiers = listOf(
            tier(1, "S", "#B03A32", "#F1948C", "Margherita", "Al taglio"),
            tier(2, "A", "#C06A25", "#E9A867", "Capricciosa", "Pan pizza", "Lahmacun"),
            tier(3, "B", "#A98B1F", "#D8C05A", "Stromboli"),
            tier(9, "Pool", "#DAD7E0", "#46464F").copy(isPool = true),
        ),
    )

    @After
    fun forget() = SharedPictures.forget()

    @Test
    fun thePictureComesFirst_thenTheLink_thenTheRankings() {
        show(pizzas)
        composeRule.onNodeWithTag(ShareTestTags.SHARE_IMAGE).assertIsEnabled()
        capture("share_ranking")

        composeRule.onNodeWithTag(ShareTestTags.COPY_LINK).performScrollTo().performClick()
        composeRule.onNodeWithTag(ShareTestTags.SHOW_IN_RANKINGS).performScrollTo().performClick()

        assertEquals(listOf("copy source", "done", "done", "rankings"), told)
    }

    @Test
    fun withNothingRanked_thereIsOnlyTheLink() {
        show(pizzas.copy(tiers = pizzas.tiers.map { row -> row.copy(items = if (row.isPool) pizzas.tiers.flatMap { it.items } else emptyList()) }))

        listOf(ShareTestTags.PREVIEW, ShareTestTags.SHARE_IMAGE, ShareTestTags.SHOW_IN_RANKINGS).forEach {
            assertTrue(it, composeRule.onAllNodes(hasTestTag(it)).fetchSemanticsNodes().isEmpty())
        }
        composeRule.onNodeWithText("Share this list").assertExists()
        composeRule.onNodeWithTag(ShareTestTags.COPY_LINK).assertExists()
        capture("share_ranking_nothing_placed")
    }

    @Test
    fun thePictureSaysItIsMine_andItsWordsLeadToTheList() {
        val resources = ApplicationProvider.getApplicationContext<Context>().resources

        assertEquals("My ranking · 6 cards", pictureWords(resources, pizzas, ownName = null).byLine)
        assertTrue(captionFor(resources, pizzas).endsWith("/l/source"))
    }

    @Test
    fun dark() {
        show(pizzas, dark = true)
        capture("share_ranking_dark")
    }

    @Test
    @Config(qualifiers = "de-w320dp-h640dp-mdpi")
    fun onTheSmallestPhone_inGerman() {
        show(pizzas)
        capture("share_ranking_320_de")
        composeRule.onNodeWithTag(ShareTestTags.SHOW_IN_RANKINGS).performScrollTo().performClick()
        assertEquals("rankings", told.last())
    }

    @Test
    @Config(qualifiers = "ru-w360dp-h800dp-mdpi", fontScale = 1.3f)
    fun inRussian_inLargeType() {
        show(pizzas)
        capture("share_ranking_360_ru_large")
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun onATablet() {
        show(pizzas)
        capture("share_ranking_tablet")
    }

    /** Drawn a moment ago: the provider that lends the file out is the app's, and this module has none. */
    @Composable
    private fun AlreadyDrawn(list: TierList) {
        val names = LocalBoardLayoutMemory.current.namesOnCards
        val words = pictureWords(LocalResources.current, list, ownName = null)
        val cache = LocalContext.current.cacheDir
        remember(list) {
            val file = File(cache, "drawn.png")
            file.outputStream().use { BoardPicture.render(list, words, emptyMap(), names).compress(Bitmap.CompressFormat.PNG, 100, it) }
            SharedPictures.keep(PictureKey(list, names, words.byLine, words.footer).digest(), KeptPicture(Uri.fromFile(file), file))
            file
        }
    }

    private fun show(list: TierList, dark: Boolean = false) {
        composeRule.setContent {
            TierYourLifeTheme(darkTheme = dark) {
                AlreadyDrawn(list)
                ShareRankingSheet(list, onCopyLink = { told += "copy $it" }, onShowInRankings = { told += "rankings" }, onDone = { told += "done" })
            }
        }
        val drawn = list.tiers.any { !it.isPool && it.items.isNotEmpty() }
        composeRule.waitUntil(10_000) {
            !drawn ||
                composeRule.onAllNodes(hasTestTag(ShareTestTags.PREVIEW)).fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodes(hasTestTag(ShareTestTags.PROGRESS)).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun capture(name: String) = captureScreenRoboImage(
        "src/test/screenshots/$name.png",
        roborazziOptions = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F)),
    )

    private fun tier(id: Long, label: String, light: String, dark: String, vararg cards: String) =
        Tier(id, label, light, dark, cards.mapIndexed { at, name -> TierItem(id * 10 + at, name, null) })
}
