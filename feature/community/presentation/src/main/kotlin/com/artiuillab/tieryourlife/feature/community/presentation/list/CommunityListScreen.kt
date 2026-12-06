package com.artiuillab.tieryourlife.feature.community.presentation.list

import android.content.res.Resources
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.AdaptiveSheet
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.layout.SheetWidth
import com.artiuillab.tieryourlife.core.theme.layout.atMost
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.core.theme.ui.RankingChoiceDialog
import com.artiuillab.tieryourlife.feature.community.domain.model.Ranking
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportReason
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.components.AuthorLine
import com.artiuillab.tieryourlife.feature.community.presentation.components.ListActionsSheet
import com.artiuillab.tieryourlife.feature.community.presentation.components.OnFiled
import com.artiuillab.tieryourlife.feature.community.presentation.components.ReportDialog
import com.artiuillab.tieryourlife.feature.community.presentation.components.ReportReceipt
import com.artiuillab.tieryourlife.feature.community.presentation.components.ReportSentDialog
import com.artiuillab.tieryourlife.feature.community.presentation.components.file
import com.artiuillab.tieryourlife.feature.community.presentation.follow.sentenceFor
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailActions
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailScreenContent
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailUiState
import com.artiuillab.tieryourlife.feature.tier.board.common.currentLanguageTag
import com.artiuillab.tieryourlife.feature.tier.board.common.sectionLabel
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.SubtitleLink
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.AboutTheCover
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.TierEditorSheet
import com.artiuillab.tieryourlife.feature.tier.board.play.BoardPlay
import com.artiuillab.tieryourlife.feature.tier.board.play.NoPlay
import com.artiuillab.tieryourlife.feature.tier.board.play.PlayRankings
import com.artiuillab.tieryourlife.feature.tier.board.play.PlayRequest
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import com.artiuillab.tieryourlife.core.theme.R as ThemeR
import com.artiuillab.tieryourlife.feature.tier.board.R as BoardR

private const val PHASE_FADE_MILLIS = 220

