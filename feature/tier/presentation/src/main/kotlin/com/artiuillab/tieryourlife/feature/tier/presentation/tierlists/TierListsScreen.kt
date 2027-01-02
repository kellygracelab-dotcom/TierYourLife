package com.artiuillab.tieryourlife.feature.tier.presentation.tierlists

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.BarredScreen
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.layout.currentWindowShape
import com.artiuillab.tieryourlife.core.theme.layout.isShortWindow
import com.artiuillab.tieryourlife.core.theme.layout.systemBarsContentPadding
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.core.theme.preview.TierYourLifeDevicePreviews
import com.artiuillab.tieryourlife.core.theme.ui.DeletedItemSnackbarHost
import com.artiuillab.tieryourlife.core.theme.ui.HomeTopBar
import com.artiuillab.tieryourlife.core.theme.ui.IgdbLine
import com.artiuillab.tieryourlife.core.theme.ui.PlusIcon
import com.artiuillab.tieryourlife.core.theme.ui.SearchOffIcon
import com.artiuillab.tieryourlife.core.theme.ui.SearchTopBar
import com.artiuillab.tieryourlife.core.theme.ui.SectionLabel
import com.artiuillab.tieryourlife.core.theme.ui.rememberArrival
import com.artiuillab.tieryourlife.core.theme.ui.text
import com.artiuillab.tieryourlife.feature.tier.board.common.labelRes
import com.artiuillab.tieryourlife.feature.tier.domain.lists.BoardFilters
import com.artiuillab.tieryourlife.feature.tier.domain.lists.BoardSort
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListSummary
import com.artiuillab.tieryourlife.feature.tier.domain.sync.PictureRestore
import com.artiuillab.tieryourlife.feature.tier.presentation.R
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components.BoardControlsRow
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components.BoardFiltersSheet
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components.BoardTile
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components.ConflictBanner
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components.ContinueBlock
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components.HomeEmptyState
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components.HomeHeader
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components.ListRename
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components.LocalListRename
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components.LocalOnlyNotice
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components.PrefetchTilesAhead
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components.RestoringPictures
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components.SearchResultRow
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components.SelectionTopBar
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components.TILE_GAP
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components.TILE_MIN_WIDTH
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components.TierListCard
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components.homeSummary
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components.previewTierLists
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components.rememberShownWhileScrollingUp
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components.rememberTileLines
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

/**
 * This phone's own boards: the half of the home screen that is yours. [tabs]
 * is the row that switches halves, drawn under the bar by whichever half is on
 * screen; the home screen passes nothing on a window whose rail does that job.
 */
