package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.BarredScreen
import com.artiuillab.tieryourlife.core.theme.layout.CenteredContent
import com.artiuillab.tieryourlife.core.theme.layout.ColumnAlignedTopBar
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.layout.currentWindowShape
import com.artiuillab.tieryourlife.core.theme.layout.systemBarsContentPadding
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.core.theme.preview.TierYourLifeDevicePreviews
import com.artiuillab.tieryourlife.core.theme.ui.ActionFailedSnackbar
import com.artiuillab.tieryourlife.core.theme.ui.BackIcon
import com.artiuillab.tieryourlife.core.theme.ui.FlagIcon
import com.artiuillab.tieryourlife.core.theme.ui.MoreIcon
import com.artiuillab.tieryourlife.core.theme.ui.OnResumeEffect
import com.artiuillab.tieryourlife.core.theme.ui.PushAsk
import com.artiuillab.tieryourlife.core.theme.ui.PushAskCard
import com.artiuillab.tieryourlife.core.theme.ui.VisibilityIcon
import com.artiuillab.tieryourlife.core.theme.ui.openNotificationSettings
import com.artiuillab.tieryourlife.core.theme.ui.rememberTurnOnNotifications
import com.artiuillab.tieryourlife.feature.community.domain.model.AdminCounts
import com.artiuillab.tieryourlife.feature.community.domain.model.BanLength
import com.artiuillab.tieryourlife.feature.community.domain.model.ModerationReport
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportReason
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.components.AuthorFace
import com.artiuillab.tieryourlife.feature.community.presentation.components.reportAuthorName
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.community.CommunityPane
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.components.AdminPaneList
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.components.ModeratorsPane
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.components.TakeDownSheet
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.components.TopicQueue
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.components.stateItem
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.components.titleRes
import com.artiuillab.tieryourlife.feature.push.domain.PushChannel
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.CategorySheet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

@Composable
fun ModerationScreen(
    onBack: () -> Unit,
    onOpenList: (String) -> Unit,
    viewModel: ModerationViewModel = hiltViewModel(),
    queues: TopicQueueViewModel = hiltViewModel(),
    approvalQueue: ListApprovalsViewModel = hiltViewModel(),
    heldUpdates: UpdatesViewModel = hiltViewModel(),
    waiting: AdminCountsViewModel = hiltViewModel(),
    startPane: AdminPane? = null,
    ask: AdminAskViewModel = hiltViewModel(),
    cardTexts: CardTextsViewModel = hiltViewModel(),
) {
    val texts by cardTexts.state.collectAsStateWithLifecycle()
    val asking by ask.asking.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val turnOn = rememberTurnOnNotifications(onDone = ask::recheck)
    OnResumeEffect(onResume = ask::recheck)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val topics by queues.topics.collectAsStateWithLifecycle()
    val approvals by approvalQueue.state.collectAsStateWithLifecycle()
    val moderators by queues.moderators.collectAsStateWithLifecycle()
    val counts by waiting.counts.collectAsStateWithLifecycle()
    val updatesState by heldUpdates.state.collectAsStateWithLifecycle()
    val compared by heldUpdates.compared.collectAsStateWithLifecycle()
    // Opening Admin and coming back to it: the numbers beside the queues are the server's now.
    OnResumeEffect(onResume = waiting::refresh)
    ModerationScreenContent(
        state = state,
        counts = counts,
        startPane = startPane,
        askToNotify = asking,
        onTurnOnNotifications = {
            if (ask.turnOn()) {
                // Only the system can let it through now: its own dialog, or its page for this channel.
                if (ask.blockedHere()) context.openNotificationSettings(PushChannel.Admin.id) else turnOn()
            }
        },
        onNotNow = ask::notNow,
        onBack = onBack,
        onTakeDown = viewModel::takeDown,
        onUndoTakeDown = viewModel::undoTakeDown,
        onConfirmTakeDown = viewModel::confirmTakeDown,
        onDismiss = viewModel::dismiss,
        onMove = viewModel::move,
        onRetry = {
            cardTexts.forget()
            viewModel.load()
        },
        onOpenList = onOpenList,
        topics = topics,
        approvals = approvals,
        onApproveList = approvalQueue::approve,
        onApproveListOffHome = approvalQueue::approveOffHome,
        onRemoveList = approvalQueue::takeDown,
        onRetryApprovals = approvalQueue::load,
        onRefreshApprovals = {
            cardTexts.forget()
            approvalQueue.refresh()
        },
        cardTexts = CardTextsQueue(texts, cardTexts::read),
        approvalNews = approvalQueue.news,
        updates = UpdatesQueue(
            state = updatesState,
            compared = compared,
            news = heldUpdates.news,
            onApprove = heldUpdates::approve,
            onRefuse = heldUpdates::refuse,
            onAgain = heldUpdates::again,
            onCompare = heldUpdates::compare,
            onRetry = heldUpdates::load,
        ),
        onApproveTopic = queues::approveTopic,
        onRenameTopic = queues::renameTopic,
        onMergeTopic = queues::mergeTopic,
        onRejectTopic = queues::rejectTopic,
        onFindMergeTargets = queues::findMergeTargets,
        onRetryTopics = queues::loadTopics,
        onRetryModerators = queues::loadModerators,
        moderators = moderators,
        onAppointModerator = queues::appointModerator,
        onRemoveModerator = queues::removeModerator,
        userMessages = queues.userMessages,
        failures = viewModel.failed,
        community = { owner, refresh -> CommunityPane(owner, refresh, onOpenList) },
    )
}

