@file:OptIn(ExperimentalMaterial3Api::class)

package com.artiuillab.tieryourlife.feature.tier.board

import android.content.res.Resources
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.CenteredContent
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.layout.LocalBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.ScrollAwayHeader
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.core.theme.layout.atMost
import com.artiuillab.tieryourlife.core.theme.layout.currentWindowShape
import com.artiuillab.tieryourlife.core.theme.layout.systemBarsContentPadding
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.core.theme.preview.TierYourLifeDevicePreviews
import com.artiuillab.tieryourlife.core.theme.ui.DeletedItemSnackbarHost
import com.artiuillab.tieryourlife.core.theme.ui.ReplacingSnackbar
import com.artiuillab.tieryourlife.core.theme.ui.text
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateReview
import com.artiuillab.tieryourlife.feature.tier.board.common.sectionLabel
import com.artiuillab.tieryourlife.feature.tier.board.components.BoardIndex
import com.artiuillab.tieryourlife.feature.tier.board.components.POOL_CARD
import com.artiuillab.tieryourlife.feature.tier.board.components.PicturesAhead
import com.artiuillab.tieryourlife.feature.tier.board.components.drag.FloatingDragTile
import com.artiuillab.tieryourlife.feature.tier.board.components.drag.TierDragController
import com.artiuillab.tieryourlife.feature.tier.board.components.drag.TrashTarget
import com.artiuillab.tieryourlife.feature.tier.board.components.previewTierList
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.AddedPoolCard
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.BoardFastScroll
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.CardPicking
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.LocalAddedPoolCard
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.LocalCardPicking
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.LocalReturnToPool
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.LocalTierPlacing
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.LocalTierRowDensity
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.OWN_BAR_BESIDE_PUBLISH
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.OneByOnePanel
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.OwnBoardTopBar
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.POOL_COLUMN_MARGIN
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.PlayButton
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.PoolColumn
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.PoolSheet
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.ProvideTextCardFitters
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.PublishButton
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.Publishing
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.RankedList
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.RankedPoolSection
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.ReaderHeaderActions
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.SubtitleLink
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TierReorderOverlay
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TierRow
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TierRowDensity
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TierScreenTopBar
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.boardCounts
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.everyCardPlaced
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.poolMoves
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.publishingOf
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.rememberOneByOne
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.rememberTapPlacing
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.MoveItemSheet
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.RenameCardDialog
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.TierEditorActions
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.TierEditorSheet
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.TierListSettingsScreenContent
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.fixedInSettings
import com.artiuillab.tieryourlife.feature.tier.board.share.LiveSheet
import com.artiuillab.tieryourlife.feature.tier.board.share.LiveSheetCalls
import com.artiuillab.tieryourlife.feature.tier.board.share.publishedListLink
import com.artiuillab.tieryourlife.feature.tier.board.share.rememberCopyListLink
import com.artiuillab.tieryourlife.feature.tier.board.share.rememberShareBoard
import com.artiuillab.tieryourlife.feature.tier.board.share.rememberShareLink
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListDisplayMode
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListSummary
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.isActive
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

/** 72 of a short window's 300 was a quarter of the board scrolling under the finger; 48 everywhere, speed rising toward the edge. */
private val TIER_LIST_AUTOSCROLL_EDGE = 48.dp
private const val TIER_LIST_AUTOSCROLL_MAX_SPEED_DP_PER_SEC = 600

private const val LOADING_SPINNER_DELAY_MILLIS = 150L

private fun autoScrollSpeedPx(pointerY: Float, top: Float, bottom: Float, edgePx: Float, maxSpeedPx: Float): Float {
    val distanceFromTop = pointerY - top
    val distanceFromBottom = bottom - pointerY
    return when {
        distanceFromTop <= edgePx -> -maxSpeedPx * (1f - distanceFromTop / edgePx).coerceIn(0f, 1f)
        distanceFromBottom <= edgePx -> maxSpeedPx * (1f - distanceFromBottom / edgePx).coerceIn(0f, 1f)
        else -> 0f
    }
}

@Composable
fun TierDetailScreenContent(
    allLists: List<TierListSummary> = emptyList(),
    onOpenList: (Long) -> Unit = {},
    /** Asked once the window has room for the column of boards beside this one: [allLists] is read for it only then. */
    onBoardsBesideWanted: () -> Unit = {},
    state: TierDetailUiState,
    actions: TierDetailActions = TierDetailActions(),
    addedItemIds: List<Long> = emptyList(),
    userMessages: Flow<UserMessage> = emptyFlow(),
    readOnly: Boolean = false,
    subtitle: String? = null,
    /** Tapped at the end of [subtitle]: how many others ranked the list, which opens their rankings. */
    subtitleLink: SubtitleLink? = null,
    onReaderMoreClick: (() -> Unit)? = null,
    readerAuthor: (@Composable () -> Unit)? = null,
    belowTopBar: (@Composable () -> Unit)? = null,
    poolAccessories: (@Composable (folded: Boolean) -> Unit)? = null,
    /**
     * The same controls as [poolAccessories], for the bar when the pool sits
     * beside the rows or docks under them on a tablet; [BoardBar.Compact] is a
     * short window's single bar, which then also has to say what [belowTopBar]
     * would have said.
     */
    barExtras: (@Composable RowScope.(BoardBar) -> Unit)? = null,
    /** A line under the side or docked pool's title, where [poolAccessories]' sentence goes then; told which bar is above. */
    poolNote: (@Composable (BoardBar) -> Unit)? = null,
    /** On a tablet held upright, the line under the title that takes [belowTopBar]'s place: who made it, in which section. */
    titleSubline: (@Composable () -> Unit)? = null,
    /** On a phone held upright, a reader's Share action beside the title and private copy action beside Play. */
    readerActions: ReaderHeaderActions? = null,
    /** Under the last row, scrolling with them. */
    footer: (@Composable () -> Unit)? = null,
    /** The first cards' pictures, known before the list's own cards are: fetched at their tiles' size meanwhile. */
    picturesAhead: List<String> = emptyList(),
) {
    // Beside the board once there is room. Held back on a short window too: a
    // phone in landscape is wide enough for the column and too short for the board.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val roomForIndex = !readOnly &&
            currentWindowShape.holdsTwoPanes &&
            maxHeight >= INDEX_NEEDS_HEIGHT
        val wantBoardsBeside by rememberUpdatedState(onBoardsBesideWanted)
        LaunchedEffect(roomForIndex) { if (roomForIndex) wantBoardsBeside() }
        val showsIndex = roomForIndex && allLists.size > 1

        Row(Modifier.fillMaxSize()) {
            if (showsIndex) {
                BoardIndex(
                    lists = allLists,
                    selectedId = (state as? TierDetailUiState.Success)?.list?.id ?: -1L,
                    onSelect = onOpenList,
                )
            }
            // One set of measured names for the whole board, kept as rows leave and come back (Codex AD30).
            ProvideTextCardFitters {
                TierDetailPane(
                    state = state,
                    actions = actions,
                    addedItemIds = addedItemIds,
                    userMessages = userMessages,
                    readOnly = readOnly,
                    subtitle = subtitle,
                    subtitleLink = subtitleLink,
                    onReaderMoreClick = onReaderMoreClick,
                    readerAuthor = readerAuthor,
                    belowTopBar = belowTopBar,
                    poolAccessories = poolAccessories,
                    barExtras = barExtras,
                    poolNote = poolNote,
                    titleSubline = titleSubline,
                    readerActions = readerActions,
                    footer = footer,
                    indexBeside = showsIndex,
                    picturesAhead = picturesAhead,
                )
            }
        }
    }
}