@Composable
fun CommunityListScreen(
    onBack: () -> Unit,
    onOpenSaved: (Long) -> Unit,
    onAuthorClick: (uid: String, name: String, photoUrl: String?) -> Unit,
    onOpenList: (String) -> Unit = {},
    play: BoardPlay = NoPlay,
    onSignIn: () -> Unit = {},
    cardPicker: ReaderCardPicker? = null,
    onOpenBoard: (ListNotice.OpenBoard) -> Unit = { onOpenSaved(it.boardId) },
    viewModel: CommunityListViewModel = hiltViewModel(),
) {
    val written by viewModel.state.collectAsStateWithLifecycle()
    val languageTag = currentLanguageTag()
    val state = remember(written, languageTag) { written.readIn(languageTag) }
    var playOpen by rememberSaveable { mutableStateOf(false) }
    var resumed by rememberSaveable { mutableStateOf(false) }
    // Their own list is played on their own board, not here; blank cards are not played at all.
    val playRequest = (state as? CommunityListUiState.Success)?.takeUnless { it.own || it.arriving }?.let { loaded ->
        remember(loaded.shown, loaded.mine, loaded.version) {
            PlayRequest.someoneElses(viewModel.publishedId, loaded.version, shown = loaded.shown, mine = loaded.mine)
        }
    }

    // Once, and only when the page can play: Play's picker then offers the game that was put down.
    LaunchedEffect(playRequest != null) {
        if (viewModel.resumesGame && playRequest != null && !resumed) {
            resumed = true
            playOpen = true
        }
    }

    CommunityListScreenContent(
        state = state,
        onBack = onBack,
        onMoveItem = viewModel::moveItem,
        onSave = { viewModel.saveToMyLists(languageTag) },
        cardPicker = cardPicker,
        onPersonalEdit = { viewModel.editPersonalCopy(it, languageTag) },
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
        onWithdrawRanking = viewModel.rankings::withdrawMine,
        onLikeRanking = viewModel.rankings::like,
        onStartFromScratch = viewModel.theirsStart::startFromScratch,
        onBackToTheirs = viewModel.theirsStart::backToTheirs,
        onPlay = { playOpen = true },
        playSaved = playRequest?.let { play.isSaved(it.key) } == true,
        onShowMyRanking = { viewModel.showMyRanking(languageTag) },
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
    )
    val loaded = state as? CommunityListUiState.Success
    // While Play is up, its window at the game's end among it, the question waits until it is closed.
    val offer = loaded?.rankingOffer?.takeUnless { playOpen }
    if (offer != null) {
        RankingChoiceDialog(
            signedIn = loaded.signedIn,
            busy = loaded.saving,
            onShow = { viewModel.choices.choose(public = true, languageTag) },
            onNotNow = viewModel.choices::dismiss,
        )
    }
    if (playRequest != null) {
        play.Layer(
            request = playRequest,
            open = playOpen,
            onArranged = viewModel::putInMine,
            onClose = { playOpen = false },
            rankings = PlayRankings(signedIn = loaded?.signedIn == true, onShow = { viewModel.choices.choose(public = true, languageTag) }),
        )
    }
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
    userMessages: Flow<UserMessage> = emptyFlow(),
    rankingNotices: Flow<RankingNotice> = emptyFlow(),
    own: OwnListCallbacks = OwnListCallbacks(),
    onUndoStartFromTheirs: (Long) -> Unit = {},
    onFinishStartFromTheirs: (Long) -> Unit = {},
    listNotices: Flow<ListNotice> = emptyFlow(),
    /** The board before the last game, or its result again. */
    onTurnGame: () -> Unit = {},
    cardPicker: ReaderCardPicker? = null,
    onOpenBoard: (ListNotice.OpenBoard) -> Unit = { onOpenSaved(it.boardId) },
    onPersonalEdit: ((ReaderBoardEdit) -> Unit)? = null,
) {
    var pickingCards by rememberSaveable { mutableStateOf(false) }
    var removingTierId by rememberSaveable { mutableStateOf<Long?>(null) }
    var addingTier by rememberSaveable { mutableStateOf(false) }
    var actionsVisible by remember { mutableStateOf(false) }
    // A card in the air on Theirs: the strip says what dropping it will do.
    var lifted by remember { mutableStateOf(false) }
    val snackbars = remember { SnackbarHostState() }
    val sheetSnackbars = remember { SnackbarHostState() }
    val loadedNow = state as? CommunityListUiState.Success
    val shareOwn = rememberShareOwnList(loadedNow)
    val onOwnBoard: () -> Unit = {
        when (loadedNow?.ownBoardAction) {
            OwnBoardAction.Restore -> own.onRestore()
            OwnBoardAction.GetBack -> own.onGetBack()
            null -> Unit
        }
    }
    var reportVisible by remember { mutableStateOf(false) }
    var coverVisible by remember { mutableStateOf(false) }
    var reportRankingFor by remember { mutableStateOf<Ranking?>(null) }
    var rankingsVisible by remember { mutableStateOf(false) }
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
                    val edit = onPersonalEdit?.takeUnless { loaded.arriving || loaded.own || loaded.saving }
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
                                onAddClick = if (edit != null && cardPicker != null) ({ pickingCards = true }) else null,
                                onEditTier = { id, label, caption, light, dark ->
                                    loaded.shown.tiers.find { it.id == id }?.let { tier ->
                                        edit?.invoke(ReaderBoardEdit.TierDetails(tier, label, caption, light, dark))
                                    }
                                },
                                readerTierEditable = edit != null,
                                onAskToRemoveReaderTier = edit?.let { { id -> removingTierId = id } },
                                onPlay = onPlay.takeUnless { loaded.own || loaded.arriving },
                                playSaved = playSaved,
                                onCardLifted = { lifted = it },
                                poolSide = loaded.showing,
                                emptyPoolCounted = false,
                                poolCountsCardsLeft = !loaded.own,
                            ),
                            // Theirs is theirs, and their own list changes on its board; a move
                            // on Theirs still arrives, and starts the reader's own version from it.
                            readOnly = loaded.readOnly,
                            subtitle = sectionAndCards(loaded),
                            subtitleLink = rankingsLink(loaded, openRankings),
                            onReaderMoreClick = { actionsVisible = true },
                            belowTopBar = {
                                UnderTheTitle(
                                    loaded = loaded,
                                    onAuthorClick = onAuthorClick,
                                    onToggleFollow = onToggleFollow,
                                    onOpenList = onOpenList,
                                    onSeeTheirs = { onShow(Showing.Theirs) },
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
                                )
                            },
                            // The strip's sentence, under the side pool's title.
                            poolNote = { ReaderStatusLine(loaded, lifted, onTurnGame) },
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
                            // A phone's bar: Save and Share under the title, after Play.
                            readerActions = if (loaded.own) {
                                null
                            } else {
                                { ReaderActions(loaded, onSaveClick = onSaveClick, onOpenSaved = onOpenSaved, onShareLink = shareOwn) }
                            },
                            // On a tablet held upright the bar grows and says who and where under the title.
                            titleSubline = {
                                AuthorAndSection(
                                    state = loaded,
                                    onOpenAuthor = { onAuthorClick(loaded.authorUid, loaded.authorName, loaded.authorPhotoUrl) },
                                )
                            },
                            // The card's pictures start with the page, not after the list's answer.
                            picturesAhead = preview.picturesWhile(loaded.arriving),
                        )
                    }
                }
            }
        }

        val loaded = state as? CommunityListUiState.Success
        if (loaded != null) {
            val edit = onPersonalEdit?.takeUnless { loaded.own || loaded.arriving || loaded.saving }
            if (pickingCards && cardPicker != null && edit != null) {
                cardPicker(
                    loaded.shown.copy(category = loaded.section), { pickingCards = false }, { edit(ReaderBoardEdit.Catalogue(it)) },
                    { title, photos -> edit(ReaderBoardEdit.Manual(title, photos)) }, onSignIn,
                )
            }
            val removing = loaded.shown.tiers.firstOrNull { it.id == removingTierId && !it.isPool }
            if (removing != null && edit != null) {
                AlertDialog(
                    onDismissRequest = { removingTierId = null },
                    title = { Text(stringResource(BoardR.string.tier_editor_remove)) },
                    text = { Text(stringResource(R.string.community_remove_tier_body, removing.label)) },
                    confirmButton = {
                        TextButton(onClick = {
                            removingTierId = null
                            edit(ReaderBoardEdit.RemoveTier(removing))
                        }) { Text(stringResource(BoardR.string.tier_editor_remove)) }
                    },
                    dismissButton = { TextButton(onClick = { removingTierId = null }) { Text(stringResource(ThemeR.string.action_cancel)) } },
                )
            }
            if (addingTier && edit != null) {
                TierEditorSheet(onDismiss = { addingTier = false }, onSave = { label, caption, light, dark ->
                    addingTier = false
                    edit(ReaderBoardEdit.TierDetails(null, label, caption, light, dark))
                })
            }
            if (rankingsVisible) {
                RankingsSheet(
                    state = loaded,
                    onDismiss = { rankingsVisible = false },
                    onChoose = { ranking ->
                        rankingsVisible = false
                        onChooseRanking(ranking)
                    },
                    onLoadMore = onLoadMoreRankings,
                    onWithdraw = { removeRankingVisible = true },
                    onLike = onLikeRanking,
                    onReport = { reportRankingFor = it },
                    snackbars = sheetSnackbars,
                )
            }

            RankingReport(reportRankingFor, onDismiss = { reportRankingFor = null }, reports = rankingReports)

            if (actionsVisible) {
                ListMenu(
                    loaded = loaded,
                    onAddCards = if (edit != null && cardPicker != null) ({ pickingCards = true }) else null,
                    onAddTier = if (edit != null && loaded.shown.hasRoomForATier) ({ addingTier = true }) else null,
                    onDismiss = { actionsVisible = false },
                    onOpenAuthor = { onAuthorClick(loaded.authorUid, loaded.authorName, loaded.authorPhotoUrl) },
                    onHide = onHide,
                    onReport = { reportVisible = true },
                    onShowMyRanking = { if (loaded.signedIn) onShowMyRanking() else onSignIn() },
                    onOpenRankings = openRankings,
                    onStartFromScratch = onStartFromScratch,
                    onBackToTheirs = onBackToTheirs,
                    onAboutCover = { coverVisible = true },
                    onRemoveRanking = { removeRankingVisible = true },
                    own = own,
                )
            }

            RemoveRankingDialog(
                visible = removeRankingVisible,
                onDismiss = { removeRankingVisible = false },
                onRemove = {
                    removeRankingVisible = false
                    onWithdrawRanking()
                },
            )

            CoverSheet(loaded.list.title, loaded.cover.takeIf { coverVisible }, onDismiss = { coverVisible = false })

            ListReport(
                asking = reportVisible,
                onDismiss = { reportVisible = false },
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
        )
    }
}