/**
 * Admin, as on the website: its panes in its order. A narrow window lists
 * them and opens one at a time over the whole screen; from 600dp the list
 * stands at the side and Awaiting approval is open beside it (Claude Design, 11.12).
 */
@Composable
fun ModerationScreenContent(
    state: ModerationUiState,
    onBack: () -> Unit,
    counts: AdminCounts? = null,
    /** Which pane is open to begin with; none on a narrow window, where the list comes first. */
    startPane: AdminPane? = null,
    /** The owner's card over the panes, while «Waiting for you» cannot reach this phone. */
    askToNotify: Boolean = false,
    onTurnOnNotifications: () -> Unit = {},
    onNotNow: () -> Unit = {},
    onTakeDown: (String, BanLength?) -> Unit = { _, _ -> },
    onUndoTakeDown: () -> Unit = {},
    onConfirmTakeDown: () -> Unit = {},
    onDismiss: (String) -> Unit = {},
    onMove: (String, String) -> Unit = { _, _ -> },
    onRetry: () -> Unit = {},
    onOpenList: (String) -> Unit = {},
    topics: TopicQueueUiState = TopicQueueUiState.Loading,
    approvals: ListApprovalState = ListApprovalState.Loading,
    onApproveList: (String) -> Unit = {},
    onApproveListOffHome: (String) -> Unit = {},
    onRemoveList: (String, BanLength?) -> Unit = { _, _ -> },
    onRetryApprovals: () -> Unit = {},
    /** Awaiting approval asked again with its lists kept up: on opening it and on a pull. */
    onRefreshApprovals: () -> Unit = onRetryApprovals,
    approvalNews: Flow<Int> = emptyFlow(),
    updates: UpdatesQueue = UpdatesQueue.None,
    cardTexts: CardTextsQueue = CardTextsQueue(),
    onApproveTopic: (String, String) -> Unit = { _, _ -> },
    onRenameTopic: (String, String) -> Unit = { _, _ -> },
    onMergeTopic: (String, String) -> Unit = { _, _ -> },
    onRejectTopic: (String) -> Unit = {},
    onFindMergeTargets: (String) -> Unit = {},
    onRetryTopics: () -> Unit = {},
    onRetryModerators: () -> Unit = {},
    moderators: ModeratorsUiState = ModeratorsUiState.Unavailable,
    onAppointModerator: (String, String) -> Unit = { _, _ -> },
    onRemoveModerator: (String) -> Unit = {},
    userMessages: Flow<UserMessage> = emptyFlow(),
    failures: Flow<ModerationFailure> = emptyFlow(),
    /** The Community pane, given whether this is the owner and how many times the bar refreshed it. */
    community: @Composable (owner: Boolean, refresh: Int) -> Unit = { _, _ -> },
) {
    // Session-scoped: a queue that remembers which covers you uncovered leaks.
    var coversShown by rememberSaveable { mutableStateOf(true) }
    var open by rememberSaveable { mutableStateOf(startPane) }
    var takingDown by remember { mutableStateOf<ModerationReport?>(null) }
    var removingList by remember { mutableStateOf<PublishedListSummary?>(null) }
    var communityRefresh by remember { mutableIntStateOf(0) }

    val snackbar = remember { SnackbarHostState() }
    val pending = (state as? ModerationUiState.Ready)?.pendingTakeDown
    val takenDownMessage = stringResource(R.string.moderation_taken_down)
    val undoLabel = stringResource(R.string.moderation_undo)
    // Nothing is sent until the snackbar goes. Leaving first sends nothing, and
    // the report is still in the queue next time: the safe way to be wrong.
    LaunchedEffect(pending) {
        if (pending == null) return@LaunchedEffect
        val result = snackbar.showSnackbar(takenDownMessage, actionLabel = undoLabel, duration = SnackbarDuration.Short)
        if (result == SnackbarResult.ActionPerformed) onUndoTakeDown() else onConfirmTakeDown()
    }
    val resources = LocalResources.current
    LaunchedEffect(failures) {
        failures.collect { failure ->
            snackbar.showSnackbar(resources.getString(failure.message()), duration = SnackbarDuration.Long)
        }
    }
    LaunchedEffect(approvalNews) {
        approvalNews.collect { said -> snackbar.showSnackbar(resources.getString(said)) }
    }
    LaunchedEffect(updates.news) {
        updates.news.collect { said -> snackbar.showSnackbar(resources.getString(said)) }
    }

    // The owner is known once the moderators answered; until then the panes are a moderator's.
    val owner = moderators is ModeratorsUiState.Ready
    val panes = AdminPane.entries.filter { !it.ownerOnly || owner }
    val twoPanes = currentWindowShape.hasRail
    val shown = open?.takeIf { it in panes } ?: AdminPane.Approvals.takeIf { twoPanes }
    RefreshOnOpen(shown, onRefreshApprovals)
    // Back closes the pane first, to the list it was opened from.
    BackHandler(enabled = !twoPanes && shown != null) { open = null }

    val queue = Queues(
        reports = state,
        approvals = approvals,
        approve = onApproveList,
        approveOffHome = onApproveListOffHome,
        remove = { removingList = it },
        retryApprovals = onRetryApprovals,
        refreshApprovals = onRefreshApprovals,
        updates = updates,
        cardTexts = cardTexts,
        topics = topics,
        moderators = moderators,
        coversShown = coversShown,
        onToggleCovers = { coversShown = !coversShown },
        community = { community(owner, communityRefresh) },
        refreshCommunity = { communityRefresh++ },
    )
    val reportActions = ReportActions(
        onTakeDown = { takingDown = it },
        onDismiss = onDismiss,
        onMove = onMove,
        onRetry = onRetry,
    )
    val topicActions = TopicActions(
        onApprove = onApproveTopic,
        onRename = onRenameTopic,
        onMerge = onMergeTopic,
        onReject = onRejectTopic,
        onFindMergeTargets = onFindMergeTargets,
        onRetry = onRetryTopics,
        onAppointModerator = onAppointModerator,
        onRemoveModerator = onRemoveModerator,
        onRetryModerators = onRetryModerators,
    )
    Box(Modifier.fillMaxSize()) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            BarredScreen(
                bar = {
                    AdminBar(
                        queues = queue,
                        // A pane over the whole window is named by its pane and goes back to the list.
                        title = shown?.takeIf { !twoPanes }?.let { stringResource(it.titleRes) } ?: stringResource(R.string.moderation_title),
                        shown = shown,
                        onBack = if (!twoPanes && shown != null) ({ open = null }) else onBack,
                        onRefresh = shown?.let { pane -> { pane.refresh(queue, reportActions, topicActions) } },
                        contentMax = if (twoPanes) Dp.Infinity else ContentWidth.Reading,
                    )
                },
                modifier = Modifier.testTag(ModerationTestTags.SCREEN),
            ) {
                AdminLayout(twoPanes, panes, counts, shown, notifyAsk(askToNotify, onTurnOnNotifications, onNotNow), onOpen = { open = it }) { pane ->
                    PaneBody(pane, queue, reportActions, topicActions, onOpenList)
                }
            }
        }
        // Over the queue, not under it, and clear of the navigation bar.
        ActionFailedSnackbar(userMessages, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }

    takingDown?.let { report ->
        TakeDownSheet(
            authorName = report.authorName,
            anonymous = report.anonymous,
            busy = (state as? ModerationUiState.Ready)?.settling != null,
            onTakeDown = { ban ->
                takingDown = null
                onTakeDown(report.listId, ban)
            },
            onDismiss = { takingDown = null },
        )
    }
    // Remove on Awaiting approval asks the same as Take it down on a report, as on the website.
    removingList?.let { list ->
        TakeDownSheet(
            authorName = list.authorName,
            anonymous = list.anonymous,
            busy = (approvals as? ListApprovalState.Ready)?.busy != null,
            onTakeDown = { ban ->
                removingList = null
                onRemoveList(list.id, ban)
            },
            onDismiss = { removingList = null },
        )
    }
}

