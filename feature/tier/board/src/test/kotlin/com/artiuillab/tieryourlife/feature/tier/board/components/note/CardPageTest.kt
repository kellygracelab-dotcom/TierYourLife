package com.artiuillab.tieryourlife.feature.tier.board.components.note

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.InMemoryBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.LocalBoardLayoutMemory
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailActions
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailScreenContent
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.DrawnPictures
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.TierListSettingsScreenContent
import com.artiuillab.tieryourlife.feature.tier.board.fakeKeyboard
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardNote
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** One's own card opens its page, where its words are read, written and kept; somebody else's card opens as it did. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-normal-long-notround-port-420dpi-keyshidden-nonav")
class CardPageTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val pictures = DrawnPictures()
    private val words = WordsInMemory()
    private val memory = InMemoryBoardLayoutMemory()
    private val moves = mutableListOf<Triple<Long, Long, Int>>()
    private var list by mutableStateOf(board())

    @Before
    fun drawPictures() = pictures.install(composeRule.activity)

    @After
    fun putBack() = pictures.reset()

    @Test
    fun aDoubleTap_opensThePage_andBackClosesIt() {
        setBoard()
        open(DUNE)
        node(TierDetailTestTags.CARD_PAGE_NAME).assertTextEquals("Dune")
        node(TierDetailTestTags.NOTE_FIELD).assertDoesNotExist()
        back()
        node(TierDetailTestTags.CARD_PAGE).assertDoesNotExist()
        assertEquals(emptyList<Any>(), moves)
    }

    @Test
    fun aPickedCard_hasOpenInsteadOfView_evenWithoutAPicture() {
        setBoard()
        node(TierDetailTestTags.tile(PLAIN)).performClick()
        node(TierDetailTestTags.VIEW_PICTURE).performClick()
        composeRule.waitForIdle()
        node(TierDetailTestTags.CARD_PAGE_NAME).assertTextEquals("Solaris")
        node(TierDetailTestTags.CARD_PAGE_PICTURE).assertDoesNotExist()
    }

    @Test
    fun aTapOnTheWords_beginsTheWriting_andEveryLetterIsKept() {
        setBoard()
        open(DUNE)
        node(TierDetailTestTags.NOTE_WORDS).performClick()
        node(TierDetailTestTags.NOTE_FIELD).assertIsFocused()
        node(TierDetailTestTags.NOTE_STATE).assertTextEquals("Only you see this")

        node(TierDetailTestTags.NOTE_FIELD).performTextInput("Sand")
        assertEquals("Sand", words.kept[DUNE])
        node(TierDetailTestTags.NOTE_STATE).assertTextEquals("Saved")

        node(TierDetailTestTags.NOTE_DONE).performClick()
        node(TierDetailTestTags.NOTE_FIELD).assertDoesNotExist()
        node(TierDetailTestTags.CARD_PAGE).assertIsDisplayed()
        composeRule.onNodeWithTag(TierDetailTestTags.NOTE_WORDS).assertTextEquals("Sand")
    }

    @Test
    fun back_endsTheWritingFirst_andClosesThePageSecond() {
        setBoard()
        write(DUNE, "Sand")
        back()
        node(TierDetailTestTags.NOTE_FIELD).assertDoesNotExist()
        node(TierDetailTestTags.CARD_PAGE).assertIsDisplayed()
        back()
        node(TierDetailTestTags.CARD_PAGE).assertDoesNotExist()
        assertEquals("Sand", words.kept[DUNE])
    }

    @Test
    fun theKeyboardPutAway_endsTheWriting() {
        setBoard()
        write(DUNE, "Sand")
        keyboard(300)
        node(TierDetailTestTags.NOTE_FIELD).assertIsDisplayed()
        keyboard(0)
        node(TierDetailTestTags.NOTE_FIELD).assertDoesNotExist()
        node(TierDetailTestTags.CARD_PAGE).assertIsDisplayed()
    }

    @Test
    fun turnedOver_theScreenIsStillWriting_withTheSameWords() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Board() }
        write(DUNE, "Sand")
        restoration.emulateSavedInstanceStateRestore()
        node(TierDetailTestTags.NOTE_FIELD).assertIsDisplayed()
        assertEquals("Sand", typed())
    }

    @Test
    fun theWordsTakenAway_areNoWords() {
        setBoard()
        open(ARRIVAL)
        composeRule.onNodeWithTag(TierDetailTestTags.NOTE_WORDS).performClick()
        node(TierDetailTestTags.NOTE_FIELD).performTextClearance()
        assertEquals("", words.kept[ARRIVAL])
    }

    @Test
    fun nearTheEnd_theRoomIsCounted_andNoMoreGoesIn() {
        setBoard()
        write(DUNE, "x".repeat(COUNTED_FROM - 1))
        node(TierDetailTestTags.NOTE_COUNT).assertDoesNotExist()
        node(TierDetailTestTags.NOTE_FIELD).performTextInput("x")
        node(TierDetailTestTags.NOTE_COUNT).assertTextEquals("3,800 / 4,000")
        node(TierDetailTestTags.NOTE_FIELD).performTextInput("y".repeat(500))
        node(TierDetailTestTags.NOTE_COUNT).assertTextEquals("4,000 / 4,000")
        assertEquals(CardNote.LONGEST, words.kept.getValue(DUNE).length)
    }

    @Test
    fun theArrowsAndASwipe_goThroughTheListInOrder() {
        setBoard()
        open(DUNE)
        node(TierDetailTestTags.CARD_PAGE_PREVIOUS).assertIsNotEnabled()
        node(TierDetailTestTags.CARD_PAGE_NEXT).performClick()
        assertPageOf("Arrival")
        node(TierDetailTestTags.CARD_PAGE).performTouchInput { swipeLeft() }
        assertPageOf("Solaris")
        node(TierDetailTestTags.CARD_PAGE_NEXT).performClick()
        assertPageOf("Stalker")
        node(TierDetailTestTags.CARD_PAGE_NEXT).assertIsNotEnabled()
        node(TierDetailTestTags.CARD_PAGE_PREVIOUS).assertIsEnabled()
    }

    @Test
    fun theWords_stayWithTheirCard_asThePagesAreLeafed() {
        setBoard()
        write(DUNE, "Sand")
        node(TierDetailTestTags.NOTE_DONE).performClick()
        node(TierDetailTestTags.CARD_PAGE_NEXT).performClick()
        assertPageOf("Arrival")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(TierDetailTestTags.NOTE_WORDS).performClick()
        node(TierDetailTestTags.NOTE_FIELD).performTextInput("!")
        assertEquals(mapOf(DUNE to "Sand", ARRIVAL to "Call her!"), words.kept.toMap())
    }

    @Test
    fun theMenu_opensWhatWasThere_andAMoveKeepsThePage() {
        setBoard()
        open(DUNE)
        node(TierDetailTestTags.CARD_PAGE_MORE).performClick()
        node(TierDetailTestTags.MOVE_SHEET).assertIsDisplayed()
        node(TierDetailTestTags.moveSheetTierOption(TIER_A)).performClick()
        assertEquals(listOf(Triple(DUNE, TIER_A, 1)), moves)

        val dune = list.tiers[0].items[0]
        list = list.copy(tiers = list.tiers.map { t -> if (t.id == TIER_S) t.copy(items = t.items - dune) else if (t.id == TIER_A) t.copy(items = t.items + dune) else t })
        assertPageOf("Dune")
    }

    @Test
    fun theCardGone_closesItsPage() {
        setBoard()
        open(DUNE)
        list = list.copy(tiers = list.tiers.map { t -> t.copy(items = t.items.filterNot { it.id == DUNE }) })
        composeRule.waitForIdle()
        node(TierDetailTestTags.CARD_PAGE).assertDoesNotExist()
    }

    @Test
    fun thePicture_opensOnTheWholeScreen_andComesBackToThePage() {
        setBoard()
        open(DUNE)
        node(TierDetailTestTags.CARD_PAGE_PICTURE).performClick()
        node(TierDetailTestTags.PICTURE_VIEWER).assertIsDisplayed()
        node(TierDetailTestTags.PICTURE_CLOSE).performClick()
        composeRule.waitForIdle()
        node(TierDetailTestTags.PICTURE_VIEWER).assertDoesNotExist()
        node(TierDetailTestTags.CARD_PAGE).assertIsDisplayed()
    }

    @Test
    fun aCardWithWords_saysSo_withTheCornerAndWithout() {
        setBoard()
        assertEquals("Arrival, has text", spoken(ARRIVAL))
        assertEquals("Dune", spoken(DUNE))
        memory.cornerOnCards = false
        composeRule.waitForIdle()
        assertEquals("Arrival, has text", spoken(ARRIVAL))
    }

    @Test
    fun somebodyElsesCard_opensItsDetails_andSaysNothingOfWords() {
        setBoard(own = false)
        assertEquals("Arrival", spoken(ARRIVAL))
        node(TierDetailTestTags.tile(ARRIVAL)).performTouchInput { doubleClick() }
        composeRule.waitForIdle()
        node(TierDetailTestTags.CARD_PAGE).assertDoesNotExist()
        node(TierDetailTestTags.MOVE_SHEET).assertIsDisplayed()
    }

    @Test
    fun somebodyElsesCard_withoutAPicture_offersNothingToOpen() {
        setBoard(own = false)
        node(TierDetailTestTags.tile(PLAIN)).performClick()
        node(TierDetailTestTags.VIEW_PICTURE).assertDoesNotExist()
    }

    @Test
    fun theCornersSwitch_isThereOnceACardHasWords() {
        var any by mutableStateOf(false)
        composeRule.setContent {
            CompositionLocalProvider(LocalBoardLayoutMemory provides memory) {
                TierYourLifeTheme {
                    TierListSettingsScreenContent(list = list, onBack = {}, onAddTier = { _, _, _, _ -> }, onSetDisplayMode = {}, hasWords = any)
                }
            }
        }
        node(TierDetailTestTags.NAMES_ON_CARDS).performScrollTo()
        node(TierDetailTestTags.CORNER_ON_CARDS).assertDoesNotExist()

        any = true
        composeRule.onNodeWithTag(TierDetailTestTags.CORNER_ON_CARDS).performScrollTo().assertIsOn().performClick().assertIsOff()
        assertEquals(false, memory.cornerOnCards)
        assertEquals(true, memory.namesOnCards)
    }

    private fun open(id: Long) {
        node(TierDetailTestTags.tile(id)).performTouchInput { doubleClick() }
        composeRule.waitForIdle()
        node(TierDetailTestTags.CARD_PAGE).assertIsDisplayed()
    }

    private fun write(id: Long, text: String) {
        open(id)
        node(TierDetailTestTags.NOTE_WORDS).performClick()
        node(TierDetailTestTags.NOTE_FIELD).performTextInput(text)
    }

    private fun back() {
        androidx.test.espresso.Espresso.pressBack()
        composeRule.waitForIdle()
    }

    private fun keyboard(height: Int) {
        composeRule.runOnUiThread { composeRule.activity.fakeKeyboard(height) }
        composeRule.waitForIdle()
    }

    private fun assertPageOf(title: String) {
        composeRule.waitForIdle()
        // Pages made ready on either side are there too, without a place of their own.
        val shown = composeRule.onAllNodesWithTag(TierDetailTestTags.CARD_PAGE_NAME, useUnmergedTree = true).fetchSemanticsNodes().filter { it.boundsInRoot.width > 0 }
        assertEquals(listOf(title), shown.map { it.config[SemanticsProperties.Text].single().text })
    }

    private fun typed() = node(TierDetailTestTags.NOTE_FIELD).fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    private fun spoken(id: Long) =
        composeRule.onNodeWithTag(TierDetailTestTags.tile(id)).fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription)?.distinct()?.single()

    private fun node(tag: String): SemanticsNodeInteraction = composeRule.onNodeWithTag(tag, useUnmergedTree = true)

    private fun setBoard(own: Boolean = true) = composeRule.setContent { Board(own) }

    @androidx.compose.runtime.Composable
    private fun Board(own: Boolean = true) = CompositionLocalProvider(LocalBoardLayoutMemory provides memory) {
        TierYourLifeTheme {
            TierDetailScreenContent(
                state = TierDetailUiState.Success(list),
                actions = TierDetailActions(
                    onMoveItem = { id, to, at -> moves += Triple(id, to, at) },
                    placesWhenReadOnly = true,
                    words = words.takeIf { own },
                ),
                readOnly = !own,
            )
        }
    }

    private companion object {
        const val TIER_S = 1L
        const val TIER_A = 2L
        const val DUNE = 100L
        const val ARRIVAL = 101L
        const val PLAIN = 102L
        const val STALKER = 103L

        fun board() = TierList(
            id = 1,
            title = "Films",
            tiers = listOf(
                Tier(TIER_S, "S", "#B03A32", "#F1948C", listOf(film(DUNE, "Dune"), film(ARRIVAL, "Arrival").copy(note = CardNote("Call her", 1, 1)))),
                Tier(TIER_A, "A", "#C06A25", "#E9A867", listOf(TierItem(PLAIN, "Solaris", null))),
                Tier(6, "Pool", "#000000", "#000000", listOf(film(STALKER, "Stalker")), isPool = true),
            ),
        )

        fun film(id: Long, name: String) = TierItem(id = id, title = name, imageUrl = "https://img.test/600x900/$id.jpg")
    }
}