/** Taking one's own ranking out of the list's Rankings, asked first: the board on this phone stays. */
@Composable
private fun RemoveRankingDialog(visible: Boolean, onDismiss: () -> Unit, onRemove: () -> Unit) {
    if (!visible) return
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(CommunityListTestTags.REMOVE_RANKING_DIALOG),
        title = { Text(stringResource(R.string.community_remove_ranking_title)) },
        text = { Text(stringResource(R.string.community_remove_ranking_body)) },
        confirmButton = {
            TextButton(onClick = onRemove, modifier = Modifier.testTag(CommunityListTestTags.REMOVE_RANKING_CONFIRM)) {
                Text(stringResource(R.string.community_remove_ranking_confirm))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(ThemeR.string.action_cancel)) } },
    )
}

/** Who made a house list's cover, while the menu's line for it is open. */
@Composable
private fun CoverSheet(title: String, cover: CoverCredit?, onDismiss: () -> Unit) {
    cover ?: return
    AdaptiveSheet(onDismiss = onDismiss, width = SheetWidth.Choosing) {
        AboutTheCover(title, cover.imageUrl, cover.attribution, onDismiss = onDismiss)
    }
}

/**
 * The list's menu: the readers' rankings first, on any list. Then its author,
 * Hide and Report on somebody else's list, and once the reader has arranged
 * their own half, showing it to others. On their own list: their public
 * lists, and taking it down unless the board it was opened from does that.
 * Each closes the menu first.
 */