/** From 600dp the list stays at the side of the open pane; narrower, one or the other fills the window. */
@Composable
private fun AdminLayout(
    twoPanes: Boolean,
    panes: List<AdminPane>,
    counts: AdminCounts?,
    shown: AdminPane?,
    header: (@Composable () -> Unit)?,
    onOpen: (AdminPane) -> Unit,
    pane: @Composable (AdminPane) -> Unit,
) {
    if (twoPanes) {
        Row(Modifier.fillMaxSize()) {
            AdminPaneList(panes, counts, selected = shown, onOpen = onOpen, modifier = Modifier.width(PANE_LIST_WIDTH).fillMaxHeight(), header = header)
            VerticalDivider()
            Box(Modifier.weight(1f).fillMaxHeight()) {
                CenteredContent(max = ContentWidth.Reading, modifier = Modifier.fillMaxSize()) { shown?.let { pane(it) } }
            }
        }
    } else {
        CenteredContent(max = ContentWidth.Reading, modifier = Modifier.fillMaxSize()) {
            if (shown == null) AdminPaneList(panes, counts, selected = null, onOpen = onOpen, modifier = Modifier.fillMaxSize(), header = header) else pane(shown)
        }
    }
}

private fun notifyAsk(asking: Boolean, onTurnOn: () -> Unit, onNotNow: () -> Unit): (@Composable () -> Unit)? =
    if (asking) {
        { NotifyAsk(onTurnOn = onTurnOn, onNotNow = onNotNow) }
    } else {
        null
    }