@Composable
fun TierListsScreen(
    /** From the rail's button. A flag in the route rather than a callback: the rail sits above every screen and cannot reach into this one. */
    makeBoard: Boolean = false,
    onTierListClick: (Long) -> Unit,
    onSettingsClick: () -> Unit,
    onSignInClick: () -> Unit,
    onNewListCreated: (Long, Boolean) -> Unit,
    tabs: @Composable () -> Unit = {},
    /** Someone else's list begun here, opened where it was left, with its game when [resumeGame]. */
    onContinueStarted: (listId: String, resumeGame: Boolean) -> Unit = { _, _ -> },
    /** "Try it" on the ready list a newcomer is offered: opened to be ranked. */
    onTryReadyList: (listId: String, title: String, cards: Int) -> Unit = { _, _, _ -> },
    /** The way from an empty Your lists to the other half. */
    onMoreLists: () -> Unit = {},
    /** From the home screen, which outlives a tab switch; null when this screen stands alone. */
    arrival: Any? = null,
    viewModel: TierListsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val openCreated: (Long) -> Unit = { id -> onNewListCreated(id, viewModel.isFirstBoard(id)) }
    val defaultListTitle = stringResource(R.string.default_tier_list_title)
    // Letters alone: a caption says what the tier means for this board, and a
    // new board does not know yet.
    val defaultTierCaptions = emptyList<String>()
    val ownArrival = rememberArrival()
    val arrivedWith = arrival ?: ownArrival
    LaunchedEffect(arrivedWith) { arrivedWith?.let(viewModel::onArrival) }
    // Remembered: coming back from the new board re-enters this composition
    // with the arrival still saying it wanted one.
    var boardMade by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (makeBoard && !boardMade) {
            boardMade = true
            viewModel.createTierList(defaultListTitle, defaultTierCaptions, openCreated, draft = true)
        }
    }

    TierListsScreenContent(
        state = state,
        onTierListClick = onTierListClick,
        onSettingsClick = onSettingsClick,
        onSignInClick = onSignInClick,
        onDismissSignInOffer = viewModel::dismissSignInOffer,
        onDismissConflictNotice = viewModel::dismissConflictNotice,
        onSearchClick = viewModel::enterSearch,
        onSearchQueryChange = viewModel::updateSearchQuery,
        onCloseSearch = viewModel::exitSearch,
        onLongPressCard = viewModel::enterSelection,
        onToggleSelected = viewModel::toggleSelection,
        onCloseSelection = viewModel::exitSelection,
        onDeleteLists = viewModel::deleteTierLists,
        onUndoDelete = viewModel::restoreTierLists,
        onCreateList = { viewModel.createTierList(defaultListTitle, defaultTierCaptions, openCreated, draft = true) },
        onCreateNamedList = { title, section -> viewModel.createTierList(title, defaultTierCaptions, openCreated, section = section) },
        onToggleView = viewModel::toggleBoardsAsPictures,
        onSelectBoardSort = viewModel::selectBoardSort,
        onApplyBoardFilters = viewModel::applyBoardFilters,
        onToggleFavourite = viewModel::toggleFavourite,
        onFavouriteSelected = viewModel::favouriteSelected,
        onRenameList = viewModel::renameList,
        userMessages = viewModel.userMessages,
        tabs = tabs,
        picturesOnWifiOnly = viewModel::picturesOnWifiOnly,
        onContinueStarted = onContinueStarted,
        onTryReadyList = onTryReadyList,
        onMoreLists = onMoreLists,
        onDiscardStarted = viewModel::discardStarted,
        onUndoDiscardStarted = viewModel::undoDiscardStarted,
        updatedElsewhere = viewModel.updatedElsewhere,
    )
}