@Composable
private fun ListMenu(
    onAddCards: (() -> Unit)?,
    onAddTier: (() -> Unit)?,
    loaded: CommunityListUiState.Success,
    onDismiss: () -> Unit,
    onOpenAuthor: () -> Unit,
    onHide: () -> Unit,
    onReport: () -> Unit,
    onShowMyRanking: () -> Unit,
    onOpenRankings: () -> Unit,
    onStartFromScratch: () -> Unit,
    onBackToTheirs: () -> Unit,
    onAboutCover: () -> Unit,
    onRemoveRanking: () -> Unit,
    own: OwnListCallbacks,
) {
    fun closing(action: () -> Unit): () -> Unit = {
        onDismiss()
        action()
    }
    val mine = loaded.own
    ListActionsSheet(
        title = loaded.list.title,
        onAddCards = onAddCards?.let(::closing),
        onAddTier = onAddTier?.let(::closing),
        authorName = loaded.authorName.takeUnless { loaded.editorial },
        authorPhotoUrl = loaded.authorPhotoUrl,
        onDismiss = onDismiss,
        onOpenAuthor = closing(onOpenAuthor).takeUnless { loaded.editorial || mine },
        onHide = closing(onHide).takeUnless { mine },
        onReport = closing(onReport).takeUnless { mine },
        onShowMyRanking = closing(onShowMyRanking).takeIf { loaded.canShowRanking },
        signInToShowRanking = !loaded.signedIn,
        rankingShown = loaded.rankingShown,
        onRemoveRanking = closing(onRemoveRanking).takeIf { loaded.rankingShown && loaded.signedIn && !mine },
        // The board's own Public switch does it there, and keeps the board in step.
        onTakeDown = closing(own.onTakeDown).takeIf { mine && !loaded.fromBoard },
        onOpenRankings = closing(onOpenRankings),
        rankingCount = loaded.rankingCount,
        // Neither asks first: each says what it did, with Undo.
        onBackToTheirs = closing(onBackToTheirs).takeIf { loaded.twoHalves && loaded.arranged && !loaded.arriving },
        theirsName = loaded.theirsName,
        onStartFromScratch = closing(onStartFromScratch).takeIf { !loaded.own && !loaded.arriving && loaded.minePlaced },
        onAboutCover = closing(onAboutCover).takeIf { loaded.cover != null },
    )
}