/**
 * «Know when lists wait for you», over the panes: the owner's, until it is on or put off.
 * Designer 13.12 (65): the same card as after a publish and on a game's result.
 */
@Composable
private fun NotifyAsk(onTurnOn: () -> Unit, onNotNow: () -> Unit) {
    PushAskCard(
        title = stringResource(R.string.admin_notify_title),
        ask = PushAsk(showing = true, grants = 0, onTurnOn = onTurnOn, onNotNow = onNotNow),
        text = stringResource(R.string.admin_notify_text),
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

/** A list that came in since Admin opened shows when its pane does (QA A4, 17.12). */
@Composable
private fun RefreshOnOpen(shown: AdminPane?, refreshApprovals: () -> Unit) {
    LaunchedEffect(shown) { if (shown == AdminPane.Approvals) refreshApprovals() }
}

/** Asking the server again for what the open pane shows. */
private fun AdminPane.refresh(queues: Queues, reports: ReportActions, topics: TopicActions) = when (this) {
    AdminPane.Approvals -> queues.refreshApprovals()
    AdminPane.Updates -> queues.updates.onRetry()
    AdminPane.Reports -> reports.onRetry()
    AdminPane.Proposals -> topics.onRetry()
    AdminPane.Community -> queues.refreshCommunity()
    AdminPane.Moderators -> topics.onRetryModerators()
}

/** As wide as the website's pane list, and wide enough for the longest pane name in German. */
private val PANE_LIST_WIDTH = 280.dp

/** Staff queues, and what the bar does to the one open. */
private data class Queues(
    val reports: ModerationUiState,
    val approvals: ListApprovalState,
    val approve: (String) -> Unit,
    val approveOffHome: (String) -> Unit,
    val remove: (PublishedListSummary) -> Unit,
    val retryApprovals: () -> Unit,
    val refreshApprovals: () -> Unit,
    val updates: UpdatesQueue,
    val cardTexts: CardTextsQueue,
    val topics: TopicQueueUiState,
    val moderators: ModeratorsUiState,
    val coversShown: Boolean,
    val onToggleCovers: () -> Unit,
    val community: @Composable () -> Unit,
    val refreshCommunity: () -> Unit,
)

private data class ReportActions(
    val onTakeDown: (ModerationReport) -> Unit,
    val onDismiss: (String) -> Unit,
    val onMove: (String, String) -> Unit,
    val onRetry: () -> Unit,
)

private data class TopicActions(
    val onApprove: (String, String) -> Unit,
    val onRename: (String, String) -> Unit,
    val onMerge: (String, String) -> Unit,
    val onReject: (String) -> Unit,
    val onFindMergeTargets: (String) -> Unit,
    val onRetry: () -> Unit,
    val onAppointModerator: (String, String) -> Unit,
    val onRemoveModerator: (String) -> Unit,
    val onRetryModerators: () -> Unit,
)

@Composable
private fun PaneBody(
    pane: AdminPane,
    queues: Queues,
    reports: ReportActions,
    topics: TopicActions,
    onOpenList: (String) -> Unit,
) {
    Box(Modifier.fillMaxSize().testTag(ModerationTestTags.pane(pane))) {
        when (pane) {
            AdminPane.Approvals -> ListsAwaitingApproval(queues.approvals, ApprovalCalls(queues.approve, queues.approveOffHome, queues.remove, onOpenList, queues.retryApprovals, queues.refreshApprovals, queues.cardTexts))
            AdminPane.Updates -> UpdatesPane(queues.updates, onOpenList)
            AdminPane.Reports -> Reports(queues.reports, reports, onOpenList, queues.coversShown, queues.cardTexts)
            AdminPane.Proposals -> TopicQueue(
                state = queues.topics,
                onApprove = topics.onApprove,
                onRename = topics.onRename,
                onMerge = topics.onMerge,
                onReject = topics.onReject,
                onFindMergeTargets = topics.onFindMergeTargets,
                onRetry = topics.onRetry,
            )
            AdminPane.Community -> queues.community()
            AdminPane.Moderators -> ModeratorsPane(
                state = queues.moderators,
                onAppoint = topics.onAppointModerator,
                onRemove = topics.onRemoveModerator,
                onRetry = topics.onRetryModerators,
            )
        }
    }
}

@Composable
private fun Reports(
    state: ModerationUiState,
    actions: ReportActions,
    onOpen: (String) -> Unit,
    coversShown: Boolean,
    texts: CardTextsQueue,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = systemBarsContentPadding(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (state) {
            ModerationUiState.Loading -> stateItem { CircularProgressIndicator() }

            ModerationUiState.Failed -> stateItem {
                Message(
                    title = stringResource(R.string.moderation_failed),
                    body = stringResource(R.string.home_community_failed_body),
                    action = stringResource(ThemeR.string.action_try_again),
                    onAction = actions.onRetry,
                )
            }

            is ModerationUiState.Ready -> if (state.reports.isEmpty()) {
                stateItem {
                    Message(
                        title = stringResource(R.string.moderation_empty_title),
                        body = stringResource(R.string.moderation_empty_body),
                        action = null,
                        onAction = {},
                    )
                }
            } else {
                items(state.reports, key = { it.listId }) { report ->
                    ReportCard(
                        report = report,
                        busy = state.settling != null || state.pendingTakeDown != null,
                        onOpen = { onOpen(report.listId) },
                        coversShown = coversShown,
                        texts = texts,
                        onTakeDown = { actions.onTakeDown(report) },
                        onDismiss = { actions.onDismiss(report.listId) },
                        onMove = { actions.onMove(report.listId, it) },
                    )
                }
            }
        }
    }
}

/**
 * The bar over Admin: back, the name of what is open and how many wait in it,
 * and what applies to the whole of the open queue. The covers only matter on reports.
 */
@Composable
private fun AdminBar(
    queues: Queues,
    title: String,
    shown: AdminPane?,
    onBack: () -> Unit,
    onRefresh: (() -> Unit)?,
    contentMax: Dp,
) {
    val backDescription = stringResource(ThemeR.string.tier_detail_content_description_back)
    val count = when (shown) {
        AdminPane.Reports -> (queues.reports as? ModerationUiState.Ready)?.reports?.size
            ?.let { pluralStringResource(R.plurals.moderation_open_count, it, it) }
        AdminPane.Approvals -> (queues.approvals as? ListApprovalState.Ready)?.lists?.size?.takeIf { it > 0 }
            ?.let { pluralStringResource(R.plurals.approvals_count, it, it) }
        AdminPane.Updates -> (queues.updates.state as? UpdatesState.Ready)?.updates?.size?.takeIf { it > 0 }
            ?.let { pluralStringResource(R.plurals.admin_updates_count, it, it) }
        else -> null
    }
    ColumnAlignedTopBar(
        title = title,
        contentMax = contentMax,
        navigation = {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = backDescription }
                    .testTag(ModerationTestTags.BACK),
            ) { BackIcon() }
        },
        count = count,
    ) {
        // For the whole session, not per card, and not tied to the reason:
        // covering exactly what was reported would hide what has to be looked at.
        if (shown == AdminPane.Reports) {
            CoversToggle(queues.coversShown, queues.onToggleCovers)
        }
        QueueOverflow(onRefresh)
    }
}

