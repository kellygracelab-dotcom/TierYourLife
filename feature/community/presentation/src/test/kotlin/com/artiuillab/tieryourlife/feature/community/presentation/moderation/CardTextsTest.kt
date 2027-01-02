package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.community.domain.model.StaffCardText
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** «Card texts» in staff's queues: read before a list is let out (Designer, 02.01.2027). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-xhdpi")
class CardTextsTest {

    @get:Rule(order = 0)
    val main = MainDispatcherRule()

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    private val asked = mutableListOf<String>()

    private fun block(state: CardTextsState, count: Int? = 7) = composeRule.setContent {
        TierYourLifeTheme {
            androidx.compose.foundation.layout.Column(Modifier.verticalScroll(rememberScrollState())) {
                CardTextsBlock(state, count, onRetry = { asked += "again" })
            }
        }
    }

    private fun reports(texts: CardTextsQueue, noteCards: Int = 2) = composeRule.setContent {
        TierYourLifeTheme {
            ModerationScreenContent(
                state = ModerationUiState.Ready(listOf(previewReports.first().copy(noteCards = noteCards))),
                onBack = {},
                startPane = AdminPane.Reports,
                cardTexts = texts,
            )
        }
    }

    @Test
    fun aCorrectedText_standsBesideTheEarlierOne() {
        block(CardTextsState.Ready(listOf(text(1, "Loud", was = "Quiet"))))
        listOf("Card texts · 1", "Before", "Quiet", "After", "Loud").forEach { composeRule.onNodeWithText(it).assertExists() }
    }

    @Test
    fun fiveAreShown_andTheRestOnATap() {
        block(CardTextsState.Ready((1..7).map { text(it, "Text number $it") }))
        composeRule.onNodeWithText("Card texts · 7").assertExists()
        composeRule.onNodeWithText("Text number 6").assertDoesNotExist()

        composeRule.onNodeWithText("Show 2 more").performScrollTo().performClick()

        composeRule.onNodeWithText("Text number 7").assertExists()
    }

    @Test
    fun aLongText_isCut_andOpensWhole() {
        block(CardTextsState.Ready(listOf(text(1, "A long thought about one film. ".repeat(30).trim()))))
        composeRule.onNodeWithTag(CardTextsTestTags.WHOLE).performScrollTo().performClick()
        composeRule.onNodeWithTag(CardTextsTestTags.WHOLE).assertDoesNotExist()
    }

    @Test
    fun whileTheyCome_theTitleSaysHowMany_onlyIfItIsKnown() {
        block(CardTextsState.Loading, count = null)
        composeRule.onNodeWithText("Card texts").assertExists()
    }

    @Test
    fun notLoaded_saysSo_andTriesAgain() {
        block(CardTextsState.Failed)
        composeRule.onNodeWithText("Couldn’t load the text").assertExists()
        composeRule.onNodeWithTag(CardTextsTestTags.AGAIN).performClick()
        assertEquals(listOf("again"), asked)
    }

    @Test
    fun aReportedList_isNotKeptBeforeItsTextsAreRead_butCanBeTakenDown() {
        reports(CardTextsQueue(onRead = { asked += it }))
        composeRule.waitForIdle()

        assertEquals(listOf("1"), asked)
        composeRule.onNodeWithTag(ModerationTestTags.dismiss("1")).performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag(ModerationTestTags.takeDown("1")).performScrollTo().assertIsEnabled()
    }

    @Test
    fun aReportedList_whoseTextsAreHere_isDecided() {
        reports(CardTextsQueue(mapOf("1" to CardTextsState.Ready(listOf(text(1, "Loud"))))))
        composeRule.onNodeWithText("Loud").performScrollTo().assertExists()
        composeRule.onNodeWithTag(ModerationTestTags.dismiss("1")).performScrollTo().assertIsEnabled()
    }

    @Test
    fun aListWithoutTexts_asksForNone() {
        reports(CardTextsQueue(onRead = { asked += it }), noteCards = 0)
        composeRule.onNodeWithTag(CardTextsTestTags.BLOCK).assertDoesNotExist()
        composeRule.onNodeWithTag(ModerationTestTags.dismiss("1")).performScrollTo().assertIsEnabled()
        assertTrue(asked.isEmpty())
    }

    @Test
    fun theTexts_areReadOnce_andAgainAfterAFailureOrANewQueue() {
        var answer: Result<List<StaffCardText>> = Result.failure(IllegalStateException("offline"))
        val viewModel = CardTextsViewModel { id ->
            asked += id
            answer
        }
        viewModel.read("p")
        composeRule.waitUntil { viewModel.state.value["p"] == CardTextsState.Failed }

        answer = Result.success(listOf(text(1, "Loud")))
        viewModel.read("p")
        composeRule.waitUntil { viewModel.state.value["p"] is CardTextsState.Ready }
        viewModel.read("p")
        assertEquals(2, asked.size)

        viewModel.forget()
        assertNull(viewModel.state.value["p"])
    }

    private fun text(at: Int, words: String, was: String? = null) =
        StaffCardText(TierItem(at.toLong(), "Film $at", null), Tier(1, "S", "#B03A32", "#F1948C", emptyList()), words, was)
}
