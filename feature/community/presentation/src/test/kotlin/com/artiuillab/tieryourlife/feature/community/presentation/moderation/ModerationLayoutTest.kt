package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.LocalShortWindow
import com.artiuillab.tieryourlife.core.theme.layout.LocalWindowShape
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.core.theme.ui.PushAskTestTags
import com.artiuillab.tieryourlife.core.theme.ui.WAITING_BADGE
import com.artiuillab.tieryourlife.feature.community.domain.model.AdminCounts
import com.artiuillab.tieryourlife.feature.community.domain.model.AdultTopic
import com.artiuillab.tieryourlife.feature.community.domain.model.BanLength
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.presentation.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Admin as Claude Design laid it out on 11.12: the panes listed, one open at a time on a phone, side by side from 600dp. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ModerationLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private var refreshed = 0
    private var turnedOn = 0
    private var putOff = 0

    private fun setScreen(
        counts: AdminCounts? = null,
        moderators: ModeratorsUiState = ModeratorsUiState.Unavailable,
        approvals: ListApprovalState = ListApprovalState.Ready(emptyList()),
        onApprove: (String) -> Unit = {},
        onApproveOffHome: (String) -> Unit = {},
        onRemove: (String, BanLength?) -> Unit = { _, _ -> },
        onOpenList: (String) -> Unit = {},
        startPane: AdminPane? = null,
        ask: Boolean = false,
    ) {
        composeRule.setContent {
            val window = LocalWindowInfo.current.containerSize
            val (width, height) = with(LocalDensity.current) { window.width.toDp() to window.height.toDp() }
            TierYourLifeTheme {
                CompositionLocalProvider(
                    LocalWindowShape provides WindowShape.of(width, height),
                    LocalShortWindow provides WindowShape.isShort(height),
                ) {
                    ModerationScreenContent(
                        state = ModerationUiState.Ready(manyReports),
                        onBack = {},
                        counts = counts,
                        onRetry = { refreshed++ },
                        moderators = moderators,
                        approvals = approvals,
                        onApproveList = onApprove,
                        onApproveListOffHome = onApproveOffHome,
                        onRemoveList = onRemove,
                        onOpenList = onOpenList,
                        startPane = startPane,
                        askToNotify = ask,
                        onTurnOnNotifications = { turnedOn++ },
                        onNotNow = { putOff++ },
                    )
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "en-w411dp-h891dp-xhdpi")
    fun narrow_listsThePanes_opensOneOverTheWholeScreen_andBackReturnsToTheList() {
        setScreen()
        composeRule.onNodeWithTag(ModerationTestTags.PANE_LIST).assertIsDisplayed()
        composeRule.onNodeWithTag(ModerationTestTags.pane(AdminPane.Approvals)).assertDoesNotExist()

        composeRule.onNodeWithTag(ModerationTestTags.paneRow(AdminPane.Reports)).performClick()

        composeRule.onNodeWithTag(ModerationTestTags.pane(AdminPane.Reports)).assertIsDisplayed()
        composeRule.onNodeWithTag(ModerationTestTags.PANE_LIST).assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.admin_pane_reports)).assertIsDisplayed()

        Espresso.pressBack()

        composeRule.onNodeWithTag(ModerationTestTags.PANE_LIST).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-w900dp-h700dp-xhdpi")
    fun wide_listsThePanesBesideAwaitingApproval_andATapOpensAnother() {
        setScreen()
        composeRule.onNodeWithTag(ModerationTestTags.PANE_LIST).assertIsDisplayed()
        composeRule.onNodeWithTag(ModerationTestTags.pane(AdminPane.Approvals)).assertIsDisplayed()

        composeRule.onNodeWithTag(ModerationTestTags.paneRow(AdminPane.Reports)).performClick()

        composeRule.onNodeWithTag(ModerationTestTags.pane(AdminPane.Reports)).assertIsDisplayed()
        composeRule.onNodeWithTag(ModerationTestTags.PANE_LIST).assertIsDisplayed()
    }

    // From 600dp, not only on a tablet: a phone held sideways has the room too.
    @Test
    @Config(qualifiers = "en-w720dp-h400dp-land-xhdpi")
    fun shortAndWide_isTwoPanesToo() {
        setScreen()
        composeRule.onNodeWithTag(ModerationTestTags.PANE_LIST).assertIsDisplayed()
        composeRule.onNodeWithTag(ModerationTestTags.pane(AdminPane.Approvals)).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-w411dp-h891dp-xhdpi")
    fun eachQueueSaysHowManyWait_andAnEmptyOneSaysNothing() {
        setScreen(counts = AdminCounts(reports = 2, subjectReports = 1, awaitingApproval = 4, updatesAwaiting = 1))

        fun badgeOn(pane: AdminPane) = composeRule.onNode(
            hasTestTag(WAITING_BADGE) and hasAnyAncestor(hasTestTag(ModerationTestTags.paneRow(pane))),
            useUnmergedTree = true,
        )
        badgeOn(AdminPane.Approvals).assertIsDisplayed()
        badgeOn(AdminPane.Updates).assertIsDisplayed()
        badgeOn(AdminPane.Reports).assertIsDisplayed()
        badgeOn(AdminPane.Proposals).assertDoesNotExist()
        // Reports and reported subjects are one queue here, as on the website; TalkBack hears it in words.
        composeRule.onNodeWithTag(ModerationTestTags.paneRow(AdminPane.Reports))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "3 waiting"))
    }

    @Test
    @Config(qualifiers = "en-w411dp-h891dp-xhdpi")
    fun moderators_isTheOwnersAlone() {
        setScreen()
        composeRule.onNodeWithTag(ModerationTestTags.paneRow(AdminPane.Moderators)).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-w411dp-h891dp-xhdpi")
    fun theOwner_seesModerators() {
        setScreen(moderators = ModeratorsUiState.Ready(emptyList()))
        composeRule.onNodeWithTag(ModerationTestTags.paneRow(AdminPane.Moderators)).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-w411dp-h891dp-xhdpi")
    fun theBarSaysHowManyAreOpen_andItsOverflowAsksAgain() {
        setScreen()
        composeRule.onNodeWithTag(ModerationTestTags.paneRow(AdminPane.Reports)).performClick()
        val open = context.resources.getQuantityString(R.plurals.moderation_open_count, manyReports.size, manyReports.size)
        composeRule.onNodeWithText(open).assertIsDisplayed()
        composeRule.onNodeWithTag(ModerationTestTags.MORE).performClick()
        composeRule.onNodeWithTag(ModerationTestTags.REFRESH).performClick()

        composeRule.runOnIdle { assertEquals(1, refreshed) }
    }

    @Test
    @Config(qualifiers = "en-w320dp-h640dp-xhdpi")
    fun fullModerationOpensTheRoleCheckedSiteFromThePhone() {
        val opened = mutableListOf<String>()
        val browser = object : androidx.compose.ui.platform.UriHandler {
            override fun openUri(uri: String) {
                opened += uri
            }
        }
        composeRule.setContent {
            TierYourLifeTheme {
                CompositionLocalProvider(androidx.compose.ui.platform.LocalUriHandler provides browser) {
                    ModerationScreenContent(state = ModerationUiState.Ready(emptyList()), onBack = {})
                }
            }
        }
        composeRule.onNodeWithTag(ModerationTestTags.MORE).performClick()
        composeRule.onNodeWithText("Open full moderation site").performClick()
        composeRule.runOnIdle { assertEquals(listOf("https://tieryourlife.com/admin"), opened) }
    }

    @Test
    @Config(qualifiers = "en-w320dp-h640dp-xhdpi")
    fun narrowPhoneCanOpenAnAwaitingListAndApproveIt() {
        val approvals = mutableStateOf<ListApprovalState>(ListApprovalState.Ready(listOf(waitingList)))
        val approved = mutableListOf<String>()
        var opened: String? = null
        composeRule.setContent {
            TierYourLifeTheme {
                ModerationScreenContent(
                    state = ModerationUiState.Ready(emptyList()),
                    onBack = {},
                    approvals = approvals.value,
                    onOpenList = { opened = it },
                    onApproveList = {
                        approved += it
                        approvals.value = ListApprovalState.Ready(emptyList())
                    },
                )
            }
        }
        composeRule.onNodeWithTag(ModerationTestTags.paneRow(AdminPane.Approvals)).performClick()
        composeRule.onNodeWithText("Fixture board").performClick()
        composeRule.runOnIdle { assertEquals(waitingList.id, opened) }
        composeRule.onNodeWithTag(ModerationTestTags.approve(waitingList.id)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.approvals_empty)).assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(listOf(waitingList.id), approved) }
    }

    // Remove asks what Take it down asks on a report: the ban first, as on the website.
    @Test
    @Config(qualifiers = "en-w411dp-h891dp-xhdpi")
    fun removingAWaitingList_asksForTheBan_thenSendsIt() {
        val removed = mutableListOf<Pair<String, BanLength?>>()
        setScreen(approvals = ListApprovalState.Ready(listOf(waitingList)), onRemove = { id, ban -> removed += id to ban })
        composeRule.onNodeWithTag(ModerationTestTags.paneRow(AdminPane.Approvals)).performClick()

        composeRule.onNodeWithTag(ModerationTestTags.remove(waitingList.id)).performClick()
        composeRule.onNodeWithTag(ModerationTestTags.BAN_NONE).performClick()
        composeRule.onNodeWithTag(ModerationTestTags.TAKE_DOWN_CONFIRM).performClick()

        composeRule.runOnIdle { assertEquals(listOf(waitingList.id to null), removed) }
    }

    // Designer's BRIEF v2, 17.12: a second way to approve, and the server's hint beside the title.
    @Test
    @Config(qualifiers = "en-w360dp-h740dp-xhdpi")
    fun aWaitingList_saysWhatTheServerFound_andCanBeApprovedOffTheHomePage() {
        val offHome = mutableListOf<String>()
        val hinted = waitingList.copy(adultTopic = AdultTopic.Alcohol)
        setScreen(approvals = ListApprovalState.Ready(listOf(hinted, waitingList.copy(id = "plain"))), onApproveOffHome = { offHome += it })
        composeRule.onNodeWithTag(ModerationTestTags.paneRow(AdminPane.Approvals)).performClick()

        composeRule.onNodeWithTag(ApprovalTestTags.hint(hinted.id), useUnmergedTree = true).assertTextEquals("Alcohol?")
        composeRule.onNodeWithTag(ApprovalTestTags.hint("plain"), useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag(ApprovalTestTags.approveOffHome(hinted.id)).assertIsDisplayed().performClick()

        composeRule.runOnIdle { assertEquals(listOf(hinted.id), offHome) }
    }

    private val waitingList = PublishedListSummary("pending", "Fixture board", "reader", "Reader", category = "other", itemCount = 2, updatedAtMillis = 1)
    private val manyReports = (1..8).map { n -> previewReports[n % previewReports.size].copy(listId = "$n", listTitle = "Reported list $n") }

    @Test
    @Config(qualifiers = "en-w411dp-h891dp-xhdpi")
    fun theOwnersCardOverThePanes_turnsOnOrIsPutOff() {
        setScreen(ask = true)
        composeRule.onNodeWithText(context.getString(R.string.admin_notify_title)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.admin_notify_text)).assertIsDisplayed()
        composeRule.onNodeWithTag(PushAskTestTags.TURN_ON).performClick()
        composeRule.onNodeWithTag(PushAskTestTags.NOT_NOW).performClick()
        assertEquals(1, turnedOn)
        assertEquals(1, putOff)
    }

    @Test
    @Config(qualifiers = "en-w411dp-h891dp-xhdpi")
    fun withoutTheAsk_thereIsNoCard() {
        setScreen()
        composeRule.onNodeWithTag(PushAskTestTags.CARD).assertDoesNotExist()
    }

    // «Waiting for you» names the queue as the server does; the phone opens that pane.
    @Test
    @Config(qualifiers = "en-w411dp-h891dp-xhdpi")
    fun aTappedSummaryOpensTheQueueItNamed() {
        setScreen(startPane = AdminPane.named("reports"))
        composeRule.onNodeWithTag(ModerationTestTags.pane(AdminPane.Reports)).assertIsDisplayed()
        assertEquals(AdminPane.Approvals, AdminPane.named("approval"))
        assertEquals(AdminPane.Proposals, AdminPane.named("proposals"))
        assertEquals(AdminPane.Updates, AdminPane.named("updates"))
        assertEquals(null, AdminPane.named("lists"))
    }
}