/** Says what a tap does: struck through while the covers show, since tapping puts them away. */
@Composable
private fun CoversToggle(coversShown: Boolean, onToggle: () -> Unit) {
    val description = stringResource(if (coversShown) R.string.moderation_blur else R.string.moderation_unblur)
    IconButton(
        onClick = onToggle,
        modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = description }
            .testTag(ModerationTestTags.COVERS_TOGGLE),
    ) { VisibilityIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant, off = coversShown) }
}

/** Asking the server again: an open queue does not watch for new arrivals. Refresh only with a queue open. */
@Composable
private fun QueueOverflow(onRefresh: (() -> Unit)?) {
    val browser = androidx.compose.ui.platform.LocalUriHandler.current
    val context = androidx.compose.ui.platform.LocalContext.current
    var open by remember { mutableStateOf(false) }
    val moreDescription = stringResource(ThemeR.string.tier_detail_content_description_more)
    Box {
        IconButton(
            onClick = { open = true },
            modifier = Modifier
                .size(48.dp)
                .semantics { contentDescription = moreDescription }
                .testTag(ModerationTestTags.MORE),
        ) { MoreIcon() }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (onRefresh != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.moderation_refresh)) },
                    onClick = {
                        open = false
                        onRefresh()
                    },
                    modifier = Modifier.testTag(ModerationTestTags.REFRESH),
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.moderation_open_site)) },
                onClick = {
                    open = false
                    runCatching { browser.openUri(com.artiuillab.tieryourlife.core.settings.AppLinks.SITE + "/admin") }
                        .onFailure { android.widget.Toast.makeText(context, R.string.moderation_browser_failed, android.widget.Toast.LENGTH_SHORT).show() }
                },
            )
        }
    }
}