/** A phone turned sideways clears the width and has 360dp of height left, which is a board nobody can rank in. */
private val INDEX_NEEDS_HEIGHT = 480.dp

@Composable
private fun TierDetailPane(
    state: TierDetailUiState,
    actions: TierDetailActions,
    addedItemIds: List<Long>,
    userMessages: Flow<UserMessage>,
    readOnly: Boolean,
    subtitle: String?,
    subtitleLink: SubtitleLink?,
    onReaderMoreClick: (() -> Unit)?,
    readerAuthor: (@Composable () -> Unit)?,
    belowTopBar: (@Composable () -> Unit)?,
    poolAccessories: (@Composable (folded: Boolean) -> Unit)?,
    barExtras: (@Composable RowScope.(BoardBar) -> Unit)?,
    poolNote: (@Composable (BoardBar) -> Unit)?,
    titleSubline: (@Composable () -> Unit)?,
    readerActions: ReaderHeaderActions?,
    footer: (@Composable () -> Unit)?,
    indexBeside: Boolean,
    picturesAhead: List<String>,
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        when (state) {
            is TierDetailUiState.Loading -> {
                var spinnerVisible by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    delay(LOADING_SPINNER_DELAY_MILLIS)
                    spinnerVisible = true
                }

                // No top bar with an empty title: on a list just created it
                // appeared, then filled in, which is the flicker.
                Box(
                    Modifier
                        .fillMaxSize()
                        .testTag(TierDetailTestTags.LOADING),
                    contentAlignment = Alignment.Center,
                ) {
                    if (spinnerVisible) {
                        CircularProgressIndicator()
                    }
                }
            }

            is TierDetailUiState.Success -> BoardTips(state.list, actions, readOnly) { heard ->
                TierScreenBody(
                    list = state.list,
                    savedPoolEmpty = state.savedPoolEmpty,
                    actions = heard,
                    addedItemIds = addedItemIds,
                    userMessages = userMessages,
                    readOnly = readOnly,
                    subtitle = subtitle,
                    subtitleLink = subtitleLink,
                    onReaderMoreClick = onReaderMoreClick,
                    readerAuthor = readerAuthor,
                    belowTopBar = belowTopBar,
                    poolAccessories = poolAccessories,
                    barExtras = barExtras,
                    poolNote = poolNote,
                    titleSubline = titleSubline,
                    readerActions = readerActions,
                    footer = footer,
                    indexBeside = indexBeside,
                    picturesAhead = picturesAhead,
                )
            }

            TierDetailUiState.NotFound -> {
                Column {
                    TierScreenTopBar(title = "", onBack = actions.onBack)
                    Text(
                        text = stringResource(R.string.tier_detail_not_found),
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            TierDetailUiState.ReadFailed -> {
                Column {
                    TierScreenTopBar(title = "", onBack = actions.onBack)
                    Text(
                        text = stringResource(ThemeR.string.list_read_failed),
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    OutlinedButton(
                        onClick = actions.onRetryRead,
                        modifier = Modifier.padding(horizontal = 16.dp).testTag(TierDetailTestTags.RETRY_READ),
                    ) { Text(stringResource(ThemeR.string.action_try_again)) }
                }
            }
        }
    }
}

/** A list out for the first time, whole: the link is worth more than a passing word. */
private val UserMessage.Published.opensLiveSheet: Boolean
    get() = !updated && !ranking && droppedPictures == 0

/** "Published", "Updated" or "In Rankings"; with pictures left out, the sentence that says so, which begins the same. */
private fun UserMessage.Published.text(resources: Resources): String = when {
    droppedPictures > 0 -> UserMessage.PicturesDropped(droppedPictures).text(resources)
    ranking -> resources.getString(R.string.board_ranked_short)
    updated && updateUnderReview -> resources.getString(R.string.board_updated_under_review)
    updated && awaitingApproval -> resources.getString(R.string.board_updated_awaiting)
    updated -> resources.getString(R.string.board_updated_short)
    else -> resources.getString(R.string.board_published_short)
}

@Composable
private fun TierScreenBody(
    list: TierList,
    savedPoolEmpty: Boolean,
    actions: TierDetailActions,
    addedItemIds: List<Long> = emptyList(),
    userMessages: Flow<UserMessage> = emptyFlow(),
    readOnly: Boolean = false,
    subtitle: String? = null,
    subtitleLink: SubtitleLink? = null,
    onReaderMoreClick: (() -> Unit)? = null,
    readerAuthor: (@Composable () -> Unit)? = null,
    belowTopBar: (@Composable () -> Unit)? = null,
    poolAccessories: (@Composable (folded: Boolean) -> Unit)? = null,
    barExtras: (@Composable RowScope.(BoardBar) -> Unit)? = null,
    poolNote: (@Composable (BoardBar) -> Unit)? = null,
    titleSubline: (@Composable () -> Unit)? = null,
    readerActions: ReaderHeaderActions? = null,
    footer: (@Composable () -> Unit)? = null,
    indexBeside: Boolean = false,
    picturesAhead: List<String> = emptyList(),
) {
    val onBack = actions.onBack
    val onAddClick = actions.onAddClick
    val onMoveItem = actions.onMoveItem
    val onDeleteItem = actions.onDeleteItem
    val onRestoreItem = actions.onRestoreItem
    val onForgetDeletedItem = actions.onForgetDeletedItem
    val onReorderTiers = actions.onReorderTiers
    val canAddCards = !readOnly || actions.readerTierEditable
    val onDeleteTierToPool = actions.onDeleteTierToPool
    val onRestoreTier = actions.onRestoreTier
    val onAddTier = actions.onAddTier
    val onEditTier = actions.onEditTier
    val onSetDisplayMode = actions.onSetDisplayMode
    val onRenameList = actions.onRenameList
    val onGenerateClick = { actions.onOpenAiStudio(list.title) }
    var listSettingsVisible by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = listSettingsVisible) { listSettingsVisible = false }
    // A publish from the bar that needs a section asks for it where it is chosen.
    LaunchedEffect(actions.categoryWanted) { if (actions.categoryWanted) listSettingsVisible = true }
    // So does a refusal put right there: the Publication row says why.
    LaunchedEffect(actions.publishError) { if (actions.publishError?.fixedInSettings() == true) listSettingsVisible = true }

    val share = rememberShareBoard(actions.ownName)
    val shareLink = rememberShareLink()
    val copyLink = rememberCopyListLink()
    // Right after a first publish: the moment a list is most worth sending.
    var liveSheet by rememberSaveable { mutableStateOf(false) }
    var liveAwaitingApproval by rememberSaveable { mutableStateOf(false) }

    // Heard on List settings too: Delete list, Update and Take down are tapped there, and their outcome
    // waited unseen until the board came back (QA A-Z3).
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val snackbar = remember(snackbarHostState, coroutineScope) { ReplacingSnackbar(snackbarHostState, coroutineScope) }
    val resources = LocalResources.current
    val deletedMessageTemplate = stringResource(R.string.tier_detail_item_removed)
    val undoLabel = stringResource(R.string.tier_detail_snackbar_undo)
    val actionFailedMessage = stringResource(ThemeR.string.snack_action_failed)
    val underReviewMessage = stringResource(ThemeR.string.snack_published_under_review)
    val tryAgainLabel = stringResource(ThemeR.string.action_try_again)
    val onUpdatePublished by rememberUpdatedState(actions.onUpdatePublished)
    // What the action after an update or a ranking says: where it goes, not "View" of the board already in sight.
    val openLabel by rememberUpdatedState(stringResource(if (list.rankingOf != null) R.string.list_settings_original else R.string.list_live_open))
    // What others see: the list in Community, or the Rankings of the list this one answers.
    val viewPublished by rememberUpdatedState(
        if (list.rankingOf != null) actions.onOpenOriginal else actions.onSeeInCommunity?.let { open -> list.publishedId?.let { id -> { open(id) } } },
    )

    LaunchedEffect(Unit) {
        userMessages.collect { message ->
            if (message is UserMessage.Published && message.opensLiveSheet) {
                liveAwaitingApproval = message.awaitingApproval
                liveSheet = true
                return@collect
            }
            if (message is UserMessage.Published) {
                // The new id may reach the board a frame after the message: the tap reads it, not this.
                val canView = viewPublished != null || actions.onSeeInCommunity != null
                snackbar.show(message.text(resources), openLabel.takeIf { canView }) {
                    if (it == SnackbarResult.ActionPerformed) viewPublished?.invoke()
                }
                return@collect
            }
            if (message == UserMessage.CouldNotCheck) {
                // Designer 14.12: nothing went unchecked; it stays until Try again or its ✕.
                snackbar.show(resources.getString(R.string.update_check_failed), tryAgainLabel, SnackbarDuration.Indefinite, withDismissAction = true) {
                    if (it == SnackbarResult.ActionPerformed) onUpdatePublished()
                }
                return@collect
            }
            if (message == UserMessage.CouldNotUpdate) {
                // Nothing lost: the board is as it was, and the button says Update again.
                snackbar.show(resources.getString(R.string.board_could_not_update), tryAgainLabel, SnackbarDuration.Long) {
                    if (it == SnackbarResult.ActionPerformed) onUpdatePublished()
                }
                return@collect
            }
            snackbar.show(
                when (message) {
                    UserMessage.PublishedUnderReview -> underReviewMessage
                    UserMessage.StillUpdating -> resources.getString(R.string.board_still_updating)
                    UserMessage.UploadsToday -> resources.getString(ThemeR.string.snack_uploads_today)
                    UserMessage.PublishedListStillPublic -> resources.getString(ThemeR.string.snack_published_list_still_public)
                    is UserMessage.PicturesDropped -> message.text(resources)
                    is UserMessage.BoardFull -> message.text(resources)
                    else -> actionFailedMessage
                },
            )
        }
    }
    if (listSettingsVisible) {
        Box(Modifier.fillMaxSize()) {
        TierListSettingsScreenContent(
            list = list,
            onBack = { listSettingsVisible = false },
            onAddTier = onAddTier,
            onSetDisplayMode = onSetDisplayMode,
            signedIn = actions.signedIn,
            publishing = actions.publishing,
            publishError = actions.publishError,
            publicPending = actions.publicPending,
            categoryWanted = actions.categoryWanted,
            onSetPublic = actions.onSetPublic,
            publishedIsBehind = actions.publishedIsBehind,
            awaitingApproval = actions.awaitingApproval,
            updateReview = actions.updateReview,
            onUpdatePublished = actions.onUpdatePublished,
            onPublish = actions.onPublish,
            onSetCategory = actions.onSetCategory,
            onCategoryNotChosen = actions.onCategoryNotChosen,
            onProposeSection = actions.onProposeSection,
            onChooseCover = actions.onChooseCover,
            onAdjustCover = actions.onAdjustCover,
            onChooseTopic = actions.onChooseTopic,
            onAddCards = {
                listSettingsVisible = false
                actions.onAddClick?.invoke()
            },
            onShare = { share(list) },
            onShareLink = list.publishedId?.takeIf { actions.onPublish != null }?.let { { shareLink(list) } },
            onReturnAllToPool = actions.onReturnAllToPool,
            onDeleteList = actions.onDeleteList,
            onSeeInCommunity = actions.onSeeInCommunity?.let { open -> list.publishedId?.let { id -> { open(id) } } },
            onOpenOriginal = actions.onOpenOriginal,
        )
        DeletedItemSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        )
        }
        return
    }

    val rankedTiers = list.tiers.filterNot { it.isPool }
    val pool = list.tiers.firstOrNull { it.isPool }
    val added = actions.addedPoolCard?.let { id ->
        val index = pool?.items?.indexOfFirst { it.id == id } ?: -1
        if (index >= 0) AddedPoolCard(id, index, actions.onPoolCardShown) else null
    }
    val layoutDirection = LocalLayoutDirection.current
    val dragController = remember { TierDragController() }
    var chooserItemId by rememberSaveable { mutableStateOf<Long?>(null) }
    var renamingItemId by rememberSaveable { mutableStateOf<Long?>(null) }
    val onCardLifted by rememberUpdatedState(actions.onCardLifted)
    LaunchedEffect(dragController) {
        snapshotFlow { dragController.draggedPayload != null }.collect { lifted -> onCardLifted(lifted) }
    }
    var editingTierId by rememberSaveable { mutableStateOf<Long?>(null) }

    // Built when the board changes, not as the finger moves (Codex AD29).
    val validTierIds = remember(list.tiers) { list.tiers.map { it.id } }
    val validItemIds = remember(list.tiers) { list.tiers.flatMap { it.items }.map { it.id } }
    val rightToLeft = layoutDirection == LayoutDirection.Rtl
    SideEffect {
        dragController.setValidTargets(tierIds = validTierIds, itemIds = validItemIds, rightToLeft = rightToLeft)
    }

    val onConsumeAddedItem = actions.onConsumeAddedItem
    val onUndoAddedItem = actions.onUndoAddedItem

    LaunchedEffect(addedItemIds) {
        val itemIds = addedItemIds
        if (itemIds.isEmpty()) return@LaunchedEffect
        onConsumeAddedItem()
        val message = resources.getQuantityString(R.plurals.tier_detail_items_added_to_pool, itemIds.size, itemIds.size)
        snackbar.show(message, undoLabel) { if (it == SnackbarResult.ActionPerformed) onUndoAddedItem(itemIds) }
    }

    val deleteAndAnnounce: (Long) -> Unit = { itemId ->
        val title = list.tiers.flatMap { it.items }.firstOrNull { it.id == itemId }?.title.orEmpty()
        onDeleteItem(itemId)
        snackbar.show(String.format(deletedMessageTemplate, title), undoLabel) { result ->
            if (result == SnackbarResult.ActionPerformed) onRestoreItem(itemId) else onForgetDeletedItem(itemId)
        }
    }

    val tierDeletedMessageTemplate = stringResource(R.string.tier_detail_tier_removed)

    LaunchedEffect(actions.removedTier) {
        val removed = actions.removedTier ?: return@LaunchedEffect
        snackbar.show(String.format(tierDeletedMessageTemplate, removed.label), undoLabel) { result ->
            if (result == SnackbarResult.ActionPerformed) {
                onRestoreTier(removed.label, removed.caption, removed.colorLight, removed.colorDark, removed.position, removed.itemIds)
            }
            actions.onRemovedTierConsumed()
        }
    }

    val deleteTierAndAnnounce: (Long) -> Unit = { tierId ->
        val tier = rankedTiers.firstOrNull { it.id == tierId }
        val poolId = pool?.id
        if (onReaderMoreClick != null) {
            actions.onAskToRemoveReaderTier?.invoke(tierId)
        } else if (tier != null && poolId != null) {
            val position = rankedTiers.indexOfFirst { it.id == tierId }
            val itemIds = tier.items.map { it.id }
            onDeleteTierToPool(tierId) {
                snackbar.show(String.format(tierDeletedMessageTemplate, tier.label), undoLabel) { result ->
                    if (result == SnackbarResult.ActionPerformed) onRestoreTier(tier.label, tier.caption, tier.colorLight, tier.colorDark, position, itemIds)
                }
            }
        }
    }

    val density = LocalDensity.current

    val tierListState = rememberLazyListState()
    ScrollToTierOnce(tierListState, rankedTiers, actions.focusTierId)
    LaunchedEffect(dragController.settlingTierId) { if (dragController.isSettlingTier) dragController.finishSettling() }
    var tierListBounds by remember { mutableStateOf(Rect.Zero) }

    val autoscrollEdgePx = with(density) { TIER_LIST_AUTOSCROLL_EDGE.toPx() }
    val autoscrollMaxSpeedPx = with(density) { TIER_LIST_AUTOSCROLL_MAX_SPEED_DP_PER_SEC.dp.toPx() }

    fun autoscrollSpeedNow(): Float {
        val pointer = dragController.pointerPositionInRoot
        if (!tierListBounds.contains(pointer)) return 0f
        val raw = autoScrollSpeedPx(
            pointerY = pointer.y,
            top = tierListBounds.top,
            bottom = tierListBounds.bottom,
            edgePx = autoscrollEdgePx,
            maxSpeedPx = autoscrollMaxSpeedPx,
        )
        return when {
            raw < 0f && !tierListState.canScrollBackward -> 0f
            raw > 0f && !tierListState.canScrollForward -> 0f
            else -> raw
        }
    }

    // Only crossing into or out of an edge recomposes the board; the finger's exact place is read frame by frame below.
    val isNearAutoscrollEdge by remember(tierListState, autoscrollEdgePx, autoscrollMaxSpeedPx) {
        derivedStateOf { dragController.isDragging && !dragController.isDraggingTier && autoscrollSpeedNow() != 0f }
    }

    LaunchedEffect(isNearAutoscrollEdge) {
        if (!isNearAutoscrollEdge) return@LaunchedEffect
        var lastFrameNanos = -1L
        while (isActive) {
            val delta = withFrameNanos { frameNanos ->
                val dtSeconds = if (lastFrameNanos < 0L) 0f else (frameNanos - lastFrameNanos) / 1_000_000_000f
                lastFrameNanos = frameNanos
                autoscrollSpeedNow() * dtSeconds
            }
            if (delta != 0f) {
                tierListState.scrollBy(delta)
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Height decides what stays pinned, width where the pool goes. A cover
        // shows the board and nothing to work it with. A short window keeps one
        // bar, which leaves with the rows, and lowers the rows; a wide window
        // held sideways gives the pool width instead of the rows' height.
        val glanceable = currentWindowShape.isGlanceable
        val short = WindowShape.isShort(maxHeight)
        val poolBeside = !glanceable && (short || (maxWidth >= WindowShape.WideFrom && maxWidth > maxHeight))
        // A tablet held upright: the pool docks under the rows, the bar grows and takes the author line in.
        val docked = !glanceable && !short && !poolBeside && maxWidth >= WindowShape.MediumFrom
        val readerSubline = titleSubline?.takeIf { docked }
        val barMode = when {
            short -> BoardBar.Compact
            poolBeside -> BoardBar.Beside
            docked -> BoardBar.Docked
            else -> null
        }
        val rowDensity = TierRowDensity.of(short, poolBeside, maxWidth, indexBeside)
        // A list with nothing ranked yet opens on its pool, whose cards come first.
        val firstCards = if (list.tiers.all { it.isPool || it.items.isEmpty() }) POOL_CARD else DpSize(rowDensity.tileWidth, rowDensity.tileHeight)
        PicturesAhead(picturesAhead, firstCards)
        val layoutMemory = LocalBoardLayoutMemory.current
        val oneByOne = rememberOneByOne(onMoveItem)
        val oneByOneOffered = pool != null && !readOnly && !glanceable && list.displayMode != TierListDisplayMode.FLAT_RANKED
        val oneByOneOn = oneByOneOffered && layoutMemory.oneCardAtATime
        // Off one at a time, a card is still picked by a tap and placed by a tap on a tier ("Start here").
        val moveOnBoard = poolMoves(list, pool?.id, snackbar, onMoveItem)
        val tapPlacing = rememberTapPlacing(moveOnBoard)
        val tapOffered = !oneByOneOn && !readOnly && !glanceable && list.displayMode != TierListDisplayMode.FLAT_RANKED
        val tapPicked = if (tapOffered) tapPlacing.picked(list) else null
        val picking = remember(oneByOneOn, oneByOne.selectedId, tapOffered, tapPicked) {
            when {
                oneByOneOn -> CardPicking(oneByOne.selectedId, oneByOne::pick)
                tapOffered -> CardPicking(tapPicked, tapPlacing::pick)
                else -> null
            }
        }
        // Back lets the picked card go before it leaves the board.
        BackHandler(enabled = tapPicked != null) { tapPlacing.letGo() }
        val placing: ((Long) -> Unit)? = if (tapPicked != null) {
            { tierId -> tapPlacing.place(list, tierId) }
        } else {
            null
        }
        val oneByOnePanel: (@Composable (Boolean) -> Unit)? = if (oneByOneOffered) {
            { beside ->
                OneByOnePanel(
                    list,
                    oneByOne,
                    onExit = { layoutMemory.oneCardAtATime = false },
                    beside = beside,
                    // The phone's tray: neither docked under the rows nor in the column beside them.
                    strip = beside && !docked && !poolBeside,
                    column = !beside && poolBeside && short,
                )
            }
        } else {
            null
        }

        // A board on a phone held upright, one's own or a reader's: the bar in two storeys, the lower folding as the rows scroll.
        val ownTwoStorey = barMode == null && !glanceable && (onReaderMoreClick != null || !readOnly)
        val readerBar = ownTwoStorey && onReaderMoreClick != null
        val headerState = androidx.compose.material3.rememberTopAppBarState()
        val ownBarScroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(state = headerState, canScroll = {
            !dragController.isDragging && (!readerBar || tierListState.canScrollForward || tierListState.canScrollBackward || headerState.heightOffset < 0f)
        })
        val tierRoom = if (readerBar && density.fontScale > 1f && rankedTiers.isNotEmpty()) rowDensity.tileHeight + 8.dp else 0.dp
        val scrollReaderBar = if (readerBar) Modifier.nestedScroll(ownBarScroll.nestedScrollConnection) else Modifier
        val playButton = actions.onPlay?.takeUnless { glanceable }?.let { onPlay ->
            PlayButton(cards = list.tiers.sumOf { it.items.size }, saved = actions.playSaved, onClick = onPlay)
        }
        // One's own board once it is out: its link, one tap away, where Publish is while there is nothing to publish.
        val ownShare = list.publishedId?.takeIf { actions.onPublish != null && !glanceable && !readOnly }?.let { { shareLink(list) } }
        val bar: @Composable () -> Unit = if (ownTwoStorey) {
            {
                val reader = onReaderMoreClick
                OwnBoardTopBar(
                    title = list.title,
                    counts = if (reader != null) subtitle.orEmpty() else withReview(boardCounts(list, playButton), actions.updateReview),
                    countsLink = subtitleLink.takeIf { reader != null },
                    state = ownBarScroll.state,
                    onBack = onBack,
                    onMoreClick = reader ?: { listSettingsVisible = true },
                    onRenameList = onRenameList.takeIf { reader == null },
                    play = playButton,
                    publish = publishButton(list, actions, narrow = maxWidth < WindowShape.MediumFrom, room = maxWidth - OWN_BAR_BESIDE_PUBLISH)
                        ?.takeUnless { reader != null && readOnly },
                    moreTag = TierDetailTestTags.MORE.takeIf { reader != null },
                    shareLink = ownShare.takeIf { reader == null },
                    readerActions = readerActions.takeIf { reader != null },
                    readerAuthor = readerAuthor,
                    expandedContentMaxHeight = if (reader != null) maxHeight / 3 else Dp.Infinity,
                )
            }
        } else {
            {
            TierScreenTopBar(
                title = list.title,
                onBack = onBack,
                onMoreClick = { listSettingsVisible = true },
                onRenameList = onRenameList,
                titleEditable = !readOnly && !glanceable,
                readOnly = readOnly || glanceable,
                subtitle = subtitle,
                subtitleLink = subtitleLink,
                onReaderMoreClick = onReaderMoreClick.takeUnless { glanceable },
                compact = short,
                trailing = barMode?.let { mode -> barExtras?.let { extras -> { extras(mode) } } },
                insetStatusBar = !short,
                spanWindow = poolBeside,
                barHeight = when {
                    !docked -> null
                    readerSubline != null -> DOCKED_READER_BAR_HEIGHT
                    else -> DOCKED_BAR_HEIGHT
                },
                subline = readerSubline,
                play = playButton,
                publish = publishButton(list, actions, narrow = maxWidth < WindowShape.MediumFrom, room = maxWidth - BAR_BESIDE_PUBLISH)?.takeUnless { glanceable || readOnly },
                shareLink = ownShare.takeIf { onReaderMoreClick == null },
            )
            }
        }
        val board: @Composable (Modifier) -> Unit = { boardModifier ->
            Row(boardModifier) {
            CenteredContent(max = ContentWidth.Board, modifier = Modifier.weight(1f)) {

                if (list.displayMode == TierListDisplayMode.FLAT_RANKED) {

                    RankedList(
                        rankedTiers = rankedTiers,
                        listState = tierListState,
                        onSelect = { itemId -> chooserItemId = itemId },
                        modifier = Modifier.weight(1f).then(scrollReaderBar),
                        footer = footer,
                    )

                    if (pool != null && !glanceable) {

                        ReaderPoolViewport(tierRoom) {
                            RankedPoolSection(
                                pool = pool,
                                openAtStart = actions.openPoolAtStart,
                                onAddClick = onAddClick,
                                onGenerateClick = onGenerateClick,
                                onSelect = { itemId -> chooserItemId = itemId },
                                readOnly = readOnly,
                                canAddCards = canAddCards,
                            )
                        }
                    }
                } else {

                    val padding = if (pool != null && !poolBeside && !glanceable) {
                        PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    } else {
                        systemBarsContentPadding(start = 12.dp, top = 4.dp, end = 12.dp, bottom = 4.dp)
                    }
                    val tierIds = remember(rankedTiers) { rankedTiers.map { it.id } }
                    var landing by remember(list.id) { mutableStateOf<CardLanding?>(null) }
                    landing?.takeIf { it.before != rankedTiers }?.let { drop ->
                        val index = rankedTiers.indexOfFirst { it.id == drop.tierId }
                        SideEffect {
                            if (index >= 0 && rankedTiers[index].items.any { it.id == drop.itemId } && !dragController.isDragging) {
                                tierListState.requestScrollToItem(index, -drop.rowOffset)
                            }
                            landing = null
                        }
                    }
                    var movedTier by remember(list.id) { mutableStateOf<Pair<Long, Int>?>(null) }
                    LaunchedEffect(tierIds) {
                        movedTier?.let { (id, index) ->
                            if (tierIds.getOrNull(index) == id) tierListState.scrollToItem(index)
                            movedTier = null
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        LazyColumn(
                            state = tierListState,
                            modifier = Modifier.fillMaxSize().then(scrollReaderBar).testTag(TierDetailTestTags.TIER_LIST)
                                .onGloballyPositioned { coordinates ->
                                    tierListBounds = coordinates.boundsInRoot()
                                    dragController.registerBoardViewport(tierListBounds, with(density) { rowDensity.rowGap.toPx() }, pool?.id, autoscrollEdgePx)
                                },
                            contentPadding = padding,
                            verticalArrangement = Arrangement.spacedBy(LocalTierRowDensity.current.rowGap),
                        ) {
                            itemsIndexed(rankedTiers, key = { _, tier -> tier.id }) { index, tier ->
                                TierRow(
                                    tier = tier,
                                    modifier = Modifier.animateItem(),
                                    displayMode = list.displayMode,
                                    dragController = dragController,
                                    rankedTierIds = tierIds,
                                    onMoveItem = { id, target, at ->
                                        if (target != tier.id && target != pool?.id) {
                                            // The first drop on a Community board changes its controls too.
                                            // Anchor against the layout that actually contains the moved card.
                                            landing = tierListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == target }?.let { row ->
                                                CardLanding(id, target, row.offset, rankedTiers)
                                            }
                                        }
                                        moveOnBoard(id, target, at)
                                    },
                                    onDeleteItem = deleteAndAnnounce,
                                    onReorderTiers = { order ->
                                        movedTier = tier.id to order.indexOf(tier.id)
                                        onReorderTiers(order)
                                    },
                                    onDeleteTier = deleteTierAndAnnounce,
                                    onDoubleTap = { itemId -> chooserItemId = itemId },
                                    onEditTier = { tierId -> if (onReaderMoreClick == null || actions.readerTierEditable) editingTierId = tierId },
                                    poolHasCards = pool?.items?.isNotEmpty() == true,
                                    listState = tierListState,
                                    itemIndex = index,
                                )
                            }
                            if (footer != null) item { footer() }
                        }
                        if (dragController.isDraggingTier) {
                            TierReorderOverlay(rankedTiers, dragController, tierListBounds.top)
                        } else if (!dragController.isDragging && !glanceable) {
                            BoardFastScroll(tierListState, rankedTiers, list.displayMode, padding)
                        }
                    }

                    if (pool != null && !poolBeside && !glanceable) {

                        ReaderPoolViewport(tierRoom) {
                            PoolSheet(
                                pool = pool,
                                openAtStart = actions.openPoolAtStart,
                                onAddClick = onAddClick,
                                onGenerateClick = onGenerateClick,
                                dragController = dragController,
                                onMoveItem = moveOnBoard,
                                onDeleteItem = deleteAndAnnounce,
                                onDoubleTap = { itemId -> chooserItemId = itemId },
                                readOnly = readOnly,
                                canAddCards = canAddCards,
                                accessories = poolAccessories.takeUnless { docked },
                                docked = docked,
                                note = poolNote?.takeIf { docked }?.let { note -> { note(BoardBar.Docked) } },
                                side = actions.poolSide,
                                countWhenEmpty = actions.emptyPoolCounted,
                                savedPoolEmpty = savedPoolEmpty,
                                oneByOnePanel = oneByOnePanel,
                                countsCardsLeft = actions.poolCountsCardsLeft,
                                anyPlaced = rankedTiers.any { it.items.isNotEmpty() },
                            )
                        }
                    }
                }
            }

                if (pool != null && poolBeside && list.displayMode != TierListDisplayMode.FLAT_RANKED) {
                    PoolColumn(
                        pool = pool,
                        openAtStart = actions.openPoolAtStart,
                        onAddClick = onAddClick,
                        onGenerateClick = onGenerateClick,
                        dragController = dragController,
                        onMoveItem = moveOnBoard,
                        onDeleteItem = deleteAndAnnounce,
                        onDoubleTap = { itemId -> chooserItemId = itemId },
                        readOnly = readOnly,
                        canAddCards = canAddCards,
                        roomy = !short,
                        indexBeside = indexBeside,
                        note = poolNote?.let { note -> { note(barMode ?: BoardBar.Beside) } },
                        side = actions.poolSide,
                        oneByOnePanel = oneByOnePanel,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(POOL_COLUMN_MARGIN),
                    )
                }
            }
        }

        CompositionLocalProvider(
            LocalTierRowDensity provides rowDensity,
            LocalAddedPoolCard provides added,
            LocalCardPicking provides picking,
            LocalTierPlacing provides placing,
            LocalReturnToPool provides if (tapPicked != null && pool != null && pool.items.none { it.id == tapPicked }) {
                { tapPlacing.place(list, pool.id) }
            } else {
                null
            },
        ) {
            if (short) {
                // The inset stays with the screen; the bar slides under it and back.
                ScrollAwayHeader(header = bar, modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                    board(Modifier.fillMaxSize())
                }
            } else {
                Column(Modifier.fillMaxSize().then(if (ownTwoStorey && !readerBar) Modifier.nestedScroll(ownBarScroll.nestedScrollConnection) else Modifier)) {
                    bar()
                    // Under the bar, never over it: the bar carries the status-bar
                    // inset, so anything placed above it sits beneath the clock.
                    // A tablet's taller bar has already said it.
                    if (!ownTwoStorey && readerSubline == null) readerAuthor?.invoke()
                    if (readerSubline == null) belowTopBar?.invoke()
                    board(Modifier.weight(1f))
                }
            }
        }

        // A pool beside the rows or docked under them carries the trash in its
        // head while a card is lifted; only the phone's strip needs it floating.
        val trashInPool = pool != null && (poolBeside || docked) && list.displayMode != TierListDisplayMode.FLAT_RANKED
        if (dragController.isDragging || dragController.returning != null) {
            if (!readOnly && !trashInPool && dragController.isDragging) {
                // The trash sits at the edge of the board a finger is dragging
                // over, not at the edge of the window it is floating in.
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxHeight()
                        .atMost(ContentWidth.Board),
                ) {
                    TrashTarget(
                        dragController = dragController,
                        poolTierId = pool?.id,
                        modifier = Modifier.align(Alignment.TopEnd),
                    )
                }
            }
            FloatingDragTile(dragController)
        }

        val poolTop = pool?.id?.takeUnless { poolBeside }?.let { dragController.tierBounds(it)?.top }

        RowChangeTick(dragController)
        val bottomGap = if (poolTop != null) {
            (maxHeight - with(density) { poolTop.toDp() }) + 16.dp
        } else {
            16.dp
        }

        DeletedItemSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .then(if (poolTop == null) Modifier.navigationBarsPadding() else Modifier)
                .padding(start = 16.dp, end = 16.dp, bottom = bottomGap),
        )
    }

    if (liveSheet) {
        val publishedId = list.publishedId
        LiveSheet(
            section = list.category?.let { sectionLabel(it) }.orEmpty(),
            link = publishedId?.let(::publishedListLink),
            awaitingApproval = liveAwaitingApproval,
            pushAsk = actions.pushAsk,
            calls = LiveSheetCalls(
                onShare = { shareLink(list) },
                onCopy = { publishedId?.let(copyLink) },
                onImage = { share(list) },
                onOpen = viewPublished?.let { open ->
                    {
                        liveSheet = false
                        open()
                    }
                },
                onDone = { liveSheet = false },
            ),
        )
    }

    val chosenId = chooserItemId
    val currentTier = chosenId?.let { id -> list.tiers.firstOrNull { tier -> tier.items.any { it.id == id } } }
    val chosenItem = currentTier?.items?.firstOrNull { it.id == chosenId }
    if (chosenId != null && currentTier != null && chosenItem != null) {
        MoveItemSheet(
            item = chosenItem,
            currentTierId = currentTier.id,
            rankedTiers = rankedTiers,
            pool = pool,
            onMoveToTier = { toTierId, toPosition ->
                onMoveItem(chosenId, toTierId, toPosition)
                chooserItemId = null
            },
            onRemove = {
                deleteAndAnnounce(chosenId)
                chooserItemId = null
            },
            onDismiss = { chooserItemId = null },
            onAdjustPicture = actions.onAdjustPicture?.let { adjust ->
                {
                    adjust(chosenId)
                    chooserItemId = null
                }
            },
            onRename = actions.onRenameItem?.takeIf { !readOnly && onReaderMoreClick == null }?.let {
                {
                    renamingItemId = chosenId
                    chooserItemId = null
                }
            },
        )
    }

    val renaming = renamingItemId?.let { id -> list.tiers.firstNotNullOfOrNull { tier -> tier.items.firstOrNull { it.id == id } } }
    val renameItem = actions.onRenameItem
    if (renaming != null && renameItem != null) {
        RenameCardDialog(
            name = renaming.title,
            onDismiss = { renamingItemId = null },
            onSave = { name ->
                if (name != renaming.title) renameItem(renaming.id, name)
                renamingItemId = null
            },
        )
    }

    val editingTier = editingTierId?.let { id -> list.tiers.firstOrNull { it.id == id } }
    if (editingTier != null) {
        TierEditorSheet(
            initialTier = editingTier,
            onDismiss = { editingTierId = null },
            onSave = { label, caption, colorLight, colorDark ->
                onEditTier(editingTier.id, label, caption, colorLight, colorDark)
                editingTierId = null
            },
            actions = if (onReaderMoreClick != null) {
                actions.onAskToRemoveReaderTier?.let { ask ->
                    TierEditorActions(null, null, onRemove = {
                        editingTierId = null
                        ask(editingTier.id)
                    })
                }
            } else {
                tierEditorActions(
                    rankedTierIds = rankedTiers.map { it.id },
                    tierId = editingTier.id,
                    onReorderTiers = onReorderTiers,
                    onRemove = {
                        editingTierId = null
                        deleteTierAndAnnounce(editingTier.id)
                    },
                )
            },
        )
    }
}

