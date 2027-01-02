package com.artiuillab.tieryourlife.feature.tier.board.components.note

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.color.ReadyColours
import com.artiuillab.tieryourlife.core.theme.color.ThemeColour
import com.artiuillab.tieryourlife.core.theme.layout.InMemoryBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.LocalBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.LocalShortWindow
import com.artiuillab.tieryourlife.core.theme.layout.LocalWindowShape
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.feature.community.domain.model.ListNotes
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
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Designer's pages of 02.01.2027 for showing one's words: who reads them, the question before they go, and the reader's side. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = PHONE)
class ShownThoughtsScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val pictures = DrawnPictures()

    @Before
    fun drawPictures() = pictures.install(composeRule.activity)

    @After
    fun putBack() = pictures.reset()

    @Test
    fun own_everyone() = own("thoughts_own_everyone", FEW, SHOWN)

    @Test
    fun own_notShown_dark() = own("thoughts_own_not_shown_dark", FEW, ListNotes(), dark = true)

    @Test
    fun own_older_long() = own("thoughts_own_older", MANY, SHOWN.copy(out = mapOf("many" to "Before")))

    @Test
    fun own_hidden() = own("thoughts_own_hidden", FEW, SHOWN.copy(out = emptyMap(), hidden = setOf("few")))

    @Test
    fun own_hiding() = own("thoughts_own_hiding", FEW, SHOWN, CardChange("few", hiding = true))

    @Test
    fun own_notHidden_dark() = own("thoughts_own_not_hidden_dark", FEW, SHOWN, CardChange("few", hiding = true, ThoughtsTrouble.NotSaved), dark = true)

    @Test
    fun own_emptyWhileShown() = own("thoughts_own_empty", EMPTY, SHOWN)

    @Test
    fun own_writing() = own("thoughts_own_writing", FEW, SHOWN, writing = true)

    @Test
    @Config(qualifiers = "ru-$SMALL")
    fun own_small_largeText_russian() = own("thoughts_own_small_ru_large", FEW, SHOWN.copy(out = mapOf("few" to "Before")), fontScale = 1.3f)

    @Test
    @Config(qualifiers = TABLET)
    fun own_tablet() = own("thoughts_own_tablet", MANY, SHOWN)

    @Test
    fun ask_new() = ask("thoughts_ask_new", ThoughtsAsk(ThoughtsAsk.Kind.New, LIST.written().take(2)))

    @Test
    fun ask_first_dark() = ask("thoughts_ask_first_dark", ThoughtsAsk(ThoughtsAsk.Kind.First, LIST.written()), dark = true)

    @Test
    fun ask_fromCard_failed() = ask("thoughts_ask_from_card_failed", ThoughtsAsk(ThoughtsAsk.Kind.FromCard, LIST.written().take(1), failed = true))

    @Test
    fun ask_matcha() = ask("thoughts_ask_matcha", ThoughtsAsk(ThoughtsAsk.Kind.New, LIST.written().take(2)), colour = ReadyColours.colourOf(ReadyColours.MATCHA, 0))

    @Test
    @Config(qualifiers = "ru-$SMALL")
    fun ask_small_largeText_russian() = ask("thoughts_ask_small_ru_large", ThoughtsAsk(ThoughtsAsk.Kind.First, LIST.written()), fontScale = 1.3f)

    @Test
    @Config(qualifiers = "ar-ldrtl-$PHONE")
    fun ask_arabic() = ask("thoughts_ask_ar", ThoughtsAsk(ThoughtsAsk.Kind.New, LIST.written()))

    @Test
    fun reader_board() {
        show { Board(TierDetailActions(placesWhenReadOnly = true, readerThoughts = reader()), readOnly = true) }
        capture("thoughts_reader_board")
    }

    @Test
    fun reader_short() = reader("thoughts_reader_short", FEW, reader())

    @Test
    fun reader_long_dark() = reader("thoughts_reader_long_dark", MANY, reader(), dark = true)

    @Test
    fun reader_loading() = reader("thoughts_reader_loading", FEW, reader(words = null), ring = true)

    @Test
    fun reader_failed() = reader("thoughts_reader_failed", FEW, reader(words = null, failed = true))

    @Test
    @Config(qualifiers = LANDSCAPE)
    fun reader_landscape() = reader("thoughts_reader_landscape", MANY, reader())

    @Test
    @Config(qualifiers = TABLET)
    fun reader_tablet() = reader("thoughts_reader_tablet", MANY, reader())

    @Test
    @Config(qualifiers = "ar-ldrtl-$PHONE")
    fun reader_arabic() = reader("thoughts_reader_ar", FEW, reader())

    /** Somebody's words keep their own direction, whatever the app speaks; both of them stand in one column here. */
    @Test
    fun reader_arabicWords_inAnEnglishApp() {
        reader("thoughts_reader_arabic_words", FEW, reader(words = mapOf(FEW to ARABIC)))
        assertEquals(ResolvedTextDirection.Rtl, directionOf(ARABIC))
    }

    @Test
    @Config(qualifiers = "ar-ldrtl-$PHONE")
    fun englishWords_inAnArabicApp_runFromTheLeft() {
        show { Board(TierDetailActions(placesWhenReadOnly = true, readerThoughts = reader()), readOnly = true) }
        open(FEW)
        assertEquals(ResolvedTextDirection.Ltr, directionOf("The only film that made me call my mother."))
    }

    @Test
    @Config(qualifiers = LANDSCAPE)
    fun reader_failed_landscape() = reader("thoughts_reader_failed_landscape", MANY, reader(words = null, failed = true))

    private fun directionOf(words: String): ResolvedTextDirection {
        val laid = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(words).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(laid) }
        return laid.single().getParagraphDirection(0)
    }

    private fun reader(words: Map<Long, String>? = mapOf(FEW to "The only film that made me call my mother.", MANY to LONG), failed: Boolean = false) =
        ReaderThoughts(setOf(FEW, MANY), words, failed, onReport = {}, author = { Text("Olena Marchuk", style = MaterialTheme.typography.bodyMedium) })

    private fun own(
        name: String, id: Long, notes: ListNotes, change: CardChange? = null, dark: Boolean = false, fontScale: Float = 1f, writing: Boolean = false,
    ) {
        composeRule.mainClock.autoAdvance = change?.trouble != null || change == null
        show(dark, fontScale) { Board(TierDetailActions(words = WordsInMemory(), thoughts = Thoughts(ThoughtsState(notes = notes, card = change), NoCalls))) }
        open(id)
        if (writing) {
            composeRule.onNodeWithTag(TierDetailTestTags.NOTE_WORDS).performSemanticsAction(SemanticsActions.OnClick)
            composeRule.runOnUiThread { composeRule.activity.fakeKeyboard(KEYBOARD) }
        }
        capture(name)
    }

    private fun reader(name: String, id: Long, thoughts: ReaderThoughts, dark: Boolean = false, ring: Boolean = false) {
        composeRule.mainClock.autoAdvance = !ring
        show(dark) { Board(TierDetailActions(placesWhenReadOnly = true, readerThoughts = thoughts), readOnly = true) }
        open(id)
        capture(name)
    }

    private fun open(id: Long) {
        composeRule.onNodeWithTag(TierDetailTestTags.tile(id)).performTouchInput { doubleClick() }
        // A ring turns for ever: the clock is moved by hand there.
        if (!composeRule.mainClock.autoAdvance) composeRule.mainClock.advanceTimeBy(SETTLED)
        // The page's colour is read beside the drawing, which nothing else waits for.
        val picture = LIST.placedCards().first { it.item.id == id }.item.imageUrl
        composeRule.waitUntil(WAIT) { knownColour(picture).read }
        if (!composeRule.mainClock.autoAdvance) composeRule.mainClock.advanceTimeBy(SETTLED)
    }

    private fun ask(name: String, ask: ThoughtsAsk, dark: Boolean = false, fontScale: Float = 1f, colour: ThemeColour = ThemeColour.Lavender) {
        show(dark, fontScale, colour) {
            Column {
                Surface(Modifier.widthIn(max = 640.dp).align(Alignment.CenterHorizontally), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    ThoughtsAskContent(ask, NoCalls)
                }
            }
        }
        capture(name)
    }

    @Composable
    private fun Board(actions: TierDetailActions, readOnly: Boolean = false) =
        TierDetailScreenContent(state = TierDetailUiState.Success(LIST), actions = actions, readOnly = readOnly)

    private fun show(dark: Boolean = false, fontScale: Float = 1f, colour: ThemeColour = ThemeColour.Lavender, content: @Composable () -> Unit) {
        composeRule.setContent {
            val density = LocalDensity.current
            val rtl = LocalConfiguration.current.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL
            BoxWithConstraints(Modifier.fillMaxSize()) {
                CompositionLocalProvider(
                    LocalWindowShape provides WindowShape.of(maxWidth, maxHeight),
                    LocalShortWindow provides WindowShape.isShort(maxHeight),
                    LocalBoardLayoutMemory provides InMemoryBoardLayoutMemory(),
                    LocalDensity provides Density(density.density, fontScale),
                    LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                ) {
                    TierYourLifeTheme(darkTheme = dark, colour = colour) { Box(Modifier.fillMaxSize()) { content() } }
                }
            }
        }
        composeRule.runOnUiThread { composeRule.activity.fakeSystemBars(STATUS_BAR_DP, 0) }
    }

    private fun capture(name: String) {
        if (composeRule.mainClock.autoAdvance) composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    private companion object {
        const val ARABIC = "الفيلم الوحيد الذي جعلني أتصل بأمي."
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))
        const val WAIT = 5_000L
        const val SETTLED = 1_000L
        const val KEYBOARD = 320
        const val EMPTY = 1L
        const val FEW = 2L
        const val MANY = 3L

        val LONG = """
            I saw it in the cinema the week it came out and did not sleep that night. The docking scene is the loudest silence I have heard.

            What stays is the bookshelf: a father who can only push the books out. I think of it every time I leave home for long.
        """.trimIndent()

        val SHOWN = ListNotes(version = 3, show = true, out = mapOf("few" to "The only film that made me call my mother.", "many" to LONG))

        fun TierList.written(): List<TierItem> = tiers.flatMap { it.items }.filter { it.note != null }

        fun film(id: Long, name: String, picture: String, uid: String, words: String? = null) =
            TierItem(id, name, "https://img.test/$picture.jpg", uid = uid, note = words?.let { CardNote(it, 1, 1) })

        val LIST = TierList(
            1, "Films that stayed with me",
            listOf(
                Tier(
                    1, "S", "#B03A32", "#F1948C",
                    listOf(
                        film(MANY, "Interstellar", "600x900/3", "many", LONG),
                        film(EMPTY, "Dune", "600x900/1", "empty"),
                        film(FEW, "Arrival", "900x600/2", "few", "The only film that made me call my mother."),
                    ),
                ),
                Tier(
                    2, "A", "#C06A25", "#E9A867",
                    listOf(film(4, "Stalker", "600x900/6", "rain", "Rain, and nobody hurries."), film(5, "Dunkirk", "600x900/7", "clock", "The clock never stops.")),
                ),
            ),
            publishedId = "p",
        )
    }
}

private const val PHONE = "w411dp-h914dp-normal-long-notround-port-420dpi-keyshidden-nonav"
private const val SMALL = "w320dp-h640dp-normal-notlong-notround-port-xhdpi-keyshidden-nonav"
private const val LANDSCAPE = "w914dp-h411dp-normal-long-notround-land-420dpi-keyshidden-nonav"
private const val TABLET = "w1280dp-h800dp-xlarge-long-notround-land-xhdpi-keyshidden-nonav"
