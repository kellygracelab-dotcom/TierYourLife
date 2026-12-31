package com.artiuillab.tieryourlife.feature.play.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artiuillab.tieryourlife.core.theme.layout.FullScreenTask
import com.artiuillab.tieryourlife.core.theme.layout.isShortWindow
import com.artiuillab.tieryourlife.core.theme.ui.DeletedItemSnackbarHost
import com.artiuillab.tieryourlife.core.theme.ui.PushAsk
import com.artiuillab.tieryourlife.feature.tier.board.play.BoardPlay
import com.artiuillab.tieryourlife.feature.tier.board.play.PlayRankings
import com.artiuillab.tieryourlife.feature.tier.board.play.PlayRequest
import com.artiuillab.tieryourlife.feature.tier.board.share.rememberShareBoard
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.launch
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

/** Play as navigation hands it to the board screens. Its view model belongs to the screen beneath. */
object PlayOverBoards : BoardPlay {
    @Composable
    override fun isSaved(key: String): Boolean {
        val viewModel: PlayViewModel = hiltViewModel()
        LaunchedEffect(viewModel, key) { viewModel.watch(key) }
        val state by viewModel.state.collectAsStateWithLifecycle()
        return key in state.saved
    }

    @Composable
    override fun Layer(
        request: PlayRequest,
        open: Boolean,
        onArranged: (board: TierList, undone: Boolean) -> Unit,
        onClose: () -> Unit,
        rankings: PlayRankings?,
    ) {
        val asks: ResultAskViewModel = hiltViewModel()
        PlayLayer(request, open, onArranged, onClose, hiltViewModel(), rankings, rememberPushAsk(asks.card))
    }
}

@Composable
internal fun PlayLayer(
    request: PlayRequest,
    open: Boolean,
    onArranged: (board: TierList, undone: Boolean) -> Unit,
    onClose: () -> Unit,
    viewModel: PlayViewModel,
    rankings: PlayRankings? = null,
    pushAsk: PushAsk? = null,
) {
    LaunchedEffect(viewModel, request) { viewModel.offer(request) }
    LaunchedEffect(viewModel, open) { if (open) viewModel.open() }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val arranged by rememberUpdatedState(onArranged)
    val close by rememberUpdatedState(onClose)

    LaunchedEffect(viewModel) {
        var said: PlayNotice? = null
        viewModel.events.collect { event ->
            when (event) {
                PlayEvent.Closed -> close()
                is PlayEvent.Arranged -> arranged(event.board, event.undone)
                PlayEvent.SavedGameTaken -> if (said is PlayNotice.GameSaved) snackbar.currentSnackbarData?.dismiss()
                is PlayEvent.Said -> {
                    said = event.notice
                    launch {
                        snackbar.currentSnackbarData?.dismiss()
                        val (message, action) = noticeText(event.notice, resources)
                        val answer = snackbar.showSnackbar(message, actionLabel = action, duration = durationOf(event.notice))
                        if (answer == SnackbarResult.ActionPerformed) act(event.notice, viewModel)
                    }
                }
            }
        }
    }

    val stage = state.stage
    val picker = pickerOver(stage)
    val playing = stage is PlayStage.Dueling || stage is PlayStage.Sorting
    Box(Modifier.fillMaxSize()) {
        when (stage) {
            PlayStage.Closed, is PlayStage.Picking, is PlayStage.Ready -> Unit
            is PlayStage.Dueling -> {
                FullScreenTask()
                BackHandler(onBack = viewModel.duel::quit)
                DuelScreen(
                    duel = stage.duel,
                    onPick = viewModel.duel::pick,
                    onSkip = viewModel.duel::skip,
                    onUndo = viewModel.duel::undo,
                    onQuit = viewModel.duel::stop,
                )
                Paused(stage.paused, stringResource(R.string.play_paused_progress, stage.duel.number, stage.duel.total), viewModel.duel)
            }
            is PlayStage.Sorting -> {
                FullScreenTask()
                BackHandler(onBack = viewModel.duel::quit)
                SortScreen(stage.sort, SortActions(viewModel.duel::sort, viewModel.duel::undo, viewModel.duel::stop))
                Paused(stage.paused, stringResource(R.string.play_paused_card, stage.sort.number, stage.sort.total), viewModel.duel)
            }
        }
        if (picker?.page == PickerPage.OnList) {
            FullScreenTask()
            BackHandler(onBack = viewModel.selection::leaveList)
            PickOnList(
                picker = picker,
                actions = PickActions(
                    onToggleCard = viewModel.selection::toggleCard,
                    onToggleTier = viewModel.selection::toggleTier,
                    onToggleAll = viewModel.selection::toggleAll,
                    onPlay = viewModel.selection::usePicked,
                    onLeave = viewModel.selection::leaveList,
                ),
            )
        } else if (picker != null) {
            PickerSheet(
                picker = picker,
                actions = PickerActions(
                    onChoose = viewModel.picker::choose,
                    onShowCards = { viewModel.picker.show(PickerPage.Cards) },
                    onShowGames = { viewModel.picker.show(PickerPage.Games) },
                    onPickOnList = viewModel.selection::pickOnList,
                    onSample = viewModel.selection::sample,
                    onTapInto = viewModel.picker::tapInto,
                    onLeaveRest = viewModel.picker::leaveRest,
                    onSpread = viewModel.picker::spread,
                    onToggle = viewModel.picker::toggle,
                    onToggleEverything = viewModel.picker::toggleEverything,
                    onToggleRanked = viewModel.picker::toggleRanked,
                    onDismiss = viewModel.picker::dismiss,
                    onStart = viewModel.picker::start,
                    onResume = viewModel.offers::resume,
                    onStartAgain = viewModel.offers::startAgain,
                    onPutOnList = viewModel.offers::putOnList,
                    onPlaceNew = viewModel.offers::placeNew,
                    onCheckEdges = viewModel.offers::checkEdges,
                    onDiscard = viewModel.notices::discardStored,
                    onUndoDiscard = viewModel.notices::undoDiscard,
                ),
            )
        }
        // Outside the Ready sheet: Share closes it, and the picture's own sheet stays.
        val share = rememberShareBoard()
        if (stage is PlayStage.Ready) {
            ReadySheet(
                ready = stage.ready,
                rankings = rankings.takeIf { stage.ready.intoMine },
                onDismiss = { viewModel.ready.dismiss() },
                onShare = {
                    viewModel.ready.dismiss(toShare = true)
                    share(stage.ready.board)
                },
                onAgain = viewModel.ready::again,
                onPlayNext = viewModel.ready::playNext,
                pushAsk = pushAsk.takeUnless { stage.ready.reviewNext },
            )
        }
        DeletedItemSnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                // Over the duels, clear of Skip, which a short window puts between the cards instead.
                .padding(start = 16.dp, end = 16.dp, bottom = if (playing && !isShortWindow) 96.dp else 16.dp),
        )
    }
}