/**
 * What went wrong, what became of a ranking the reader asked to show, and a
 * version started from Theirs, with Undo. A guest can go and sign in from it;
 * their own list taken down leaves the page, and its board found here replaces it.
 */
@Composable
private fun ListSnackbar(
    host: SnackbarHostState,
    /** The Rankings sheet's own, while it is up: the page's would be under it. */
    sheetHost: () -> SnackbarHostState?,
    userMessages: Flow<UserMessage>,
    rankingNotices: Flow<RankingNotice>,
    listNotices: Flow<ListNotice>,
    onSignIn: () -> Unit,
    onUndoStartFromTheirs: (Long) -> Unit,
    onFinishStartFromTheirs: (Long) -> Unit,
    onTakenDown: () -> Unit,
    onOpenBoard: (ListNotice.OpenBoard) -> Unit,
) {
    val resources = LocalResources.current
    val signIn by rememberUpdatedState(onSignIn)
    val undo by rememberUpdatedState(onUndoStartFromTheirs)
    val finishUndo by rememberUpdatedState(onFinishStartFromTheirs)
    val leave by rememberUpdatedState(onTakenDown)
    val openBoard by rememberUpdatedState(onOpenBoard)
    val onTop by rememberUpdatedState(sheetHost)
    LaunchedEffect(userMessages) {
        userMessages.collect {
            val text = when (it) {
                is UserMessage.BoardFull -> {
                    val message = if (it.someWentIn) ThemeR.string.snack_board_full_some else ThemeR.string.snack_board_full
                    (onTop() ?: host).showSnackbar(resources.getString(message, it.most))
                    return@collect
                }
                UserMessage.TargetIsStaff -> ThemeR.string.snack_target_is_staff
                UserMessage.ReportsToday -> ThemeR.string.snack_reports_today
                else -> ThemeR.string.snack_action_failed
            }
            (onTop() ?: host).showSnackbar(resources.getString(text))
        }
    }
    LaunchedEffect(rankingNotices) {
        rankingNotices.collect { notice ->
            val target = onTop() ?: host
            when (notice) {
                RankingNotice.Shown -> target.showSnackbar(resources.getString(R.string.community_ranking_shown))
                RankingNotice.ListChanged -> target.showSnackbar(resources.getString(R.string.community_ranking_list_changed))
                RankingNotice.Banned -> target.showSnackbar(resources.getString(R.string.community_ranking_banned))
                RankingNotice.OwnList -> target.showSnackbar(resources.getString(R.string.community_ranking_own_list))
                RankingNotice.ListGone -> target.showSnackbar(resources.getString(R.string.community_ranking_list_gone))
                RankingNotice.BadTierNames -> target.showSnackbar(resources.getString(R.string.community_ranking_bad_tier_names))
                RankingNotice.CardsDontMatch -> target.showSnackbar(resources.getString(R.string.community_ranking_cards_dont_match))
                RankingNotice.NotAccepted -> target.showSnackbar(resources.getString(R.string.community_ranking_not_accepted))
                RankingNotice.TooManyWebPictures -> target.showSnackbar(resources.getString(ThemeR.string.refusal_too_many_web_pictures))
                RankingNotice.WebPicturesToday -> target.showSnackbar(resources.getString(ThemeR.string.refusal_web_pictures_today))
                RankingNotice.RulesNotAccepted -> target.showSnackbar(resources.getString(ThemeR.string.refusal_rules_not_accepted))
                RankingNotice.SignInFirst -> {
                    val answer = target.showSnackbar(
                        message = resources.getString(R.string.community_sign_in_to_show_ranking),
                        actionLabel = resources.getString(R.string.community_action_sign_in),
                    )
                    if (answer == SnackbarResult.ActionPerformed) signIn()
                }
                RankingNotice.SignInToLike -> {
                    val answer = target.showSnackbar(
                        message = resources.getString(R.string.community_sign_in_to_like),
                        actionLabel = resources.getString(R.string.community_action_sign_in),
                    )
                    if (answer == SnackbarResult.ActionPerformed) signIn()
                }
                RankingNotice.TooManyLikes -> target.showSnackbar(resources.getString(R.string.community_too_many_likes))
            }
        }
    }
    LaunchedEffect(listNotices) {
        var shownUndo: Long? = null
        listNotices.filter { notice ->
            val current = notice !is ListNotice.TheirsUndoDismissed || notice.undoId == shownUndo
            if (current) shownUndo = (notice as? ListNotice.Undoable)?.undoId
            current
        }.collectLatest { notice ->
            when (notice) {
                ListNotice.TakenDown -> leave()
                is ListNotice.OpenBoard -> openBoard(notice)
                ListNotice.SignInToFollow -> signIn()
                is ListNotice.FollowRefused -> host.showSnackbar(resources.sentenceFor(notice.refusal))
                is ListNotice.TheirsUndoDismissed -> Unit
                is ListNotice.Undoable -> {
                    host.currentSnackbarData?.dismiss()
                    try {
                        val answer = host.showSnackbar(
                            message = resources.replaced(notice),
                            actionLabel = resources.getString(R.string.community_action_undo),
                            duration = SnackbarDuration.Long,
                        )
                        if (answer == SnackbarResult.ActionPerformed) undo(notice.undoId)
                    } finally {
                        finishUndo(notice.undoId)
                    }
                }
            }
        }
    }
    SnackbarHost(host, Modifier.fillMaxSize().wrapContentHeight(Alignment.Bottom).navigationBarsPadding())
}