@Composable
private fun ReportCard(
    report: ModerationReport,
    busy: Boolean,
    coversShown: Boolean,
    texts: CardTextsQueue,
    onOpen: () -> Unit,
    onTakeDown: () -> Unit,
    onDismiss: () -> Unit,
    onMove: (String) -> Unit,
) {
    var moving by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            .clickable(onClick = onOpen)
            .testTag(ModerationTestTags.reportCard(report.listId)),
    ) {
        // The whole complaint is often the picture; making somebody open the
        // list to see it is making them decide blind.
        Cover(report = report, shown = coversShown)

        Column(Modifier.padding(16.dp)) {
        Text(
            text = report.listTitle,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        // The person, not only the name: a face is how a borderline case
        // stops being an abstraction.
        Row(
            modifier = Modifier.padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AuthorFace(photoUrl = report.authorPhotoUrl, name = report.authorName, size = 24.dp)
            Text(
                text = reportAuthorName(report.authorName, report.anonymous),
                modifier = Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            FlagIcon(18.dp, MaterialTheme.colorScheme.error)
            Text(
                // The difference between one person taking offence and a queue forming.
                text = if (report.reportCount > 1) {
                    stringResource(
                        R.string.moderation_reason_and_count,
                        stringResource(report.reason.labelRes()),
                        pluralStringResource(
                            R.plurals.moderation_report_count,
                            report.reportCount,
                            report.reportCount,
                        ),
                    )
                } else {
                    stringResource(report.reason.labelRes())
                },
                modifier = Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        // Every note, verbatim: the only evidence there is.
        report.notes.forEach { note ->
            Spacer(Modifier.height(8.dp))
            Text(
                text = note,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        ListCardTexts(report.listId, report.noteCards, texts, Modifier.padding(top = 12.dp))
        if (report.reviewed) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.moderation_already_kept),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Said before the buttons: the one thing the decider needs to know is
        // how far it goes.
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.moderation_consequence),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(
                onClick = { moving = true },
                enabled = !busy,
                modifier = Modifier.testTag(ModerationTestTags.move(report.listId)),
            ) { Text(stringResource(R.string.moderation_action_move)) }
            TextButton(
                onClick = onDismiss,
                enabled = !busy && texts.state[report.listId].mayApprove(report.noteCards),
                modifier = Modifier.testTag(ModerationTestTags.dismiss(report.listId)),
            ) {
                Text(
                    stringResource(
                        if (report.hidden) R.string.moderation_action_put_back else R.string.moderation_action_keep,
                    ),
                )
            }
            TextButton(
                onClick = onTakeDown,
                enabled = !busy,
                modifier = Modifier.testTag(ModerationTestTags.takeDown(report.listId)),
            ) {
                Text(
                    text = stringResource(R.string.moderation_action_take_down),
                    color = if (busy) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.error,
                )
            }
        }
        }
    }
    if (moving) {
        CategorySheet(
            selected = null,
            onDismiss = { moving = false },
            onSelect = { section ->
                moving = false
                onMove(section)
            },
        )
    }
}

/**
 * Not drawn at all rather than blurred when covers are put away: a blur is
 * only a blur above Android 12, and below it the same code would show the
 * thing it was meant to hide.
 */
@Composable
private fun Cover(report: ModerationReport, shown: Boolean) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(COVER_HEIGHT)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        val url = report.coverImageUrl
        if (shown && url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().testTag(ModerationTestTags.cover(report.listId)),
            )
        } else {
            Text(
                text = stringResource(
                    if (url == null) R.string.moderation_cover_none else R.string.moderation_unblur,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // On the picture: the only place the sentence can be misread.
        if (report.hidden) {
            Text(
                text = stringResource(R.string.moderation_hidden_pill),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(PILL)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
            )
        }
    }
}

/** Tall enough to judge, short enough that four fit on a screen. */
private val COVER_HEIGHT = 140.dp

/** Dark whatever is under it, because what is under it is a photograph. */
private val PILL = Color(0xCC000000)

@Composable
internal fun Message(title: String, body: String, action: String?, onAction: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().testTag(ModerationTestTags.MESSAGE),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 280.dp).padding(horizontal = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow, CircleShape),
                contentAlignment = Alignment.Center,
            ) { FlagIcon(28.dp, MaterialTheme.colorScheme.outline) }
            Spacer(Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (action != null) {
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = onAction) { Text(action) }
            }
        }
    }
}