/** Moves one place up or down, as dragging the band does; the ends have no move past them. */
internal fun tierEditorActions(
    rankedTierIds: List<Long>,
    tierId: Long,
    onReorderTiers: (List<Long>) -> Unit,
    onRemove: () -> Unit,
): TierEditorActions {
    val at = rankedTierIds.indexOf(tierId)
    fun moveTo(to: Int): (() -> Unit)? = if (at < 0 || to !in rankedTierIds.indices) {
        null
    } else {
        { onReorderTiers(rankedTierIds.toMutableList().apply { add(to, removeAt(at)) }) }
    }
    return TierEditorActions(onMoveUp = moveTo(at - 1), onMoveDown = moveTo(at + 1), onRemove = onRemove)
}

@TierYourLifeDevicePreviews
@Composable
private fun TierScreenLightPreview() = TierYourLifeTheme(false) {
    TierDetailScreenContent(state = TierDetailUiState.Success(previewTierList))
}

@TierYourLifeDevicePreviews
@Composable
private fun TierScreenDarkPreview() = TierYourLifeTheme(true) {
    TierDetailScreenContent(state = TierDetailUiState.Success(previewTierList))
}

@Preview(name = "Loading", device = "id:pixel_9", showBackground = true, showSystemUi = true)
@Composable
fun TierScreenLoadingPreview() {
    TierYourLifeTheme {
        TierDetailScreenContent(state = TierDetailUiState.Loading)
    }
}

