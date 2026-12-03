package com.artiuillab.tieryourlife.feature.community.presentation.components

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Codex AU16: "reported" is said only once the server took the report; until then it is on its way, and a refusal says nothing of the kind. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en")
class ReportReceiptTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun aReceiptIsSentOnlyWhenTheServerTookIt() {
        val receipt = mutableStateOf<ReportReceipt<String>?>(null)
        var answer: OnFiled = {}

        receipt.file("l1") { answer = it }
        val waiting = receipt.value
        answer(true)

        assertEquals("l1", waiting?.about)
        assertTrue(waiting?.sent == true)
    }

    @Test
    fun aRefusedReport_leavesNoReceipt_butALaterOneStays() {
        val receipt = mutableStateOf<ReportReceipt<String>?>(null)
        var first: OnFiled = {}

        receipt.file("l1") { first = it }
        val waiting = receipt.value
        first(false)
        assertNull(receipt.value)
        assertFalse(waiting?.sent == true)

        receipt.file("l2") {}
        first(false)
        assertEquals("l2", receipt.value?.about)
    }

    @Test
    fun theDialogSaysSending_thenReported() {
        val sent = mutableStateOf(false)
        composeRule.setContent {
            TierYourLifeTheme {
                ReportSentDialog(authorName = "Kyle", onDismiss = {}, onHideAuthor = {}, sent = sent.value)
            }
        }

        composeRule.onNodeWithTag(CommunityTestTags.REPORT_SENDING).assertExists()
        composeRule.onNodeWithText("Reported, and hidden for you").assertDoesNotExist()
        composeRule.onNodeWithText("Also hide everything from Kyle").assertDoesNotExist()

        sent.value = true

        composeRule.onNodeWithTag(CommunityTestTags.REPORT_SENDING).assertDoesNotExist()
        composeRule.onNodeWithText("Reported, and hidden for you").assertExists()
        composeRule.onNodeWithText("Also hide everything from Kyle").assertExists()
    }
}