private fun Resources.replaced(notice: ListNotice.Undoable): String {
    if (notice is ListNotice.StartedFromScratch) return getString(R.string.community_started_from_scratch)
    notice as ListNotice.StartedFromTheirs
    val name = notice.name
    return when {
        notice.replaced && name != null -> getString(R.string.community_replaced_yours, name)
        notice.replaced -> getString(R.string.community_replaced_yours_unnamed)
        name != null -> getString(R.string.community_started_from_theirs, name)
        else -> getString(R.string.community_started_from_theirs_unnamed)
    }
}

/** "Anime · 25 cards" under the title: where the list is filed and how many cards it holds. */
@Composable
private fun sectionAndCards(loaded: CommunityListUiState.Success): String {
    val cards = loaded.list.tiers.sumOf { it.items.size }
    val count = pluralStringResource(BoardR.plurals.board_cards_count, cards, cards)
    val section = loaded.section?.let { sectionLabel(it) } ?: return count
    return stringResource(BoardR.string.board_header_counts, section, count)
}

/** "4 rankings — see how others placed them" after the section and cards, on someone else's list that others have ranked. */
@Composable
private fun rankingsLink(loaded: CommunityListUiState.Success, onOpen: () -> Unit): SubtitleLink? {
    val count = loaded.rankingCount
    if (count <= 0 || loaded.own) return null
    val rankings = pluralStringResource(ThemeR.plurals.tier_lists_rankings_count, count, count)
    return SubtitleLink(stringResource(R.string.community_rankings_link, rankings), onOpen)
}

/** Under the title: the author and the list this one was changed from. */
@Composable
private fun UnderTheTitle(
    loaded: CommunityListUiState.Success,
    onAuthorClick: (uid: String, name: String, photoUrl: String?) -> Unit,
    onToggleFollow: () -> Unit,
    onOpenList: (String) -> Unit,
    onSeeTheirs: () -> Unit,
) {
    // One of the app's own lists has no line to pin here; somebody's anonymous one has a line that leads nowhere.
    if (loaded.own) {
        OwnListLine(loaded)
    } else if (loaded.namedAuthor != null) {
        AuthorLine(
            name = loaded.authorName,
            photoUrl = loaded.authorPhotoUrl,
            follow = loaded.follow,
            onOpenAuthor = { onAuthorClick(loaded.authorUid, loaded.authorName, loaded.authorPhotoUrl) },
            onToggleFollow = onToggleFollow,
        )
    }
    val basedOn = loaded.basedOn
    if (basedOn != null) {
        BasedOnLine(basedOn = basedOn, onOpen = { onOpenList(basedOn.id) })
    }
    loaded.source?.let { SourceLine(it) }
    YourVersionLine(loaded, onSeeTheirs)
}

