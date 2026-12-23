package com.artiuillab.tieryourlife.feature.community.presentation.list

import android.content.res.Resources
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.artiuillab.tieryourlife.core.theme.layout.AdaptiveSheet
import com.artiuillab.tieryourlife.core.theme.layout.SheetWidth
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.components.ListActionsSheet
import com.artiuillab.tieryourlife.feature.community.presentation.follow.sentenceFor
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.AboutTheCover
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

/** Where a card let go on one's own list can be moved instead: its board, here or still to be got back. */
internal fun ownBoardOpener(loaded: CommunityListUiState.Success?, onOpenBoard: (ListNotice.OpenBoard) -> Unit, onOwnBoard: () -> Unit): OwnBoardOpener? {
    loaded?.takeIf { it.own } ?: return null
    loaded.ownBoardId?.let { id -> return OwnBoardOpener(R.string.community_open_own_board) { onOpenBoard(ListNotice.OpenBoard(id)) } }
    return when (loaded.ownBoardAction) {
        OwnBoardAction.Restore -> OwnBoardOpener(R.string.community_restore_from_trash, onOwnBoard)
        OwnBoardAction.GetBack -> OwnBoardOpener(R.string.community_get_back_as_board, onOwnBoard)
        null -> null
    }
}

internal class OwnBoardOpener(val label: Int, val open: () -> Unit)

/** Taking one's own ranking out of the list's Rankings, asked first: the board on this phone stays. */
@Composable
internal fun RemoveRankingDialog(visible: Boolean, hasCopy: Boolean, onDismiss: () -> Unit, onRemove: () -> Unit) {
    if (!visible) return
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(CommunityListTestTags.REMOVE_RANKING_DIALOG),
        title = { Text(stringResource(R.string.community_remove_ranking_title)) },
        text = { Text(stringResource(if (hasCopy) R.string.community_remove_ranking_body else R.string.reader_remove_public_only)) },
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
internal fun CoverSheet(title: String, cover: CoverCredit?, onDismiss: () -> Unit) {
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
internal fun ListMenu(
    onAddCards: (() -> Unit)?,
    onAddTier: (() -> Unit)?,
    loaded: CommunityListUiState.Success,
    onDismiss: () -> Unit,
    onOpenAuthor: () -> Unit,
    onHide: () -> Unit,
    onReport: () -> Unit,
    onSaveCopy: () -> Unit,
    onShare: () -> Unit,
    onOpenRankings: () -> Unit,
    onStartFromScratch: () -> Unit,
    onBackToTheirs: () -> Unit,
    onAboutCover: () -> Unit,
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
        authorName = loaded.namedAuthor,
        authorPhotoUrl = loaded.authorPhotoUrl,
        onDismiss = onDismiss,
        onOpenAuthor = closing(onOpenAuthor).takeUnless { loaded.namedAuthor == null || mine },
        onHide = closing(onHide).takeUnless { mine },
        onReport = closing(onReport).takeUnless { mine },
        readerSave = closing(onSaveCopy).takeUnless { mine || loaded.saving || loaded.arriving },
        saveLabel = loaded.saveLabel,
        readerShare = closing(onShare).takeUnless { mine || loaded.arriving },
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
internal fun ListSnackbar(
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
    ownBoard: OwnBoardOpener? = null,
) {
    val resources = LocalResources.current
    val currentOwnBoard by rememberUpdatedState(ownBoard)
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
    RankingNoticeSnackbars(rankingNotices, { onTop() ?: host }, signIn)
    LaunchedEffect(listNotices) {
        var shownUndo: Long? = null
        listNotices.filter { it.needsSnackbar(finishUndo) }.filter { notice ->
            val current = notice !is ListNotice.TheirsUndoDismissed || notice.undoId == shownUndo
            if (current) shownUndo = (notice as? ListNotice.Undoable)?.undoId
            current
        }.collectLatest { notice ->
            when (notice) {
                ListNotice.TakenDown -> leave()
                is ListNotice.OpenBoard -> openBoard(notice)
                ListNotice.SignInToFollow -> signIn()
                ListNotice.MovesOnItsBoard -> {
                    val opener = currentOwnBoard
                    host.currentSnackbarData?.dismiss()
                    val answer = host.showSnackbar(
                        message = resources.getString(R.string.community_own_moves_on_board),
                        actionLabel = opener?.let { resources.getString(it.label) },
                        duration = SnackbarDuration.Long,
                    )
                    if (answer == SnackbarResult.ActionPerformed) opener?.open?.invoke()
                }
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

/** What became of the reader's ranking, said on whichever snackbar host is on top. */
@Composable
private fun RankingNoticeSnackbars(rankingNotices: Flow<RankingNotice>, hostOnTop: () -> SnackbarHostState, onSignIn: () -> Unit) {
    val resources = LocalResources.current
    val currentSignIn by rememberUpdatedState(onSignIn)
    LaunchedEffect(rankingNotices) {
        rankingNotices.collect { notice ->
            val target = hostOnTop()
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
                    if (answer == SnackbarResult.ActionPerformed) currentSignIn()
                }
                RankingNotice.SignInToLike -> {
                    val answer = target.showSnackbar(
                        message = resources.getString(R.string.community_sign_in_to_like),
                        actionLabel = resources.getString(R.string.community_action_sign_in),
                    )
                    if (answer == SnackbarResult.ActionPerformed) currentSignIn()
                }
                RankingNotice.TooManyLikes -> target.showSnackbar(resources.getString(R.string.community_too_many_likes))
            }
        }
    }
}

/** A first move is already identified above the tiers and has a persistent Undo. */
private fun ListNotice.needsSnackbar(finishUndo: (Long) -> Unit): Boolean {
    if (this !is ListNotice.StartedFromTheirs || replaced) return true
    finishUndo(undoId)
    return false
}

private fun Resources.replaced(notice: ListNotice.Undoable): String {
    if (notice is ListNotice.StartedFromScratch) return getString(R.string.community_started_from_scratch)
    if (notice is ListNotice.StartedOver) return getString(R.string.community_started_over)
    notice as ListNotice.StartedFromTheirs
    val name = notice.name
    return when {
        notice.replaced && name != null -> getString(R.string.community_replaced_yours, name)
        notice.replaced -> getString(R.string.community_replaced_yours_unnamed)
        name != null -> getString(R.string.community_started_from_theirs, name)
        else -> getString(R.string.community_started_from_theirs_unnamed)
    }
}
