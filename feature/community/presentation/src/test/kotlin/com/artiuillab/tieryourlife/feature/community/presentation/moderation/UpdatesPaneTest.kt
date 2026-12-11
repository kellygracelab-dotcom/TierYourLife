package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.community.domain.model.HeldUpdate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-xhdpi")
class UpdatesPaneTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val approved = mutableListOf<String>()
    private val refused = mutableListOf<Pair<String, String>>()
    private val again = mutableListOf<String>()
    private val compared = mutableListOf<String>()
    private val opened = mutableListOf<String>()

    private fun setPane(state: UpdatesState = UpdatesState.Ready(previewUpdates())) {
        composeRule.setContent {
            TierYourLifeTheme {
                UpdatesPane(
                    queue = UpdatesQueue.None.copy(
                        state = state,
                        onApprove = { approved += it.id },
                        onRefuse = { update: HeldUpdate, reason: String -> refused += update.id to reason },
                        onAgain = { again += it.id },
                        onCompare = { compared += it },
                    ),
                    onOpenList = { opened += it },
                )
            }
        }
    }

    @Test
    fun approve_sendsThatUpdate() {
        setPane()
        composeRule.onNodeWithTag(UpdatesTestTags.approve("u1")).performClick()
        assertEquals(listOf("u1"), approved)
    }

    @Test
    fun refuse_asksWhy_andSendsOnlyAReason() {
        setPane()
        composeRule.onNodeWithTag(UpdatesTestTags.refuse("u1")).performClick()
        composeRule.onNodeWithTag(UpdatesTestTags.send("u1")).assertIsNotEnabled()
        composeRule.onNodeWithTag(UpdatesTestTags.reason("u1")).performTextInput("A card's words")
        composeRule.onNodeWithTag(UpdatesTestTags.send("u1")).assertIsEnabled().performClick()

        assertEquals(listOf("u1" to "A card's words"), refused)
        // The buttons are back once it is sent.
        composeRule.onNodeWithTag(UpdatesTestTags.approve("u1")).assertExists()
    }

    @Test
    fun anEdgePicture_isHiddenUntilTapped() {
        setPane()
        val edge = composeRule.onNodeWithTag(UpdatesTestTags.edge("c4"))
        edge.assertIsOff()
        edge.performClick()
        edge.assertIsOn()
    }

    @Test
    fun compareCards_asksForBothVersions() {
        setPane()
        composeRule.onNodeWithTag(UpdatesTestTags.compare("u1")).performClick()
        assertEquals(listOf("u1"), compared)
        composeRule.onNodeWithText("Hide cards").assertExists()
    }

    @Test
    fun aDecisionThatDidNotGoThrough_isTriedAgainFromItsCard() {
        setPane(UpdatesState.Ready(previewUpdates(), failed = FailedDecision("u2", "Words")))
        composeRule.onNodeWithTag(UpdatesTestTags.AGAIN).performScrollTo().performClick()
        assertEquals(listOf("u2"), again)
    }

    @Test
    fun anAnonymousList_namesWhoPublishedIt() {
        setPane()
        composeRule.onNodeWithText("by Anonymous (Taras)").performScrollTo()
    }

    @Test
    fun nothingWaiting_saysSo() {
        setPane(UpdatesState.Ready(emptyList()))
        composeRule.onNodeWithText("No updates waiting").assertExists()
    }
}