private fun ReportReason.labelRes(): Int = when (this) {
    ReportReason.Sexual -> R.string.report_reason_sexual
    ReportReason.Violence -> R.string.report_reason_violence
    ReportReason.Hate -> R.string.report_reason_hate
    ReportReason.Spam -> R.string.report_reason_spam
    ReportReason.Other -> R.string.report_reason_other
    ReportReason.WrongCategory -> R.string.report_reason_wrong_category
}

@TierYourLifeDevicePreviews
@Composable
private fun ModerationScreenPreview() = TierYourLifeTheme {
    ModerationScreenContent(
        state = ModerationUiState.Ready(
            listOf(
                ModerationReport(
                    listId = "1",
                    listTitle = "Every A24 film, ranked",
                    authorName = "Olena Marchuk",
                    reasons = listOf(ReportReason.Sexual, ReportReason.Spam, ReportReason.Other),
                    notes = listOf("Every card is a link to the same shop."),
                    reportCount = 3,
                    newestAtMillis = 0,
                    hidden = true,
                    reviewed = false,
                ),
                ModerationReport(
                    listId = "2",
                    listTitle = "Ramen places in Kyiv",
                    authorName = "Someone Else",
                    reasons = listOf(ReportReason.Hate),
                    notes = emptyList(),
                    reportCount = 1,
                    newestAtMillis = 0,
                    hidden = false,
                    reviewed = true,
                ),
            ),
        ),
        onBack = {},
    )
}

@TierYourLifeDevicePreviews
@Composable
private fun ModerationScreenEmptyPreview() = TierYourLifeTheme {
    ModerationScreenContent(state = ModerationUiState.Ready(emptyList()), onBack = {})
}

private fun ModerationFailure.message(): Int = when (this) {
    ModerationFailure.NotTakenDown -> R.string.moderation_not_taken_down
    ModerationFailure.NotKept -> R.string.moderation_not_kept
    ModerationFailure.NotMoved -> R.string.moderation_not_moved
    ModerationFailure.MovedNotDismissed -> R.string.moderation_moved_not_dismissed
    ModerationFailure.TargetIsStaff -> ThemeR.string.snack_target_is_staff
}