@Preview(name = "Error", device = "id:pixel_9", showBackground = true, showSystemUi = true)
@Composable
fun TierScreenErrorPreview() {
    TierYourLifeTheme {
        TierDetailScreenContent(
            state = TierDetailUiState.NotFound,
        )
    }
}

private val DOCKED_BAR_HEIGHT = 64.dp
private val DOCKED_READER_BAR_HEIGHT = 72.dp

/** An enlarged pool can scroll while leaving at least one poster visible on a small phone. */
@Composable
private fun ReaderPoolViewport(tierRoom: Dp, content: @Composable () -> Unit) {
    if (tierRoom == 0.dp) {
        content()
        return
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val poolHeight = (maxHeight - tierRoom).coerceAtLeast(maxHeight / 2)
        Box(Modifier.heightIn(max = poolHeight).verticalScroll(rememberScrollState())) { content() }
    }
}

private data class CardLanding(val itemId: Long, val tierId: Long, val rowOffset: Int, val before: List<Tier>)

/** Brings [focusTierId]'s row into view the first time the board has it, and never again: after that the person scrolls. */
@Composable
private fun ScrollToTierOnce(state: LazyListState, tiers: List<Tier>, focusTierId: Long?) {
    var done by rememberSaveable(focusTierId) { mutableStateOf(focusTierId == null) }
    val index = tiers.indexOfFirst { it.id == focusTierId }
    LaunchedEffect(index, done) {
        if (!done && index >= 0) {
            state.scrollToItem(index)
            done = true
        }
    }
}