@Composable
private fun Paused(paused: PausedState?, progress: String, controls: PlayViewModel.DuelControls) {
    if (paused == null) return
    PausedSheet(
        paused = paused,
        progress = progress,
        actions = PausedActions(
            onPutOnList = controls::putOnList,
            onKeepPlaying = controls::keepPlaying,
            onContinueLater = controls::quit,
        ),
    )
}

/**
 * The picker, and for a moment longer once a game starts. The sheet and its
 * scrim are a window of their own; gone in the frame the game is first drawn,
 * the window can leave the screen before the game reaches it, and the bare
 * board blinks between the two. Held until the game has been drawn under it.
 */
@Composable
private fun pickerOver(stage: PlayStage): Picker? {
    var before by remember { mutableStateOf(stage) }
    val covering = stage is PlayStage.Dueling || stage is PlayStage.Sorting
    LaunchedEffect(stage) {
        if (covering && before is PlayStage.Picking) repeat(FRAMES_UNDER_THE_SHEET) { withFrameNanos { } }
        before = stage
    }
    return (stage as? PlayStage.Picking)?.picker ?: (before as? PlayStage.Picking)?.picker?.takeIf { covering }
}

private const val FRAMES_UNDER_THE_SHEET = 2

private fun noticeText(notice: PlayNotice, resources: android.content.res.Resources): Pair<String, String?> = when (notice) {
    is PlayNotice.GameSaved ->
        resources.getString(R.string.play_snack_game_saved, notice.played, notice.total) to resources.getString(R.string.play_snack_discard)
    is PlayNotice.BoardArranged ->
        arrangedText(notice.duels, resources) to resources.getString(R.string.play_snack_undo)
    PlayNotice.SavedGameDiscarded ->
        resources.getString(R.string.play_snack_saved_discarded) to resources.getString(R.string.play_snack_undo)
    is PlayNotice.GameUndone ->
        resources.getString(R.string.play_snack_game_undone) to if (notice.canRedo) resources.getString(R.string.play_snack_redo) else null
    PlayNotice.NothingAnswered -> resources.getString(R.string.play_snack_nothing_answered) to null
    PlayNotice.NothingSorted -> resources.getString(R.string.play_sort_all_skipped) to null
    PlayNotice.Failed -> resources.getString(ThemeR.string.snack_action_failed) to null
    PlayNotice.NotSaved -> resources.getString(R.string.play_snack_not_saved) to null
    PlayNotice.ListUpdated -> resources.getString(R.string.play_snack_list_updated) to null
}

/** Quick sort can fill the tiers without one duel. */
private fun arrangedText(duels: Int, resources: android.content.res.Resources): String =
    if (duels == 0) resources.getString(R.string.play_snack_sorted) else resources.getQuantityString(R.plurals.play_snack_arranged, duels, duels)

private fun act(notice: PlayNotice, viewModel: PlayViewModel) {
    when (notice) {
        is PlayNotice.GameSaved -> viewModel.notices.discardSaved()
        is PlayNotice.BoardArranged -> viewModel.notices.undoArrange()
        is PlayNotice.GameUndone -> viewModel.notices.redoArrange()
        PlayNotice.SavedGameDiscarded -> viewModel.notices.undoDiscard()
        PlayNotice.Failed, PlayNotice.NotSaved, PlayNotice.ListUpdated, PlayNotice.NothingAnswered, PlayNotice.NothingSorted -> Unit
    }
}

/** Long enough to go back and forth between the board before the game and after it. */
private fun durationOf(notice: PlayNotice): SnackbarDuration =
    if (notice is PlayNotice.BoardArranged || notice is PlayNotice.GameUndone) SnackbarDuration.Long else SnackbarDuration.Short
