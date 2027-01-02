package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.layout.atMost
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.feature.community.domain.model.Ranking
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportReason
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.components.AuthorLine
import com.artiuillab.tieryourlife.feature.community.presentation.components.ListMarkChip
import com.artiuillab.tieryourlife.feature.community.presentation.components.OnFiled
import com.artiuillab.tieryourlife.feature.tier.board.BoardBar
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailActions
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailScreenContent
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.board.common.currentWordsTag
import com.artiuillab.tieryourlife.feature.tier.board.play.BoardPlay
import com.artiuillab.tieryourlife.feature.tier.board.play.NoPlay
import com.artiuillab.tieryourlife.feature.tier.board.play.PlayRankings
import com.artiuillab.tieryourlife.feature.tier.board.play.PlayRequest
import com.artiuillab.tieryourlife.feature.tier.board.share.KeepLinkCurrent
import com.artiuillab.tieryourlife.feature.tier.board.share.OwnLinkActions
import com.artiuillab.tieryourlife.feature.tier.board.share.PlacingOnScreen
import com.artiuillab.tieryourlife.feature.tier.board.share.ShowRankingSheet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

private const val PHASE_FADE_MILLIS = 220

@Composable
fun CommunityListScreen(
    onBack: () -> Unit,
    onOpenSaved: (Long) -> Unit,
    onAuthorClick: (uid: String, name: String, photoUrl: String?) -> Unit,
    onOpenList: (String) -> Unit = {},
    play: BoardPlay = NoPlay,
    onSignIn: () -> Unit = {},
    /** Google's own sheet at once, and back here: the window asking has said what the account is for. */
    onSignInAtOnce: () -> Unit = onSignIn,
    cardPicker: ReaderCardPicker? = null,
    onOpenBoard: (ListNotice.OpenBoard) -> Unit = { onOpenSaved(it.boardId) },
    /** Takes what to call once the person has gone back from this list. */
    whenLeftByBack: (() -> Unit) -> Unit = {},
    viewModel: CommunityListViewModel = hiltViewModel(),
    ownLinks: OwnLinkViewModel = hiltViewModel(),
) {
    val written by viewModel.state.collectAsStateWithLifecycle()
    val languageTag = currentWordsTag((written as? CommunityListUiState.Success)?.language)
    val state = remember(written, languageTag) { written.readIn(languageTag) }
    var playOpen by rememberSaveable { mutableStateOf(false) }
    var resumed by rememberSaveable { mutableStateOf(false) }
    var showRanking by rememberSaveable { mutableStateOf(false) }
    var shareAsked by rememberSaveable { mutableStateOf(false) }
    val loaded = state as? CommunityListUiState.Success
    // Their own list is played on their own board, not here; blank cards are not played at all.
    val playRequest = (state as? CommunityListUiState.Success)?.takeUnless { it.own || it.arriving }?.let { loaded ->
        remember(loaded.shown, loaded.mine, loaded.version, loaded.reader) {
            PlayRequest.someoneElses(viewModel.publishedId, loaded.version, shown = loaded.shown, mine = loaded.shown, owner = loaded.reader)
        }
    }

    LaunchedEffect(viewModel) { whenLeftByBack(viewModel.finishing::leftByBack) }

    // Once, and only when the page can play: Play's picker then offers the game that was put down.
    LaunchedEffect(playRequest != null) {
        if (viewModel.resumesGame && playRequest != null && !resumed) {
            resumed = true
            playOpen = true
        }
    }

    val own = (written as? CommunityListUiState.Success)?.takeUnless { it.own || it.arriving }
    key(own?.reader) {
        val placed = own?.let { PlacingOnScreen(it.mine, viewModel.progress.versionOf(it), it.changes, it.savedDraft) }
        KeepLinkCurrent(ownLinks.upkeep, viewModel.publishedId, placed, viewModel.progress::placing)
    }

    CommunityListScreenContent(
        state = state,
        onBack = onBack,
        onMoveItem = viewModel::moveItem,
        onSave = { viewModel.saveToMyLists(languageTag) },
        cardPicker = cardPicker,
        onPersonalEdit = viewModel.personalBoard::edit,
        onRetry = viewModel::load,
        preview = viewModel.preview,
        onOpenSaved = onOpenSaved,
        onOpenBoard = onOpenBoard,
        onShow = viewModel::show,
        onAuthorClick = onAuthorClick,
        onHide = {
            viewModel.hide()
            onBack()
        },
        onHideAuthor = { uid, name ->
            viewModel.hideAuthor(uid, name)
            onBack()
        },
        onReport = viewModel::report,
        rankingReports = RankingReports(onReport = viewModel::reportRanking, onHideAuthor = viewModel::hideAuthor),
        onToggleFollow = viewModel::toggleFollow,
        onOpenList = onOpenList,
        onOpenRankings = viewModel.rankings::load,
        onChooseRanking = viewModel.rankings::choose,
        onLoadMoreRankings = viewModel.rankings::loadMore,
        onRetryRankings = viewModel.rankings::retry,
        onWithdrawRanking = viewModel.rankings::withdrawMine,
        onLikeRanking = viewModel.rankings::like,
        onStartFromScratch = viewModel.theirsStart::startFromScratch,
        onBackToTheirs = viewModel.theirsStart::backToTheirs,
        onPlay = { playOpen = true },
        playSaved = playRequest?.let { play.isSaved(it.key) } == true,
        // One already among them is only updated; the first time says what others will see.
        onShowMyRanking = { if (loaded?.rankingShown == true) viewModel.showMyRanking() else showRanking = true },
        onRankingSignIn = { showRanking = true },
        onSignIn = onSignIn,
        userMessages = viewModel.userMessages,
        rankingNotices = viewModel.rankingNotices,
        own = OwnListCallbacks(
            onRestore = viewModel.ownList::restore,
            onGetBack = viewModel.ownList::getBack,
            onTakeDown = viewModel.ownList::takeDown,
        ),
        onUndoStartFromTheirs = viewModel.theirsStart::undo,
        onFinishStartFromTheirs = viewModel.theirsStart::forget,
        listNotices = viewModel.listNotices,
        onTurnGame = viewModel.game::turn,
        onStartOver = viewModel.theirsStart::startOver,
        ownLink = viewModel.ownLink(ownLinks.link, signedIn = loaded?.signedIn == true, onSignIn = onSignInAtOnce),
        shareAsked = shareAsked,
        onShareShown = { shareAsked = false },
        onReadThoughts = viewModel.thoughts::read,
    )
    if (showRanking && loaded != null) {
        MyRankingSheet(loaded, viewModel, onSignInAtOnce) { showRanking = false }
    }
    if (playRequest != null) {
        play.Layer(
            request = playRequest,
            open = playOpen,
            onArranged = viewModel::putInMine,
            onClose = { playOpen = false },
            rankings = PlayRankings(signedIn = loaded?.signedIn == true, onShow = { showRanking = true }),
            onShare = { shareAsked = true },
        )
    }
}