/** Public, like the other stateless screens: the app is composed one module up and must be drawable without a view model. */
@Composable
fun TierListsScreenContent(
    state: TierListsUiState,
    onTierListClick: (Long) -> Unit,
    onSettingsClick: () -> Unit = {},
    onSignInClick: () -> Unit = {},
    onDismissSignInOffer: () -> Unit = {},
    onDismissConflictNotice: (String) -> Unit = {},
    onSearchClick: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    onCloseSearch: () -> Unit = {},
    onLongPressCard: (Long) -> Unit = {},
    onToggleSelected: (Long) -> Unit = {},
    onCloseSelection: () -> Unit = {},
    onDeleteLists: (List<Long>) -> Unit = {},
    onUndoDelete: (List<Long>) -> Unit = {},
    onCreateList: () -> Unit = {},
    onCreateNamedList: (title: String, category: String) -> Unit = { _, _ -> },
    onToggleView: () -> Unit = {},
    onSelectBoardSort: (BoardSort) -> Unit = {},
    onApplyBoardFilters: (BoardFilters) -> Unit = {},
    onToggleFavourite: (Long) -> Unit = {},
    onFavouriteSelected: (Set<Long>) -> Unit = {},
    onRenameList: (id: Long, title: String) -> Unit = { _, _ -> },
    userMessages: Flow<UserMessage> = emptyFlow(),
    tabs: @Composable () -> Unit = {},
    /** Null draws without fetching any pictures ahead, as a test or a preview should. */
    picturesOnWifiOnly: (() -> Boolean)? = null,
    onContinueStarted: (listId: String, resumeGame: Boolean) -> Unit = { _, _ -> },
    onTryReadyList: (listId: String, title: String, cards: Int) -> Unit = { _, _, _ -> },
    /** The way from an empty Your lists to the other half. */
    onMoreLists: () -> Unit = {},
    onDiscardStarted: (listId: String) -> Unit = {},
    onUndoDiscardStarted: () -> Unit = {},
    updatedElsewhere: Flow<Unit> = emptyFlow(),
) {
    val success = state as? TierListsUiState.Success
    val mode = success?.mode ?: HomeMode.Browsing
    val lists = success?.lists.orEmpty()
    val totalListCount = success?.totalListCount ?: 0
    val rankedCount = success?.rankedCount ?: 0
    val publicCount = success?.publicCount ?: 0
    val localOnly = success?.localOnly ?: LocalOnly.Unknown
    val restoringPictures = success?.restoringPictures ?: PictureRestore.Progress.Idle
    val conflict = success?.conflict
    val asPictures = success?.asPictures ?: false
    val boardSort = success?.boardSort ?: BoardSort.Newest
    val boardFilters = success?.boardFilters ?: BoardFilters()
    val favourites = success?.favourites.orEmpty()
    val grouped = success?.grouped ?: false
    val started = success?.started.orEmpty()
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    var renamingId by rememberSaveable { mutableStateOf<Long?>(null) }
    val hasRail = currentWindowShape.hasRail
    // Out here, so closing a search finds the boards where they were left.
    val boardsScroll = rememberLazyGridState()
    if (picturesOnWifiOnly != null && asPictures && mode == HomeMode.Browsing) {
        val tiles = remember(favourites, lists) { favourites.map { starredKey(it.id) to it } + lists.map { it.id to it } }
        PrefetchTilesAhead(boardsScroll, tiles, picturesOnWifiOnly)
    }

    BackHandler(enabled = mode !is HomeMode.Browsing) {
        when (mode) {
            is HomeMode.Searching -> onCloseSearch()
            is HomeMode.Selecting -> onCloseSelection()
            HomeMode.Browsing -> Unit
        }
    }

    val resources = LocalResources.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val undoLabel = stringResource(R.string.action_undo)
    val actionFailedMessage = stringResource(ThemeR.string.snack_action_failed)
    val stillPublicMessage = stringResource(ThemeR.string.snack_published_list_still_public)
    val underReviewMessage = stringResource(ThemeR.string.snack_published_under_review)

    LaunchedEffect(Unit) {
        userMessages.collect { message ->
            snackbarHostState.showSnackbar(
                when (message) {
                    // Published is said on the board it went out from, never here.
                    UserMessage.ActionFailed, UserMessage.TargetIsStaff, UserMessage.ReportsToday, UserMessage.UploadsToday, is UserMessage.PicturesDropped, is UserMessage.Published,
                    UserMessage.StillUpdating, UserMessage.CouldNotUpdate, UserMessage.CouldNotCheck, UserMessage.BackupNotAllHere, UserMessage.ThoughtsChosenElsewhere,
                    -> actionFailedMessage
                    UserMessage.PublishedListStillPublic -> stillPublicMessage
                    UserMessage.PublishedUnderReview -> underReviewMessage
                    is UserMessage.BoardFull -> message.text(resources)
                },
            )
        }
    }

    val deleteAndAnnounce: (List<Long>) -> Unit = { ids ->
        onDeleteLists(ids)
        snackbarHostState.currentSnackbarData?.dismiss()
        coroutineScope.launch {
            // Deleting takes the public copy down too, and Undo does not put it back up.
            val anyPublic = lists.any { it.id in ids && it.isPublic }
            val said = if (anyPublic) R.plurals.snack_lists_deleted_and_taken_down else R.plurals.snack_lists_deleted
            val message = resources.getQuantityString(said, ids.size, ids.size)
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) {
                onUndoDelete(ids)
            }
        }
    }

    val discardedMessage = stringResource(R.string.started_discarded)
    val updatedElsewhereMessage = stringResource(R.string.started_updated_elsewhere)
    LaunchedEffect(Unit) {
        updatedElsewhere.collect { snackbarHostState.showSnackbar(updatedElsewhereMessage) }
    }
    val discardAndAnnounce: (StartedList) -> Unit = { list ->
        onDiscardStarted(list.listId)
        snackbarHostState.currentSnackbarData?.dismiss()
        coroutineScope.launch {
            val result = snackbarHostState.showSnackbar(message = discardedMessage, actionLabel = undoLabel, duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) onUndoDiscardStarted()
        }
    }
    // Not while searching or choosing boards to delete: those are about one's own.
    val continuing: (@Composable () -> Unit)? = started.takeIf { it.isNotEmpty() && mode == HomeMode.Browsing }?.let { begun ->
        { ContinueBlock(begun, onContinue = { list, resume -> onContinueStarted(list.listId, resume) }, onDiscard = discardAndAnnounce) }
    }

    val showsEmptyState = state is TierListsUiState.Success &&
        !state.listsOnTheirWay &&
        mode !is HomeMode.Searching &&
        totalListCount == 0

    val short = isShortWindow
    val keyboardUp = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    // The first thing that scrolls, never pinned: the counts where the bar
    // has no room for them, the lists begun, then what orders and narrows the
    // boards, right above them as on the site. Nothing to order or narrow
    // until there is more than one board.
    val top: @Composable () -> Unit = {
        Column {
            val controls = totalListCount > 1
            if (!short && !controls) HomeHeader(totalListCount = totalListCount, rankedCount = rankedCount, publicCount = publicCount)
            if (continuing != null) {
                Box(Modifier.padding(top = 8.dp, bottom = 4.dp).widthIn(max = ContentWidth.Reading)) { continuing() }
            }
            if (controls) {
                BoardControlsRow(
                    summary = if (short) null else homeSummary(totalListCount, rankedCount, publicCount),
                    sort = boardSort,
                    filters = boardFilters,
                    asPictures = asPictures,
                    onSelectSort = onSelectBoardSort,
                    onOpenFilters = { filtersOpen = true },
                    onClearCategory = { onApplyBoardFilters(boardFilters.copy(category = null)) },
                    onClearPublished = { onApplyBoardFilters(boardFilters.copy(published = null)) },
                    onToggleView = onToggleView,
                    horizontalPadding = 0.dp,
                )
            }
        }
    }

    val rename = renamingId?.let { id ->
        ListRename(id) { name ->
            renamingId = null
            if (name != null) onRenameList(id, name)
        }
    }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Box(modifier = Modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalListRename provides rename) {
            BarredScreen(
                // Held while it is in use: the count being acted on, or the field
                // while the keyboard is up. Typed and put away, the field leaves
                // with the results like any bar in a short window.
                compact = short,
                pinned = mode is HomeMode.Selecting || (mode is HomeMode.Searching && keyboardUp),
                bar = {
                    Column {
                        when (mode) {
                            is HomeMode.Searching -> SearchTopBar(
                                query = mode.query,
                                onQueryChange = onSearchQueryChange,
                                onClose = onCloseSearch,
                                contentMax = ContentWidth.Board,
                                statusBarPadding = false,
                                compact = short,
                            )

                            is HomeMode.Selecting -> SelectionTopBar(
                                count = mode.selectedIds.size,
                                allFavourites = (favourites + lists).filter { it.id in mode.selectedIds }.all { it.favouritedAt != null },
                                onFavourite = { onFavouriteSelected(mode.selectedIds) },
                                onClose = onCloseSelection,
                                onDelete = { deleteAndAnnounce(mode.selectedIds.toList()) },
                                onRename = mode.selectedIds.singleOrNull()?.let { id ->
                                    {
                                        renamingId = id
                                        onCloseSelection()
                                    }
                                },
                            )

                            HomeMode.Browsing -> HomeTopBar(
                                onSearchClick = onSearchClick,
                                // Promoted into the rail where there is one.
                                onSettingsClick = onSettingsClick.takeUnless { hasRail },
                                // The rail names the app already; the bar names the half.
                                title = if (hasRail) {
                                    stringResource(ThemeR.string.tier_lists_title)
                                } else {
                                    stringResource(ThemeR.string.app_name_display)
                                },
                                count = homeSummary(totalListCount, rankedCount, publicCount).takeIf { short && totalListCount > 0 },
                                contentMax = ContentWidth.Board,
                                statusBarPadding = false,
                            )
                        }

                        // Under the bar, above the tabs: it is about everything below it.
                        RestoringPictures(restoringPictures)

                        if (mode !is HomeMode.Searching) tabs()
                    }
                },
            ) {
                when (state) {
                    TierListsUiState.Loading -> ListsLoading()

                    TierListsUiState.Error -> Text(
                        text = stringResource(R.string.tier_lists_load_error),
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    is TierListsUiState.Success -> when {
                        mode is HomeMode.Searching -> SearchResults(
                            lists = lists,
                            query = mode.query,
                            asPictures = asPictures,
                            onTierListClick = onTierListClick,
                            onToggleFavourite = onToggleFavourite,
                        )

                        state.listsOnTheirWay -> Column {
                            if (continuing != null) {
                                Box(Modifier.padding(horizontal = 16.dp).widthIn(max = ContentWidth.Reading)) { continuing() }
                            }
                            ListsLoading(Modifier.weight(1f))
                        }

                        totalListCount == 0 && continuing != null -> Column {
                            Box(Modifier.padding(horizontal = 16.dp).widthIn(max = ContentWidth.Reading)) { continuing() }
                            HomeEmptyState(
                                onCreateNamedList = onCreateNamedList,
                                onCreateList = onCreateList,
                                modifier = Modifier.weight(1f),
                                offersReadyList = false,
                            )
                        }

                        totalListCount == 0 -> HomeEmptyState(
                            onCreateNamedList = onCreateNamedList,
                            onCreateList = onCreateList,
                            onTryReadyList = onTryReadyList,
                            onMoreLists = onMoreLists,
                        )

                        else -> HomeContent(
                            top = top,
                            scroll = boardsScroll,
                            lists = lists,
                            boardCount = totalListCount,
                            asPictures = asPictures,
                            favourites = favourites,
                            grouped = grouped,
                            onToggleFavourite = onToggleFavourite,
                            mode = mode,
                            localOnly = localOnly,
                            conflict = conflict,
                            onTierListClick = onTierListClick,
                            onLongPressCard = onLongPressCard,
                            onToggleSelected = onToggleSelected,
                            onSignInClick = onSignInClick,
                            onDismissSignInOffer = onDismissSignInOffer,
                            onDismissConflictNotice = onDismissConflictNotice,
                        )
                    }
                }
            }
            }

            // The button moved into the rail; an empty screen draws its own, with room kept for it.
            val noListsShown = showsEmptyState || state is TierListsUiState.Loading
            if (mode == HomeMode.Browsing && !hasRail && !noListsShown) {
                val newListDescription = stringResource(R.string.cd_new_list)
                AnimatedVisibility(
                    visible = rememberShownWhileScrollingUp(boardsScroll),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(16.dp),
                    enter = scaleIn() + fadeIn(),
                    exit = scaleOut() + fadeOut(),
                ) {
                    FloatingActionButton(
                        onClick = onCreateList,
                        modifier = Modifier
                            .semantics { contentDescription = newListDescription }
                            .testTag(TierListsTestTags.FAB)
                            .size(56.dp),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        PlusIcon(24.dp, MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }

            if (filtersOpen) {
                BoardFiltersSheet(
                    filters = boardFilters,
                    onFilters = onApplyBoardFilters,
                    onDismiss = { filtersOpen = false },
                    filedUnder = success?.filedUnder.orEmpty(),
                )
            }

            DeletedItemSnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 88.dp),
            )
        }
    }
}

