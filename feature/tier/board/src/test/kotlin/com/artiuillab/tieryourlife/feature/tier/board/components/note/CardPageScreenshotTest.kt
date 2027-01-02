package com.artiuillab.tieryourlife.feature.tier.board.components.note

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.InMemoryBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.LocalBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.LocalShortWindow
import com.artiuillab.tieryourlife.core.theme.layout.LocalWindowShape
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.feature.tier.board.STATUS_BAR_DP
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailActions
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailScreenContent
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.DrawnPictures
import com.artiuillab.tieryourlife.feature.tier.board.fakeKeyboard
import com.artiuillab.tieryourlife.feature.tier.board.fakeSystemBars
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardNote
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

/** The Designer's page of 02.01 for one card: empty, with few words, with many and while they are written, in every window. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CardPageScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val pictures = DrawnPictures()
    private var list = LIST

    @Before
    fun drawPictures() = pictures.install(composeRule.activity)

    @After
    fun putBack() = pictures.reset()

    @Test
    @Config(sdk = [35], qualifiers = PHONE)
    fun board_light() = board("note_board_light", dark = false)

    @Test
    @Config(sdk = [35], qualifiers = PHONE)
    fun board_dark() = board("note_board_dark", dark = true)

    @Test
    @Config(sdk = [35], qualifiers = PHONE)
    fun board_rightToLeft() = board("note_board_rtl", dark = false, rtl = true)

    @Test
    @Config(sdk = [35], qualifiers = PHONE)
    fun empty() = page("note_page_empty", EMPTY)

    @Test
    @Config(sdk = [35], qualifiers = PHONE)
    fun short_dark() = page("note_page_short_dark", FEW, dark = true)

    @Test
    @Config(sdk = [35], qualifiers = PHONE)
    fun long() = page("note_page_long", MANY)

    @Test
    @Config(sdk = [35], qualifiers = PHONE)
    fun withoutPicture() = page("note_page_no_picture", PLAIN)

    @Test
    @Config(sdk = [35], qualifiers = PHONE)
    fun writing() = page("note_page_writing", MANY, writing = true, keyboard = 320)

    @Test
    @Config(sdk = [35], qualifiers = SMALL)
    fun small_largeText() = page("note_page_small_large_text", MANY, fontScale = 1.3f)

    @Test
    @Config(sdk = [35], qualifiers = SMALL)
    fun small_largeText_writing() = page("note_page_small_large_text_writing", MANY, fontScale = 1.3f, writing = true, keyboard = 260)

    @Test
    @Config(sdk = [35], qualifiers = SMALL)
    fun small_largeText_empty() = page("note_page_small_large_text_empty", EMPTY, fontScale = 1.3f)

    @Test
    @Config(sdk = [35], qualifiers = LANDSCAPE)
    fun landscape() = page("note_page_landscape", MANY)

    @Test
    @Config(sdk = [35], qualifiers = LANDSCAPE)
    fun landscape_writing() = page("note_page_landscape_writing", MANY, writing = true, keyboard = 200)

    @Test
    @Config(sdk = [35], qualifiers = FOLD)
    fun fold() = page("note_page_fold", FEW)

    /** As wide as the column of words, and no wider. */
    @Test
    @Config(sdk = [35], qualifiers = FOLD)
    fun fold_veryWidePicture() = page("note_page_fold_wide", WIDE)

    @Test
    @Config(sdk = [35], qualifiers = PHONE)
    fun long_listNameInTwoLines() {
        list = LIST.copy(title = "Films that stayed with me for a very long time")
        page("note_page_long_list_name", MANY)
    }

    @Test
    @Config(sdk = [35], qualifiers = TABLET_LANDSCAPE)
    fun tablet() = page("note_page_tablet", MANY)

    private fun board(name: String, dark: Boolean, rtl: Boolean = false) {
        show(dark, 1f, rtl)
        capture(name)
    }

    private fun page(name: String, id: Long, dark: Boolean = false, fontScale: Float = 1f, writing: Boolean = false, keyboard: Int = 0) {
        show(dark, fontScale)
        composeRule.onNodeWithTag(TierDetailTestTags.tile(id)).performTouchInput { doubleClick() }
        // The page's colour is read beside the drawing, which nothing else waits for.
        val picture = LIST.placedCards().first { it.item.id == id }.item.imageUrl
        composeRule.waitUntil(WAIT_MILLIS) { knownColour(picture).read }
        composeRule.waitForIdle()
        if (writing) {
            composeRule.onNodeWithTag(TierDetailTestTags.NOTE_WORDS).performSemanticsAction(SemanticsActions.OnClick)
            composeRule.runOnUiThread { composeRule.activity.fakeKeyboard(keyboard) }
        }
        capture(name)
    }

    private fun show(dark: Boolean, fontScale: Float, rtl: Boolean = false) {
        composeRule.setContent {
            val density = LocalDensity.current
            BoxWithConstraints(Modifier.fillMaxSize()) {
                CompositionLocalProvider(
                    LocalWindowShape provides WindowShape.of(maxWidth, maxHeight),
                    LocalShortWindow provides WindowShape.isShort(maxHeight),
                    LocalBoardLayoutMemory provides InMemoryBoardLayoutMemory(),
                    LocalDensity provides Density(density.density, fontScale),
                    LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                ) {
                    TierYourLifeTheme(darkTheme = dark) {
                        Box(Modifier.fillMaxSize()) {
                            TierDetailScreenContent(state = TierDetailUiState.Success(list), actions = TierDetailActions(words = WordsInMemory()))
                        }
                    }
                }
            }
        }
        composeRule.runOnUiThread { composeRule.activity.fakeSystemBars(STATUS_BAR_DP, 0) }
    }

    private fun capture(name: String) {
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    private companion object {
        const val PHONE = "w411dp-h914dp-normal-long-notround-port-420dpi-keyshidden-nonav"
        const val SMALL = "w320dp-h640dp-normal-notlong-notround-port-xhdpi-keyshidden-nonav"
        const val LANDSCAPE = "w914dp-h411dp-normal-long-notround-land-420dpi-keyshidden-nonav"
        const val FOLD = "w673dp-h841dp-large-notlong-notround-port-420dpi-keyshidden-nonav"
        const val TABLET_LANDSCAPE = "w1280dp-h800dp-xlarge-long-notround-land-xhdpi-keyshidden-nonav"
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))

        const val WAIT_MILLIS = 5_000L
        const val EMPTY = 1L
        const val FEW = 2L
        const val MANY = 3L
        const val PLAIN = 4L
        const val WIDE = 7L

        val LONG = """
            I saw it in the cinema the week it came out and did not sleep that night. The docking scene is the loudest silence I have heard.

            What stays is the bookshelf: a father who can only push the books out. I think of it every time I leave home for long.

            Second time, at home, the speech about love sounded weaker. Still S, because nothing else made me look up at the sky for a week.
        """.trimIndent()

        fun note(text: String) = CardNote(text, 1, 1)

        val LIST = TierList(
            1, "Films that stayed with me",
            listOf(
                Tier(
                    1, "S", "#B03A32", "#F1948C",
                    listOf(
                    TierItem(MANY, "Interstellar", "https://img.test/600x900/3.jpg", note = note(LONG)),
                    TierItem(EMPTY, "Dune", "https://img.test/600x900/1.jpg"),
                    TierItem(FEW, "Arrival", "https://img.test/900x600/2.jpg", note = note("The only film that made me call my mother.")),
                ),
                ),
                Tier(
                    2, "A", "#C06A25", "#E9A867",
                    listOf(
                    TierItem(PLAIN, "The Grand Budapest Hotel", null, note = note("Pink.")),
                    TierItem(5, "Portrait of a Lady on Fire", null),
                ),
                ),
                Tier(3, "B", "#B88A00", "#D8C05A", listOf(TierItem(WIDE, "Dunkirk", "https://img.test/1800x600/7.jpg"))),
                Tier(4, "Pool", "#000000", "#000000", listOf(TierItem(6, "Stalker", "https://img.test/600x900/6.jpg", note = note("Rain."))), isPool = true),
            ),
        )
    }
}
