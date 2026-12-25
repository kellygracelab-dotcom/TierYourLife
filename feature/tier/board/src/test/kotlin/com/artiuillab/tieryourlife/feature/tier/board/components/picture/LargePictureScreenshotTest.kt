package com.artiuillab.tieryourlife.feature.tier.board.components.picture

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.InMemoryBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.LocalBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.LocalShortWindow
import com.artiuillab.tieryourlife.core.theme.layout.LocalWindowShape
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailScreenContent
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.MoveItemSheetContent
import com.artiuillab.tieryourlife.feature.tier.domain.model.PictureAttribution
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Designer's pictures 1–4 of 25.12, in the windows they are drawn for and the smallest one. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LargePictureScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val pictures = DrawnPictures()

    @Before
    fun drawPictures() = pictures.install(composeRule.activity)

    @After
    fun putBack() = pictures.reset()

    @Test
    @Config(qualifiers = PHONE)
    fun details_phone() = details("card_details_phone", 411, 820)

    @Test
    @Config(qualifiers = PHONE)
    fun details_nineWords_dark() = details("card_details_nine_words_dark", 411, 820, dark = true, labels = NINE_WORDS)

    @Test
    @Config(qualifiers = SMALL)
    fun details_smallPhone() = details("card_details_small", 320, 568)

    @Test
    @Config(qualifiers = "ru-$SMALL", fontScale = 1.3f)
    fun details_smallPhone_tenWords_largeRussianText() =
        details("card_details_small_ten_words_ru", 320, 568, labels = NINE_WORDS + "Unbelievable")

    @Test
    @Config(qualifiers = PHONE)
    fun details_withoutAPicture() = details("card_details_no_picture", 411, 820, card = cat(9, "Lykoi", null))

    @Test
    @Config(qualifiers = LANDSCAPE)
    fun details_phoneHeldSideways() = details("card_details_landscape", 720, 340, shape = WindowShape.of(914.dp, 411.dp), short = true)

    @Test
    @Config(qualifiers = TABLET)
    fun details_tablet() = details("card_details_tablet", 480, 1200, shape = WindowShape.of(800.dp, 1280.dp))

    @Test
    @Config(qualifiers = PHONE)
    fun viewer_phone() = viewer("picture_viewer_phone")

    @Test
    @Config(qualifiers = SMALL, fontScale = 1.3f)
    fun viewer_smallPhone_largeText() = viewer("picture_viewer_small", opened = 3)

    @Test
    @Config(qualifiers = LANDSCAPE)
    fun viewer_phoneHeldSideways() = viewer("picture_viewer_landscape", opened = 1)

    @Test
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun viewer_tablet() = viewer("picture_viewer_tablet")

    @Test
    @Config(qualifiers = PHONE)
    fun picked_phone() = picked("card_picked_phone", WindowShape.of(411.dp, 914.dp))

    @Test
    @Config(qualifiers = PHONE)
    fun picked_phone_dark() = picked("card_picked_phone_dark", WindowShape.of(411.dp, 914.dp), dark = true, id = 5)

    @Test
    @Config(qualifiers = "ru-$SMALL")
    fun picked_smallPhone_russian() = picked("card_picked_small_ru", WindowShape.of(320.dp, 640.dp))

    @Test
    @Config(qualifiers = LANDSCAPE)
    fun picked_phoneHeldSideways() = picked("card_picked_landscape", WindowShape.of(914.dp, 411.dp))

    @Test
    @Config(qualifiers = TABLET)
    fun picked_tablet() = picked("card_picked_tablet", WindowShape.of(800.dp, 1280.dp))

    /** The sheet's content in the room its window leaves it; the sheet's own handle and corners are Material's. */
    private fun details(
        name: String,
        width: Int,
        height: Int,
        shape: WindowShape = WindowShape.Narrow,
        short: Boolean = false,
        dark: Boolean = false,
        labels: List<String> = LETTERS,
        card: TierItem = cat(1, "Maine Coon"),
    ) {
        val tiers = tiers(labels)
        show(shape, short, dark) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Surface(
                    Modifier.widthIn(max = width.dp).heightIn(max = height.dp),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Box(Modifier.padding(top = if (shape.hasRail) 0.dp else 20.dp)) {
                        MoveItemSheetContent(
                            item = card,
                            currentTierId = 1,
                            rankedTiers = tiers,
                            pool = POOL,
                            onMoveToTier = { _, _ -> },
                            onRemove = {},
                            onAdjustPicture = {},
                            onRename = {},
                        )
                    }
                }
            }
        }
        // Whatever the window, every tier but the hopeless ten is in sight at once.
        if (labels.size < 10) labels.indices.forEach { composeRule.onNodeWithTag(TierDetailTestTags.moveSheetTierOption(it + 1L)).assertIsDisplayed() }
        capture(name)
    }

    private fun viewer(name: String, opened: Int = 0) {
        show(WindowShape.Narrow, short = false, dark = false) { PictureViewerContent(board().pictures(), opened, onClose = {}) }
        capture(name)
    }

    private fun picked(name: String, shape: WindowShape, dark: Boolean = false, id: Long = 1) {
        show(shape, short = false, dark = dark) { TierDetailScreenContent(state = TierDetailUiState.Success(board())) }
        composeRule.onNodeWithTag(TierDetailTestTags.tile(id)).performClick()
        composeRule.onNodeWithTag(TierDetailTestTags.VIEW_PICTURE, useUnmergedTree = true).assertIsDisplayed()
        capture(name)
    }

    private fun show(shape: WindowShape, short: Boolean, dark: Boolean, content: @Composable () -> Unit) = composeRule.setContent {
        CompositionLocalProvider(
            LocalWindowShape provides shape,
            LocalShortWindow provides short,
            LocalBoardLayoutMemory provides InMemoryBoardLayoutMemory(),
        ) { TierYourLifeTheme(darkTheme = dark, content = content) }
    }

    private fun capture(name: String) {
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    private companion object {
        const val PHONE = "w411dp-h914dp-normal-long-notround-port-420dpi-keyshidden-nonav"
        const val SMALL = "w320dp-h640dp-normal-notlong-notround-port-xhdpi-keyshidden-nonav"
        const val LANDSCAPE = "w914dp-h411dp-normal-long-notround-land-420dpi-keyshidden-nonav"
        const val TABLET = "w800dp-h1280dp-xlarge-long-notround-port-xhdpi-keyshidden-nonav"
        const val TABLET_LANDSCAPE = "w1280dp-h800dp-xlarge-long-notround-land-xhdpi-keyshidden-nonav"
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))

        val LETTERS = listOf("S", "A", "B", "C", "D")
        val NINE_WORDS = listOf("Perfect", "Great", "Good", "Fine", "Okay", "So-so", "Weak", "Bad", "Awful")
        val COLOURS = listOf("#B03A32" to "#F1948C", "#C06A25" to "#E9A867", "#B88A00" to "#D8C05A", "#3F7F55" to "#7FC393", "#3C6E99" to "#86B8DE")
        val COMMONS = PictureAttribution("wikimedia", author = "Jane Doe", license = "CC BY 4.0")

        fun cat(id: Long, name: String, picture: String? = "https://img.test/960x1200/$id.jpg") =
            TierItem(id = id, title = name, imageUrl = picture, attribution = COMMONS.takeIf { picture != null })

        fun tiers(labels: List<String>) = labels.mapIndexed { at, label ->
            val (light, dark) = COLOURS[at % COLOURS.size]
            Tier(id = at + 1L, label = label, colorLight = light, colorDark = dark, items = emptyList())
        }

        val POOL = Tier(6, "Pool", "#000000", "#000000", listOf(cat(5, "Siberian"), cat(6, "Norwegian Forest Cat")), isPool = true)

        fun board(): TierList {
            val cards = mapOf(1L to listOf(cat(1, "Maine Coon"), cat(2, "Ragdoll", "https://img.test/1200x800/2.jpg")), 2L to listOf(cat(3, "Persian")))
            return TierList(1, "Cat breeds", tiers(LETTERS).map { it.copy(items = cards[it.id].orEmpty()) } + POOL)
        }
    }
}