@Composable
private fun ListsLoading(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.testTag(TierListsTestTags.LOADING))
    }
}

@Composable
private fun HomeContent(
    top: @Composable () -> Unit,
    scroll: LazyGridState,
    lists: List<TierListSummary>,
    /** Every board on the phone, starred or filtered out too: they all live only here. */
    boardCount: Int,
    asPictures: Boolean,
    favourites: List<TierListSummary>,
    grouped: Boolean,
    onToggleFavourite: (Long) -> Unit,
    mode: HomeMode,
    localOnly: LocalOnly,
    conflict: TierListSummary?,
    onTierListClick: (Long) -> Unit,
    onLongPressCard: (Long) -> Unit,
    onToggleSelected: (Long) -> Unit,
    onSignInClick: () -> Unit,
    onDismissSignInOffer: () -> Unit,
    onDismissConflictNotice: (String) -> Unit,
) {
    val isSelecting = mode is HomeMode.Selecting
    val selectedIds = (mode as? HomeMode.Selecting)?.selectedIds.orEmpty()
    val here = localOnly as? LocalOnly.Here

    if (asPictures) {
        BoardTiles(
            top = top,
            scroll = scroll,
            lists = lists,
            boardCount = boardCount,
            favourites = favourites,
            grouped = grouped,
            onToggleFavourite = onToggleFavourite,
            here = here,
            conflict = conflict?.takeUnless { isSelecting },
            isSelecting = isSelecting,
            selectedIds = selectedIds,
            onTierListClick = onTierListClick,
            onLongPressCard = onLongPressCard,
            onToggleSelected = onToggleSelected,
            onSignInClick = onSignInClick,
            onDismissSignInOffer = onDismissSignInOffer,
            onDismissConflictNotice = onDismissConflictNotice,
        )
        return
    }

    BoardsGrid(columns = GridCells.Adaptive(ROW_MIN_WIDTH), scroll = scroll) {
        wide("top") { top() }
        // Above the boards and above the sign-in offer: two copies of one
        // board is news. Hidden while selecting: two sets of buttons is one too many.
        if (conflict != null && !isSelecting) {
            wide("conflict-banner") {
                Box(Modifier.widthIn(max = ContentWidth.Reading)) {
                    ConflictBanner(
                        title = conflict.title,
                        onGotIt = { onDismissConflictNotice(conflict.title) },
                    )
                }
            }
        }
        if (here != null) {
            wide("local-only-notice") {
                Box(Modifier.widthIn(max = ContentWidth.Reading)) {
                    LocalOnlyNotice(
                        boardCount = boardCount,
                        offerSignIn = here.offerSignIn && !isSelecting,
                        onSignIn = onSignInClick,
                        onDismiss = onDismissSignInOffer,
                    )
                }
            }
        }
        if (grouped) {
            wide("favourites-heading") {
                GroupHeading(R.string.lists_group_favourites, TierListsTestTags.FAVOURITES_HEADING)
            }
            items(favourites, key = { starredKey(it.id) }) { list ->
                BoardRow(
                    list = list,
                    isSelecting = isSelecting,
                    isSelected = list.id in selectedIds,
                    onTierListClick = onTierListClick,
                    onLongPressCard = onLongPressCard,
                    onToggleSelected = onToggleSelected,
                    onToggleFavourite = onToggleFavourite,
                )
            }
            wide("others-heading") {
                GroupHeading(R.string.lists_group_others, TierListsTestTags.OTHERS_HEADING)
            }
        }
        items(lists, key = { it.id }) { list ->
            BoardRow(
                list = list,
                isSelecting = isSelecting,
                isSelected = list.id in selectedIds,
                onTierListClick = onTierListClick,
                onLongPressCard = onLongPressCard,
                onToggleSelected = onToggleSelected,
                onToggleFavourite = onToggleFavourite,
            )
        }
        igdbFoot(favourites + lists)
    }
}

