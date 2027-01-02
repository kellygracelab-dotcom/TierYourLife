@file:OptIn(ExperimentalMaterial3Api::class)

package com.artiuillab.tieryourlife.feature.tier.board

import android.content.res.Resources
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.core.theme.ui.DeletedItemSnackbarHost
import com.artiuillab.tieryourlife.core.theme.ui.ReplacingSnackbar
import com.artiuillab.tieryourlife.core.theme.ui.text
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.TierListSettingsScreenContent
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.flow.Flow
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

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

/** What the screen's model says, as snackbars; a first publish opens the live sheet through [onLive] instead. */
@Composable
internal fun BoardMessages(list: TierList, actions: TierDetailActions, userMessages: Flow<UserMessage>, snackbar: ReplacingSnackbar, onLive: (awaitingApproval: Boolean) -> Unit) {
    val resources = LocalResources.current
    val actionFailedMessage = stringResource(ThemeR.string.snack_action_failed)
    val underReviewMessage = stringResource(ThemeR.string.snack_published_under_review)
    val tryAgainLabel = stringResource(ThemeR.string.action_try_again)
    val live by rememberUpdatedState(onLive)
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
                live(message.awaitingApproval)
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
            snackbar.show(plainText(message, resources, underReviewMessage, actionFailedMessage))
        }
    }
}

/** List settings, in the board's place; its outcomes are heard on the same snackbar host. */
@Composable
internal fun BoardListSettings(
    list: TierList,
    actions: TierDetailActions,
    onShare: () -> Unit,
    snackbarHostState: SnackbarHostState,
    onClose: () -> Unit,
) {
    val onAddTier = actions.onAddTier
    val onSetDisplayMode = actions.onSetDisplayMode
    Box(Modifier.fillMaxSize()) {
    TierListSettingsScreenContent(
        list = list,
        onBack = onClose,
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
            onClose()
            actions.onAddClick?.invoke()
        },
        onShareLink = onShare.takeIf { list.publishedId != null && actions.onPublish != null },
        onReturnAllToPool = actions.onReturnAllToPool,
        onDeleteList = actions.onDeleteList,
        onSeeInCommunity = actions.onSeeInCommunity?.let { open -> list.publishedId?.let { id -> { open(id) } } },
        onOpenOriginal = actions.onOpenOriginal,
        hasWords = actions.words?.any == true,
        thoughts = actions.thoughts,
    )
    DeletedItemSnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
    )
    }
}

/** A message with nothing to tap: its words alone. */
private fun plainText(message: UserMessage, resources: Resources, underReview: String, actionFailed: String): String = when (message) {
    UserMessage.PublishedUnderReview -> underReview
    UserMessage.StillUpdating -> resources.getString(R.string.board_still_updating)
    UserMessage.ThoughtsChosenElsewhere -> resources.getString(R.string.thoughts_changed)
    UserMessage.UploadsToday -> resources.getString(ThemeR.string.snack_uploads_today)
    UserMessage.PublishedListStillPublic -> resources.getString(ThemeR.string.snack_published_list_still_public)
    is UserMessage.PicturesDropped -> message.text(resources)
    is UserMessage.BoardFull -> message.text(resources)
    else -> actionFailed
}