/**
 * What the reader does with the board, in the pool sheet's strip: whose
 * arrangement is on screen, the save (or the copy once there is one), and
 * under them the sentence that explains the button.
 */
@Composable
private fun ReaderStrip(
    state: CommunityListUiState.Success,
    lifted: Boolean,
    onShow: (Showing) -> Unit,
    onOwnBoard: () -> Unit,
    onShareLink: () -> Unit,
    onTurnGame: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        // Someone else's list has Save and Share under its title, in the bar.
        if (state.own) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Spacer(Modifier.weight(1f))
                ShareLinkButton(onClick = onShareLink)
                OwnBoardButton(state = state, onClick = onOwnBoard)
            }
        }
        // Their placing looked at over the reader's own: whose it is and the way back.
        if (state.peeking) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TheirsRankingLabel(state, Modifier.weight(1f))
                BackToYoursButton(onClick = { onShow(Showing.Mine) })
            }
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                if (state.foldsToRankIt && !lifted) {
                    RankItYourselfLine()
                } else if (state.nothingToSaveYet && !lifted) {
                    Unit
                } else {
                    Text(
                        text = statusText(state, lifted),
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .testTag(CommunityListTestTags.STATUS),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            GameStepButton(state, onTurnGame)
        }
    }
}

/**
 * Undo after a game, and Redo after that: the board before the game and its
 * result, for as long as nothing else changes on the board. It stays on the
 * page, so an offer opening over the board takes nothing away.
 */
@Composable
private fun GameStepButton(state: CommunityListUiState.Success, onTurnGame: () -> Unit) {
    val step = state.gameStep?.takeUnless { state.own } ?: return
    TextButton(
        onClick = onTurnGame,
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = Modifier
            .height(GAME_STEP_HEIGHT)
            .testTag(CommunityListTestTags.GAME_STEP),
    ) {
        Text(stringResource(if (step == GameStep.Undo) R.string.community_action_undo else R.string.community_action_redo), maxLines = 1)
    }
}

private val GAME_STEP_HEIGHT = 32.dp

/**
 * Theirs with nothing left unranked and nothing of the reader's yet: the
 * folded pool has one thing to say, that the cards are there to be moved.
 */
internal val CommunityListUiState.Success.foldsToRankIt: Boolean
    get() = !own &&
        showing == Showing.Theirs &&
        !arranged &&
        savedId == null &&
        shown.tiers.firstOrNull { it.isPool }?.items.isNullOrEmpty()

private enum class Phase { Loading, Ready, Error, Gone }

private val CommunityListUiState.phase: Phase
    get() = when (this) {
        CommunityListUiState.Loading -> Phase.Loading
        is CommunityListUiState.Success -> Phase.Ready
        CommunityListUiState.Error -> Phase.Error
        CommunityListUiState.Gone -> Phase.Gone
    }

private val previewList = TierList(
    id = 0,
    title = "Every A24 film",
    tiers = listOf(
        Tier(id = 1, label = "S", colorLight = "#B03A32", colorDark = "#F1948C", items = emptyList()),
        Tier(
            id = -1,
            label = "Unranked",
            colorLight = "#DAD7E0",
            colorDark = "#46464F",
            isPool = true,
            items = listOf(TierItem(1, "Hereditary", null), TierItem(2, "Moonlight", null)),
        ),
    ),
    authorName = "Olena M.",
)

@Preview(showBackground = true, showSystemUi = true, device = "id:pixel_9")
@Composable
private fun CommunityListPreview() = TierYourLifeTheme {
    CommunityListScreenContent(
        state = CommunityListUiState.Success(list = previewList, authorName = "Olena M."),
        onBack = {},
        onMoveItem = { _, _, _ -> },
        onSave = {},
        onRetry = {},
    )
}

@Preview(showBackground = true, showSystemUi = true, device = "id:pixel_9")
@Composable
private fun CommunityListArrangedDarkPreview() = TierYourLifeTheme(true) {
    CommunityListScreenContent(
        state = CommunityListUiState.Success(list = previewList, authorName = "Olena M.", arranged = true),
        onBack = {},
        onMoveItem = { _, _, _ -> },
        onSave = {},
        onRetry = {},
    )
}

