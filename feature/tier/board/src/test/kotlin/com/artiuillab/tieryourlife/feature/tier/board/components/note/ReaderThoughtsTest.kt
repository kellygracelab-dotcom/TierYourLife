package com.artiuillab.tieryourlife.feature.tier.board.components.note

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailActions
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailScreenContent
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.DrawnPictures
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Somebody else's words on their own list: read, never written, and only where there are any. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-normal-long-notround-port-420dpi-keyshidden-nonav")
class ReaderThoughtsTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val pictures = DrawnPictures()
    private val reported = mutableListOf<String>()
    private var retries = 0
    private var thoughts by mutableStateOf<ReaderThoughts?>(null)

    @Before
    fun drawPictures() = pictures.install(composeRule.activity)

    @After
    fun putBack() = pictures.reset()

    private fun of(words: Map<Long, String>?, failed: Boolean = false, own: Boolean = false, cards: Set<Long> = words?.keys ?: setOf(DUNE)) = ReaderThoughts(
        cards = cards, words = words, failed = failed, onRetry = { retries++ },
        onReport = if (own) null else ({ reported += it.title }),
        author = { Text("Olena M.") },
    )

    private fun setBoard(shown: ReaderThoughts) {
        thoughts = shown
        composeRule.setContent {
            TierYourLifeTheme {
                TierDetailScreenContent(
                    state = TierDetailUiState.Success(LIST),
                    actions = TierDetailActions(placesWhenReadOnly = true, readerThoughts = thoughts),
                    readOnly = true,
                )
            }
        }
    }

    @Test
    fun aCardWithWords_opensThem_withNothingToWriteIn() {
        setBoard(of(mapOf(DUNE to "Sand")))
        open(DUNE)
        node(TierDetailTestTags.CARD_PAGE_NAME).assertTextEquals("Dune")
        composeRule.onNodeWithText("Sand").assertIsDisplayed()
        composeRule.onNodeWithText("Olena M.").assertIsDisplayed()
        composeRule.onNodeWithText("Sand").performClick()
        node(TierDetailTestTags.NOTE_FIELD).assertDoesNotExist()
        node(TierDetailTestTags.NOTE_READERS).assertDoesNotExist()
    }

    @Test
    fun onlyACardWithWords_saysSo() {
        setBoard(of(mapOf(DUNE to "Sand")))
        assertTrue(spoken(DUNE).contains("Dune, has text"))
        assertFalse(spoken(ARRIVAL).contains("has text"))
    }

    @Test
    fun aCardWithout_opensAsItDid() {
        setBoard(of(mapOf(DUNE to "Sand")))
        open(ARRIVAL)
        node(TierDetailTestTags.CARD_PAGE).assertDoesNotExist()
    }

    @Test
    fun theWordsCanBeReported_butNotByTheirAuthor() {
        setBoard(of(mapOf(DUNE to "Sand")))
        open(DUNE)
        node(TierDetailTestTags.CARD_PAGE_MORE).performClick()
        node(TierDetailTestTags.CARD_PAGE_REPORT).performClick()
        assertEquals(listOf("Dune"), reported)

        thoughts = of(mapOf(DUNE to "Sand"), own = true)
        node(TierDetailTestTags.CARD_PAGE_MORE).performClick()
        node(TierDetailTestTags.CARD_PAGE_VIEW_PICTURE).assertExists()
        node(TierDetailTestTags.CARD_PAGE_REPORT).assertDoesNotExist()
    }

    @Test
    fun wordsOnTheirWay_orNotComing_sayso() {
        setBoard(of(null))
        open(DUNE)
        node(TierDetailTestTags.NOTE_LOADING).assertExists()

        thoughts = of(null, failed = true)
        composeRule.onNodeWithText("Couldn’t load the text").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()
        assertEquals(1, retries)

        thoughts = of(mapOf(DUNE to "Sand"))
        composeRule.onNodeWithText("Sand").assertIsDisplayed()
    }

    @Test
    fun hiddenBeforeTheyCame_theCardOpensAsAnyOther() {
        setBoard(of(null))
        open(DUNE)
        thoughts = of(mapOf(ARRIVAL to "Call her"))
        composeRule.waitForIdle()
        node(TierDetailTestTags.CARD_PAGE).assertDoesNotExist()
    }

    @Test
    fun hiddenWhileRead_theyStayUntilThePageIsLeft() {
        setBoard(of(mapOf(DUNE to "Sand")))
        open(DUNE)
        thoughts = of(mapOf(ARRIVAL to "Call her"))
        composeRule.onNodeWithText("Sand").assertIsDisplayed()
    }

    private fun open(id: Long) {
        node(TierDetailTestTags.tile(id)).performTouchInput { doubleClick() }
        composeRule.waitForIdle()
    }

    private fun spoken(id: Long) =
        composeRule.onNodeWithTag(TierDetailTestTags.tile(id)).fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString()

    private fun node(tag: String) = composeRule.onNodeWithTag(tag, useUnmergedTree = true)

    private companion object {
        const val DUNE = 1L
        const val ARRIVAL = 2L

        fun film(id: Long, name: String) = TierItem(id, name, "https://img.test/600x900/$id.jpg")
        val LIST = TierList(1, "Films", listOf(Tier(1, "S", "#B03A32", "#F1948C", listOf(film(DUNE, "Dune"), film(ARRIVAL, "Arrival")))))
    }
}