/** A row of boards needs this much to keep its title and counts readable; wider windows fit two or three side by side. */
private val ROW_MIN_WIDTH = 320.dp

/**
 * The boards' column: at most [ContentWidth.Board] with its 16dp margins,
 * centred, the bar standing on the same one. Padded rather than capped, so a
 * finger in the margin of a tablet still scrolls the boards.
 */
@Composable
private fun BoardsGrid(
    columns: GridCells,
    scroll: LazyGridState = rememberLazyGridState(),
    aboveKeyboard: Boolean = false,
    content: LazyGridScope.(width: Dp) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val side = max(SIDE_MARGIN, (maxWidth - ContentWidth.Board) / 2 + SIDE_MARGIN)
        LazyVerticalGrid(
            columns = columns,
            modifier = Modifier.fillMaxSize().testTag(TierListsTestTags.LISTS),
            state = scroll,
            // Room for the new-list button while browsing; a search has none to clear.
            contentPadding = systemBarsContentPadding(
                start = side,
                end = side,
                bottom = if (aboveKeyboard) SIDE_MARGIN else 96.dp,
                aboveKeyboard = aboveKeyboard,
            ),
            horizontalArrangement = Arrangement.spacedBy(TILE_GAP),
            verticalArrangement = Arrangement.spacedBy(TILE_GAP),
        ) { content(maxWidth - side * 2) }
    }
}

