package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.LocalWindowShape
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailActions
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailScreenContent
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Designer, 24.12, points 3 and 5: an empty list of one's own says what to do, and asks for its name. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w360dp-h880dp-xhdpi")
class TrayAskTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val list = mutableStateOf(board())
    private val ask = mutableStateOf<TrayAsk?>(TrayAsk.Films)
    private val renames = mutableListOf<String>()

    private fun show(dark: Boolean = false, readOnly: Boolean = false, width: Int = 360, height: Int = 880) {
        composeRule.setContent {
            CompositionLocalProvider(LocalWindowShape provides WindowShape.of(width.dp, height.dp)) {
                TierYourLifeTheme(darkTheme = dark) {
                    TierDetailScreenContent(
                        state = TierDetailUiState.Success(list.value),
                        actions = TierDetailActions(onAddClick = {}, onPlay = {}, onRenameList = { renames += it }, trayAsk = ask.value, openPoolAtStart = true),
                        readOnly = readOnly,
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun head() = composeRule.onNodeWithTag(TierDetailTestTags.POOL_COUNT, useUnmergedTree = true)

    private fun trayHeight(): Int = composeRule.onNodeWithTag(TierDetailTestTags.POOL_PANEL).fetchSemanticsNode().size.height

    private fun capture(name: String, dark: Boolean = false, width: Int = 360, height: Int = 880) {
        show(dark, width = width, height = height)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    @Test
    fun untilTheThirdCard_theTraySaysWhatToDo() {
        show()
        head().assertTextEquals("Pick 3 films to start")

        list.value = board(left = 2)
        composeRule.waitForIdle()
        head().assertTextEquals("Pick 3 films to start")

        list.value = board(left = 3)
        composeRule.waitForIdle()
        head().assertTextEquals("3 cards left")

        list.value = board(left = 1, placed = 1)
        composeRule.waitForIdle()
        head().assertTextEquals("1 card left")
    }

    @Test
    fun aCardWaitingForItsTier_isSaidFirst() {
        list.value = board(left = 1)
        show()
        composeRule.onNodeWithTag(TierDetailTestTags.tile(1)).performClick()
        composeRule.waitForIdle()
        head().assertTextEquals("Tap a tier")
    }

    @Test
    fun aListToRead_asksForNothing() {
        list.value = board(left = 2)
        show(readOnly = true)
        composeRule.onNodeWithText("Pick 3 films to start", useUnmergedTree = true).assertDoesNotExist()
    }

    private fun theTrayDoesNotGrow(width: Int, height: Int) {
        ask.value = null
        show(width = width, height = height)
        TrayAsk.entries.forEach { words ->
            (0..2).forEach { cards ->
                list.value = board(left = cards)
                ask.value = null
                composeRule.waitForIdle()
                val before = trayHeight()
                ask.value = words
                composeRule.waitForIdle()
                assertEquals("$words with $cards cards", before, trayHeight())
            }
        }
    }

    @Test
    fun theTrayIsAsTallAsWithItsCount() = theTrayDoesNotGrow(360, 880)

    @Test
    @Config(qualifiers = "fr-w320dp-h640dp-mdpi")
    fun theTrayIsAsTall_inFrenchOnTheSmallestPhone() = theTrayDoesNotGrow(320, 640)

    @Test
    @Config(qualifiers = "de-w320dp-h640dp-mdpi", fontScale = 1.3f)
    fun theTrayIsAsTall_inLargeType() = theTrayDoesNotGrow(320, 640)

    @Test
    fun theSectionPicksTheWords() {
        assertEquals(
            listOf(TrayAsk.Films, TrayAsk.Games, TrayAsk.Books, TrayAsk.Cards, TrayAsk.Cards),
            listOf("film_tv", "games", "books", "music", null).map(TrayAsk::of),
        )
    }

    @Test
    fun noNameYet_theFieldOpensEmpty_andClosedEmptyRenamesNothing() {
        list.value = board(title = UNNAMED)
        show()
        val name = composeRule.onNodeWithTag(TierDetailTestTags.HEADER_TITLE)
        name.assertTextEquals("Name your list")
        composeRule.onNodeWithText(UNNAMED).assertDoesNotExist()

        name.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Name your list", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag(TierDetailTestTags.HEADER_TITLE).performImeAction()
        composeRule.waitForIdle()
        assertEquals(emptyList<String>(), renames)
        composeRule.onNodeWithTag(TierDetailTestTags.HEADER_TITLE).assertTextEquals("Name your list")

        composeRule.onNodeWithTag(TierDetailTestTags.HEADER_TITLE).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(TierDetailTestTags.HEADER_TITLE).performTextReplacement("Road trips")
        composeRule.onNodeWithTag(TierDetailTestTags.HEADER_TITLE).performImeAction()
        composeRule.waitForIdle()
        assertEquals(listOf("Road trips"), renames)
    }

    @Test
    fun films_withNoAnswer() = capture("board_empty_films")

    @Test
    fun unnamed() {
        list.value = board(title = UNNAMED)
        ask.value = TrayAsk.Cards
        capture("board_empty_unnamed")
    }

    @Test
    fun unnamed_dark() {
        list.value = board(title = UNNAMED)
        ask.value = TrayAsk.Cards
        capture("board_empty_unnamed_dark", dark = true)
    }

    private fun captureNaming(name: String, dark: Boolean) {
        list.value = board(title = UNNAMED)
        ask.value = TrayAsk.Cards
        show(dark)
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag(TierDetailTestTags.HEADER_TITLE).performClick()
        composeRule.mainClock.advanceTimeBy(FIELD_OPEN_MILLIS)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    @Test
    fun naming() = captureNaming("board_naming", dark = false)

    @Test
    fun naming_dark() = captureNaming("board_naming_dark", dark = true)

    @Test
    @Config(qualifiers = "fr-w320dp-h640dp-mdpi")
    fun films_french_onTheSmallestPhone() = capture("board_empty_films_fr_320", width = 320, height = 640)

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-mdpi")
    fun films_russian_onTheSmallestPhone() = capture("board_empty_films_ru_320", width = 320, height = 640)

    private companion object {
        const val UNNAMED = "Untitled list"
        const val FIELD_OPEN_MILLIS = 100L
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f))
        val ROWS = listOf("S" to "#B03A32", "A" to "#C06A25", "B" to "#B58900", "C" to "#3E8056", "D" to "#3D6E9E")

        fun board(left: Int = 0, placed: Int = 0, title: String = "Films"): TierList {
            val cards = List(left + placed) { TierItem(it + 1L, "Card ${it + 1}", null) }
            return TierList(
                id = 1,
                title = title,
                tiers = ROWS.mapIndexed { at, (label, colour) -> Tier(at + 1L, label, colour, colour, if (at == 0) cards.drop(left) else emptyList()) } +
                    Tier(9, "Pool", "#DAD7E0", "#46464F", cards.take(left), isPool = true),
            )
        }
    }
}