/** What the reader's copy is, in the words of the strip's sentence. */
private val CommunityListUiState.Success.statusRes: Int
    get() = when {
        own -> R.string.community_own_list_line
        savedId != null -> R.string.community_saved_to_your_lists
        arranged -> R.string.community_not_saved_yet
        // "Someone else's" would name an owner a list without an author does not have.
        editorial -> R.string.community_rank_it_your_way
        else -> R.string.community_someone_elses
    }

/** A card dropped on their placing, before the reader has a version, starts one. */
private val CommunityListUiState.Success.dropStartsYours: Boolean
    get() = !own && showing == Showing.Theirs && !peeking

/** The strip's sentence; while a card is in the air on Theirs, what dropping it does. */
@Composable
private fun statusText(state: CommunityListUiState.Success, lifted: Boolean): String {
    if (!lifted || !state.dropStartsYours) return stringResource(state.statusRes)
    val name = state.theirsName
    return if (name != null) {
        stringResource(R.string.community_drop_to_start_yours, name)
    } else {
        stringResource(R.string.community_drop_to_start_yours_unnamed)
    }
}

/** The same sentence, small, under the side pool's title, and a game's Undo under it. */
@Composable
private fun ReaderStatusLine(state: CommunityListUiState.Success, lifted: Boolean, onTurnGame: () -> Unit) {
    if (state.peeking || (state.nothingToSaveYet && !lifted)) return
    Column {
        Text(
            text = statusText(state, lifted),
            modifier = Modifier.testTag(CommunityListTestTags.STATUS),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        GameStepButton(state, onTurnGame)
    }
}

private fun ListPreview?.picturesWhile(arriving: Boolean): List<String> = if (arriving) this?.previewImages.orEmpty() else emptyList()

/** Reporting a reader's placing from the rankings sheet, and hiding its author without leaving the list. */
class RankingReports(
    val onReport: (Ranking, ReportReason, String?, OnFiled) -> Unit = { _, _, _, _ -> },
    val onHideAuthor: (uid: String, name: String) -> Unit = { _, _ -> },
)

/** A reader's placing reported from the rankings sheet, and the receipt once the server took it. */
@Composable
private fun RankingReport(target: Ranking?, onDismiss: () -> Unit, reports: RankingReports) {
    val receipt = remember { mutableStateOf<ReportReceipt<Ranking>?>(null) }
    target?.let { ranking ->
        ReportDialog(
            title = stringResource(R.string.report_ranking),
            onDismiss = onDismiss,
            onSend = { reason, note ->
                onDismiss()
                receipt.file(ranking) { filed -> reports.onReport(ranking, reason, note, filed) }
            },
        )
    }
    receipt.value?.let { filed ->
        ReportSentDialog(
            authorName = filed.about.authorName,
            sent = filed.sent,
            title = stringResource(R.string.report_filed_title),
            onDismiss = { receipt.value = null },
            onHideAuthor = {
                receipt.value = null
                reports.onHideAuthor(filed.about.uid, filed.about.authorName)
            },
        )
    }
}

/** The list reported from its menu; once the server took it, the reader is back where they came from after reading the receipt. */
@Composable
private fun ListReport(
    asking: Boolean,
    onDismiss: () -> Unit,
    authorName: String?,
    onReport: (ReportReason, String?, OnFiled) -> Unit,
    onBack: () -> Unit,
    onHideAuthor: () -> Unit,
) {
    val receipt = remember { mutableStateOf<ReportReceipt<Unit>?>(null) }
    if (asking) {
        ReportDialog(
            onDismiss = onDismiss,
            onSend = { reason, note ->
                onDismiss()
                receipt.file(Unit) { filed -> onReport(reason, note, filed) }
            },
        )
    }
    // Backing out only once the reader has read it: the list is already gone from their feed.
    receipt.value?.let { filed ->
        ReportSentDialog(
            authorName = authorName,
            sent = filed.sent,
            onDismiss = {
                receipt.value = null
                if (filed.sent) onBack()
            },
            onHideAuthor = {
                receipt.value = null
                onHideAuthor()
            },
        )
    }
}