private val SIDE_MARGIN = 16.dp

/** One item across the whole column: headings, notices, the controls. */
private fun LazyGridScope.wide(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

/** IGDB's line after the last board, while one of those shown has its games. */
private fun LazyGridScope.igdbFoot(shown: List<TierListSummary>) {
    if (shown.any { it.hasIgdbGames }) wide("igdb") { IgdbLine(centred = true) }
}

/** The same boards as pictures. Notices span the grid: one the width of a tile reads as being about that tile. */
@Composable
private fun BoardTiles(
    top: @Composable () -> Unit,
    scroll: LazyGridState = rememberLazyGridState(),
    aboveKeyboard: Boolean = false,
    lists: List<TierListSummary>,
    boardCount: Int = lists.size,
    favourites: List<TierListSummary>,
    grouped: Boolean,
    onToggleFavourite: (Long) -> Unit,
    here: LocalOnly.Here?,
    conflict: TierListSummary?,
    isSelecting: Boolean,
    selectedIds: Set<Long>,
    onTierListClick: (Long) -> Unit,
    onLongPressCard: (Long) -> Unit,
    onToggleSelected: (Long) -> Unit,
    onSignInClick: () -> Unit,
    onDismissSignInOffer: () -> Unit,
    onDismissConflictNotice: (String) -> Unit,
) {
    val lines = rememberTileLines()
    BoardsGrid(columns = GridCells.Adaptive(minSize = TILE_MIN_WIDTH), scroll = scroll, aboveKeyboard = aboveKeyboard) { width ->
        wide("top") { top() }
        if (conflict != null) {
            item(key = "conflict-banner", span = { GridItemSpan(maxLineSpan) }) {
                ConflictBanner(
                    title = conflict.title,
                    onGotIt = { onDismissConflictNotice(conflict.title) },
                )
            }
        }
        if (here != null) {
            item(key = "local-only-notice", span = { GridItemSpan(maxLineSpan) }) {
                LocalOnlyNotice(
                    boardCount = boardCount,
                    offerSignIn = here.offerSignIn && !isSelecting,
                    onSignIn = onSignInClick,
                    onDismiss = onDismissSignInOffer,
                )
            }
        }
        if (grouped) {
            item(key = "favourites-heading", span = { GridItemSpan(maxLineSpan) }) {
                GroupHeading(R.string.lists_group_favourites, TierListsTestTags.FAVOURITES_HEADING)
            }
            itemsIndexed(favourites, key = { _, list -> starredKey(list.id) }) { index, list ->
                BoardTile(
                    list = list,
                    titleLines = lines.inRowOf(index, favourites, width),
                    onClick = { if (isSelecting) onToggleSelected(list.id) else onTierListClick(list.id) },
                    onLongClick = { if (!isSelecting) onLongPressCard(list.id) },
                    selectionMode = isSelecting,
                    selected = list.id in selectedIds,
                    onToggleFavourite = { onToggleFavourite(list.id) },
                )
            }
            item(key = "others-heading", span = { GridItemSpan(maxLineSpan) }) {
                GroupHeading(R.string.lists_group_others, TierListsTestTags.OTHERS_HEADING)
            }
        }
        itemsIndexed(lists, key = { _, list -> list.id }) { index, list ->
            BoardTile(
                list = list,
                titleLines = lines.inRowOf(index, lists, width),
                onClick = { if (isSelecting) onToggleSelected(list.id) else onTierListClick(list.id) },
                onLongClick = { if (!isSelecting) onLongPressCard(list.id) },
                selectionMode = isSelecting,
                selected = list.id in selectedIds,
                onToggleFavourite = { onToggleFavourite(list.id) },
            )
        }
        igdbFoot(favourites + lists)
    }
}

@Composable
private fun SearchResults(
    lists: List<TierListSummary>,
    query: String,
    asPictures: Boolean,
    onTierListClick: (Long) -> Unit,
    onToggleFavourite: (Long) -> Unit,
) {
    if (lists.isEmpty()) {
        HomeEmptyStateLayout(
            icon = { SearchOffIcon(28.dp, MaterialTheme.colorScheme.outline) },
            title = stringResource(R.string.search_no_results_title, query),
            body = stringResource(R.string.search_no_results_body),
            bottomOffset = 120.dp,
            testTag = TierListsTestTags.SEARCH_NO_RESULTS,
        )
        return
    }

    // The first line of the results' own column, so it stands over what it
    // counts, and says what was searched: a list's name, not what is in it.
    val count: @Composable () -> Unit = {
        Text(
            text = pluralStringResource(R.plurals.search_results_count, lists.size, lists.size) +
                " · " + stringResource(R.string.search_names_only),
            modifier = Modifier
                .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 6.dp)
                .testTag(TierListsTestTags.SEARCH_RESULTS_COUNT),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    run {
        // Pictures stay pictures: searching narrows, it does not change what
        // a board looks like. Rows tighten to two lines (§2.3), the name first.
        if (asPictures) {
            BoardTiles(
                top = count,
                aboveKeyboard = true,
                lists = lists,
                favourites = emptyList(),
                grouped = false,
                onToggleFavourite = onToggleFavourite,
                here = null,
                conflict = null,
                isSelecting = false,
                selectedIds = emptySet(),
                onTierListClick = onTierListClick,
                onLongPressCard = {},
                onToggleSelected = {},
                onSignInClick = {},
                onDismissSignInOffer = {},
                onDismissConflictNotice = {},
            )
            return
        }

        BoardsGrid(columns = GridCells.Adaptive(ROW_MIN_WIDTH), aboveKeyboard = true) {
            wide("count") { count() }
            items(lists, key = { it.id }) { list ->
                SearchResultRow(list = list, onClick = { onTierListClick(list.id) })
            }
            igdbFoot(lists)
        }
    }
}

@Composable
private fun HomeEmptyStateLayout(
    icon: @Composable () -> Unit,
    title: String,
    body: String,
    bottomOffset: Dp,
    testTag: String,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(bottom = bottomOffset)
                .widthIn(max = 264.dp)
                .padding(horizontal = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow, CircleShape),
                contentAlignment = Alignment.Center,
            ) { icon() }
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
        }
    }
}