/** A tick under the finger each time a lifted card crosses into another row; the lift itself already had one. */
@Composable
private fun RowChangeTick(dragController: TierDragController) {
    val haptic = LocalHapticFeedback.current
    val last = remember { arrayOfNulls<Long>(1) }
    val hovered = dragController.hoveredTierId
    val lifted = dragController.draggedPayload != null
    LaunchedEffect(hovered, lifted) {
        val before = last[0]
        val crossed = before != null && before != hovered
        if (lifted && hovered != null && crossed) {
            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
        last[0] = if (lifted) hovered else null
    }
}

/** Back, Play and the overflow, the bar's padding, and a few letters of the title. */
private val BAR_BESIDE_PUBLISH = 48.dp * 3 + 16.dp + 56.dp

private fun publishButton(list: TierList, actions: TierDetailActions, narrow: Boolean, room: Dp): PublishButton? {
    val onPublish = actions.onPublish ?: return null
    // Out and as sent: for a moment after an Update the button says how it went, then gives way to Share.
    val done = actions.updateDone?.takeIf { !actions.publishing && !actions.publishedIsBehind && list.isPublic }
    val kind = publishingOf(list, actions.publishedIsBehind) ?: Publishing.Update.takeIf { done != null } ?: return null
    return PublishButton(
        kind = kind,
        primary = everyCardPlaced(list),
        narrow = narrow,
        room = room,
        busy = actions.publishing,
        onClick = { onPublish(kind) },
        waiting = actions.waitingForConnection,
        done = done,
        changedElsewhere = actions.changedElsewhere && kind == Publishing.Update,
    )
}

/** Beside the counts, an Update others see only after a check, as the website says it (QA 15.12, N2). */
@Composable
internal fun withReview(counts: String, review: UpdateReview?): String =
    if (review == UpdateReview.Waiting) stringResource(R.string.board_header_counts, counts, stringResource(R.string.update_under_review_short)) else counts