/** What others will see of Mine, and sign-in where it is needed; back from it the person is here again. */
@Composable
private fun MyRankingSheet(state: CommunityListUiState.Success, viewModel: CommunityListViewModel, onSignIn: () -> Unit, onDone: () -> Unit) {
    if (!state.arriving && !state.canShowRanking) {
        LaunchedEffect(Unit) { onDone() }
        return
    }
    ShowRankingSheet(
        list = state.mine,
        signedIn = state.signedIn,
        enabled = !state.arriving && !state.sendingRanking,
        onShow = {
            onDone()
            viewModel.showMyRanking()
        },
        onSignIn = {
            viewModel.progress.keepTrialForRankingSignIn()
            onSignIn()
        },
        onDismiss = onDone,
    )
}

@Composable
fun CommunityListScreenContent(
    state: CommunityListUiState,
    onBack: () -> Unit,
    onMoveItem: (itemId: Long, toTierId: Long, toPosition: Int) -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    /** What the card that opened this list showed; null when it was opened by id alone. */
    preview: ListPreview? = null,
    onOpenSaved: (Long) -> Unit = {},
    onShow: (Showing) -> Unit = {},
    onAuthorClick: (uid: String, name: String, photoUrl: String?) -> Unit = { _, _, _ -> },
    onHide: () -> Unit = {},
    onHideAuthor: (uid: String, name: String) -> Unit = { _, _ -> },
    onReport: (ReportReason, String?, OnFiled) -> Unit = { _, _, _ -> },
    rankingReports: RankingReports = RankingReports(),
    onToggleFollow: () -> Unit = {},
    onOpenList: (String) -> Unit = {},
    onOpenRankings: () -> Unit = {},
    onChooseRanking: (Ranking?) -> Unit = {},
    onLoadMoreRankings: () -> Unit = {},
    onRetryRankings: () -> Unit = {},
    onWithdrawRanking: () -> Unit = {},
    onLikeRanking: (Ranking) -> Unit = {},
    /** Every card of Mine back in the pool, with Undo. */
    onStartFromScratch: () -> Unit = {},
    /** Mine becomes the placing on the left again, with Undo. */
    onBackToTheirs: () -> Unit = {},
    /** Play from either half; its result fills Mine. */
    onPlay: (() -> Unit)? = null,
    playSaved: Boolean = false,
    onShowMyRanking: () -> Unit = {},
    onSignIn: () -> Unit = {},
    onRankingSignIn: () -> Unit = onSignIn,
    userMessages: Flow<UserMessage> = emptyFlow(),
    rankingNotices: Flow<RankingNotice> = emptyFlow(),
    own: OwnListCallbacks = OwnListCallbacks(),
    onUndoStartFromTheirs: (Long) -> Unit = {},
    onFinishStartFromTheirs: (Long) -> Unit = {},
    listNotices: Flow<ListNotice> = emptyFlow(),
    /** The board before the last game, or its result again. */
    onTurnGame: () -> Unit = {},
    /** What was picked up from an earlier visit off the page, with Undo. */
    onStartOver: () -> Unit = {},
    cardPicker: ReaderCardPicker? = null,
    onOpenBoard: (ListNotice.OpenBoard) -> Unit = { onOpenSaved(it.boardId) },
    onPersonalEdit: ((ReaderBoardEdit) -> Unit)? = null,
    ownLink: OwnLinkActions? = null,
    /** Share asked for from outside, as at a game's end. */
    shareAsked: Boolean = false,
    onShareShown: () -> Unit = {},
    /** The words on the cards, asked for again. */
    onReadThoughts: () -> Unit = {},
) {
    var actionsVisible by remember { mutableStateOf(false) }
    // A card in the air on Theirs: the strip says what dropping it will do.
    var lifted by remember { mutableStateOf(false) }
    val snackbars = remember { SnackbarHostState() }
    val sheetSnackbars = remember { SnackbarHostState() }
    val loadedNow = state as? CommunityListUiState.Success
    val editor = readerEditActions(loadedNow, onPersonalEdit, cardPicker, onSignIn)
    val shareOwn = rememberReaderShare(loadedNow, ownLink, shareAsked, onShareShown)
    val onOwnBoard: () -> Unit = {
        when (loadedNow?.ownBoardAction) {
            OwnBoardAction.Restore -> own.onRestore()
            OwnBoardAction.GetBack -> own.onGetBack()
            null -> Unit
        }
    }
    // What the report's note begins with; null while there is no report to write.
    var reportAbout by remember { mutableStateOf<String?>(null) }
    var coverVisible by remember { mutableStateOf(false) }
    var reportRankingFor by remember { mutableStateOf<Ranking?>(null) }
    var rankingsVisible by rememberSaveable { mutableStateOf(false) }
    var removeRankingVisible by remember { mutableStateOf(false) }
    val openRankings = {
        onOpenRankings()
        rankingsVisible = true
    }
    val onSaveClick: () -> Unit = { if (loadedNow?.arriving == false) onSave() }

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        // The placeholder, the board and the failure trade places with a short
        // fade, never with a blank frame between them.
        Crossfade(targetState = state.phase, animationSpec = tween(PHASE_FADE_MILLIS), label = "community list") { phase ->
            when (phase) {
                Phase.Loading -> if (preview != null) {
                    ListSkeleton(preview = preview, onBack = onBack)
                } else {
                    TierDetailScreenContent(
                        state = TierDetailUiState.Loading,
                        actions = TierDetailActions(onBack = onBack),
                        readOnly = true,
                    )
                }

                Phase.Error -> Box(
                    Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        Modifier
                            .atMost(ContentWidth.Message)
                            .testTag(CommunityListTestTags.ERROR),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.community_open_failed),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(12.dp))
                        TextButton(onClick = onRetry) { Text(stringResource(ThemeR.string.action_try_again)) }
                    }
                }

                Phase.Gone -> Box(
                    Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        Modifier
                            .atMost(ContentWidth.Message)
                            .testTag(CommunityListTestTags.GONE),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.community_list_gone),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(12.dp))
                        TextButton(onClick = onBack, modifier = Modifier.testTag(CommunityListTestTags.GONE_BACK)) {
                            Text(stringResource(R.string.community_list_gone_back))
                        }
                    }
                }

                Phase.Ready -> {
                    // While the fade runs the state may already be another phase's.
                    val loaded = state as? CommunityListUiState.Success ?: return@Crossfade
                    Box(
                        Modifier
                            .fillMaxSize()
                            .testTag(CommunityListTestTags.SCREEN),
                    ) {
                        TierDetailScreenContent(
                            // Read-only while their arrangement is on screen.
                            state = TierDetailUiState.Success(loaded.shown),
                            actions = TierDetailActions(
                                onBack = onBack,
                                onMoveItem = onMoveItem,
                                placesWhenReadOnly = loaded.canEditPersonalCopy,
                                onAddClick = editor.addCards,
                                onEditTier = editor.editTier,
                                readerTierEditable = editor.askToRemove != null,
                                onAskToRemoveReaderTier = editor.askToRemove,
                                onPlay = onPlay.takeUnless { loaded.own || loaded.arriving },
                                playSaved = playSaved,
                                onCardLifted = { lifted = it },
                                poolSide = loaded.listId,
                                emptyPoolCounted = false,
                                poolCountsCardsLeft = !loaded.own,
                                placedTray = placedTray(loaded, lifted, onTurnGame, shareOwn),
                                readerThoughts = readerThoughts(loaded, onReadThoughts, onReport = { reportAbout = it }) { name ->
                                    onAuthorClick(loaded.authorUid, name, loaded.authorPhotoUrl)
                                },
                            ),
                            // Theirs is theirs, and their own list changes on its board; a move
                            // on Theirs still arrives, and starts the reader's own version from it.
                            readOnly = loaded.readOnly,
                            subtitle = sectionAndCards(loaded),
                            subtitleLink = rankingsLink(loaded, openRankings),
                            onReaderMoreClick = { actionsVisible = true },
                            readerAuthor = readerAuthor(
                                loaded = loaded,
                                onOpenAuthor = { name -> onAuthorClick(loaded.authorUid, name, loaded.authorPhotoUrl) },
                                onToggleFollow = onToggleFollow,
                            ),
                            belowTopBar = {
                                UnderTheTitle(
                                    loaded = loaded,
                                    onOpenList = onOpenList,
                                    onSeeTheirs = { onShow(Showing.Theirs) },
                                    onShowMine = { onShow(Showing.Mine) },
                                )
                            },
                            // In the pool sheet's strip, in reach whether the pool is folded or open.
                            poolAccessories = { _ ->
                                ReaderStrip(
                                    state = loaded,
                                    lifted = lifted,
                                    onShow = onShow,
                                    onOwnBoard = onOwnBoard,
                                    onShareLink = shareOwn,
                                    onTurnGame = onTurnGame,
                                    onStartOver = onStartOver,
                                )
                            },
                            // The strip's sentence, under the side pool's title.
                            poolNote = { mode -> ReaderStatusLine(loaded, lifted, onTurnGame, onStartOver, saidAbove = mode != BoardBar.Compact) },
                            // The same, in the bar, when the pool sits beside the rows.
                            barExtras = { mode ->
                                ReaderBarControls(
                                    state = loaded,
                                    mode = mode,
                                    onShow = onShow,
                                    onSaveClick = onSaveClick,
                                    onOpenSaved = onOpenSaved,
                                    onOpenAuthor = { onAuthorClick(loaded.authorUid, loaded.authorName, loaded.authorPhotoUrl) },
                                    onOwnBoard = onOwnBoard,
                                    onShareLink = shareOwn,
                                )
                            },
                            // Play, the private copy and Share under the title; folded, all three are in the menu (reader brief 09.12).
                            readerActions = loaded.headerActions(onSaveClick, onOpenSaved, shareOwn),
                            // One's own list on a tablet held upright says so under the title.
                            titleSubline = ownSubline(loaded),
                            wideReader = wideHeader(
                                loaded = loaded,
                                onOpenAuthor = { onAuthorClick(loaded.authorUid, loaded.authorName, loaded.authorPhotoUrl) },
                                onToggleFollow = onToggleFollow,
                                onOpenRankings = openRankings,
                                onOpenList = onOpenList,
                                onShow = onShow,
                            ),
                            // The card's pictures start with the page, not after the list's answer.
                            picturesAhead = preview.picturesWhile(loaded.arriving),
                        )
                    }
                }
            }
        }

        val loaded = state as? CommunityListUiState.Success
        if (loaded != null) {
            if (rankingsVisible) {
                RankingsSheet(
                    state = loaded,
                    onDismiss = { rankingsVisible = false },
                    onChoose = { ranking ->
                        rankingsVisible = false
                        onChooseRanking(ranking)
                    },
                    onLoadMore = onLoadMoreRankings,
                    onRetry = onRetryRankings,
                    onPlay = onPlay?.takeUnless { loaded.own || loaded.arriving }?.let { play ->
                        {
                            rankingsVisible = false
                            play()
                        }
                    },
                    onWithdraw = { removeRankingVisible = true },
                    onShowMine = { if (loaded.signedIn) onShowMyRanking() else onRankingSignIn() },
                    onLike = onLikeRanking,
                    onReport = { reportRankingFor = it },
                    snackbars = sheetSnackbars,
                )
            }

            RankingReport(reportRankingFor, onDismiss = { reportRankingFor = null }, reports = rankingReports)

            if (actionsVisible) {
                ListMenu(
                    loaded = loaded,
                    onAddCards = editor.addCards,
                    onAddTier = editor.addTier,
                    onDismiss = { actionsVisible = false },
                    onOpenAuthor = { onAuthorClick(loaded.authorUid, loaded.authorName, loaded.authorPhotoUrl) },
                    onHide = onHide,
                    onReport = { reportAbout = "" },
                    onSaveCopy = { loaded.savedId?.takeUnless { loaded.unsaved }?.let(onOpenSaved) ?: onSaveClick() },
                    onShare = shareOwn,
                    onOpenRankings = openRankings,
                    onStartFromScratch = onStartFromScratch,
                    onBackToTheirs = onBackToTheirs,
                    onAboutCover = { coverVisible = true },
                    own = own,
                )
            }

            RemoveRankingDialog(
                visible = removeRankingVisible,
                hasCopy = loaded.savedId != null,
                onDismiss = { removeRankingVisible = false },
                onRemove = {
                    removeRankingVisible = false
                    onWithdrawRanking()
                },
            )

            CoverSheet(loaded.list.title, loaded.cover.takeIf { coverVisible }, onDismiss = { coverVisible = false })

            ListReport(
                about = reportAbout,
                onDismiss = { reportAbout = null },
                authorName = loaded.authorName.takeUnless { loaded.editorial },
                onReport = onReport,
                onBack = onBack,
                onHideAuthor = { onHideAuthor(loaded.authorUid, loaded.authorName) },
            )
        }
        ListSnackbar(
            host = snackbars,
            sheetHost = { sheetSnackbars.takeIf { rankingsVisible } },
            userMessages = userMessages,
            rankingNotices = rankingNotices,
            listNotices = listNotices,
            onSignIn = onSignIn,
            onUndoStartFromTheirs = onUndoStartFromTheirs,
            onFinishStartFromTheirs = onFinishStartFromTheirs,
            onTakenDown = onBack,
            onOpenBoard = onOpenBoard,
            ownBoard = ownBoardOpener(loadedNow, onOpenBoard, onOwnBoard),
        )
    }
}

private enum class Phase { Loading, Ready, Error, Gone }

private val CommunityListUiState.phase: Phase
    get() = when (this) {
        CommunityListUiState.Loading -> Phase.Loading
        is CommunityListUiState.Success -> Phase.Ready
        CommunityListUiState.Error -> Phase.Error
        CommunityListUiState.Gone -> Phase.Gone
    }

/** Under the title: the list's mark, then its author, each when there is one. */
private fun readerAuthor(
    loaded: CommunityListUiState.Success,
    onOpenAuthor: (String) -> Unit,
    onToggleFollow: () -> Unit,
): (@Composable () -> Unit)? {
    val name = loaded.namedAuthor?.takeUnless { loaded.own }
    val mark = loaded.mark
    if (name == null && mark == null) return null
    return {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (mark != null) ListMarkChip(mark, loaded.listId, Modifier.heightIn(min = 24.dp))
            if (name != null) {
                AuthorLine(
                    name = name,
                    photoUrl = loaded.authorPhotoUrl,
                    follow = loaded.follow,
                    onOpenAuthor = { onOpenAuthor(name) },
                    onToggleFollow = onToggleFollow,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