@TierYourLifeDevicePreviews
@Composable
private fun TierListsLightPreview() = TierYourLifeTheme(false) {
    TierListsScreenContent(
        state = TierListsUiState.Success(previewTierLists, previewTierLists.size, 24),
        onTierListClick = {},
    )
}

@TierYourLifeDevicePreviews
@Composable
private fun TierListsDarkPreview() = TierYourLifeTheme(true) {
    TierListsScreenContent(
        state = TierListsUiState.Success(previewTierLists, previewTierLists.size, 24),
        onTierListClick = {},
    )
}

@TierYourLifeDevicePreviews
@Composable
private fun TierListsEmptyPreview() = TierYourLifeTheme(false) {
    TierListsScreenContent(
        state = TierListsUiState.Success(emptyList(), 0, 0),
        onTierListClick = {},
    )
}

/** A starred board appears in its own group, so its key has to differ. */
private fun starredKey(id: Long): String = "starred-$id"

/**
 * Without headings the top cards read as the newest, and the sort control
 * above says so: switch to Oldest, same cards on top, sort looks broken.
 */
@Composable
private fun GroupHeading(@StringRes labelRes: Int, testTag: String) {
    // A section heading as everywhere else: caps and the quiet colour (Codex review 22.12, point 3; Designer).
    SectionLabel(
        text = stringResource(labelRes),
        modifier = Modifier
            .padding(bottom = 2.dp)
            .testTag(testTag),
    )
}

@Composable
private fun BoardRow(
    list: TierListSummary,
    isSelecting: Boolean,
    isSelected: Boolean,
    onTierListClick: (Long) -> Unit,
    onLongPressCard: (Long) -> Unit,
    onToggleSelected: (Long) -> Unit,
    onToggleFavourite: (Long) -> Unit,
) {
    TierListCard(
        list = list,
        onClick = { if (isSelecting) onToggleSelected(list.id) else onTierListClick(list.id) },
        onLongClick = { if (!isSelecting) onLongPressCard(list.id) },
        selectionMode = isSelecting,
        selected = isSelected,
        onToggleFavourite = { onToggleFavourite(list.id) },
    )
}
