@file:OptIn(ExperimentalMaterial3Api::class)

package com.artiuillab.tieryourlife.feature.tier.board

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateReview
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.OWN_BAR_BESIDE_PUBLISH
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.OwnBoardTopBar
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.PlayButton
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.PublishButton
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.Publishing
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.ReaderHeaderActions
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.ReaderWideBar
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.SubtitleLink
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TierScreenTopBar
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.WideReaderHeader
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.boardCounts
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.everyCardPlaced
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.publishingOf
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

private val DOCKED_BAR_HEIGHT = 64.dp
private val DOCKED_READER_BAR_HEIGHT = 72.dp

/** The board's bar: in two storeys on a phone held upright, otherwise the one row. */
@Composable
internal fun BoardTopBar(
    ownTwoStorey: Boolean,
    list: TierList,
    actions: TierDetailActions,
    layout: BoardLayout,
    maxWidth: Dp,
    maxHeight: Dp,
    barState: TopAppBarState,
    onMore: () -> Unit,
    readOnly: Boolean,
    subtitle: String?,
    subtitleLink: SubtitleLink?,
    onReaderMoreClick: (() -> Unit)?,
    readerAuthor: (@Composable () -> Unit)?,
    readerActions: ReaderHeaderActions?,
    readerSubline: (@Composable () -> Unit)?,
    wideReader: WideReaderHeader?,
    barExtras: (@Composable RowScope.(BoardBar) -> Unit)?,
    playButton: PlayButton?,
    share: SharePlaces?,
) {
    val onBack = actions.onBack
    val onRenameList = actions.onRenameList
    val glanceable = layout.glanceable
    val short = layout.short
    val poolBeside = layout.poolBeside
    val docked = layout.docked
    val barMode = layout.barMode
    if (wideReader != null) {
        ReaderWideBar(list.title, wideReader, readerActions, playButton, onBack, onMoreClick = onReaderMoreClick ?: onMore)
    } else if (ownTwoStorey) {
        val reader = onReaderMoreClick
        OwnBoardTopBar(
            title = list.title,
            counts = if (reader != null) subtitle.orEmpty() else withReview(boardCounts(list, playButton), actions.updateReview),
            countsLink = subtitleLink.takeIf { reader != null },
            state = barState,
            onBack = onBack,
            onMoreClick = reader ?: onMore,
            onRenameList = onRenameList.takeIf { reader == null },
            play = playButton,
            publish = publishButton(list, actions, narrow = maxWidth < WindowShape.MediumFrom, room = maxWidth - OWN_BAR_BESIDE_PUBLISH)
                ?.takeUnless { reader != null && readOnly },
            moreTag = TierDetailTestTags.MORE.takeIf { reader != null },
            share = share?.bar.takeIf { reader == null },
            onShareFromMenu = share?.menu,
            readerActions = readerActions.takeIf { reader != null },
            readerAuthor = readerAuthor,
            expandedContentMaxHeight = if (reader != null) maxHeight / 3 else Dp.Infinity,
        )
    } else {
        TierScreenTopBar(
            title = list.title,
            onBack = onBack,
            onMoreClick = onMore,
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
            share = share?.bar.takeIf { onReaderMoreClick == null },
            onShareFromMenu = share?.menu,
        )
    }
}

/** Back, Play and the overflow, the bar's padding, and a few letters of the title. */
private val BAR_BESIDE_PUBLISH = 48.dp * 3 + 16.dp + 56.dp

/** What the bar's publish button would do now; null while Share has its place. */
internal fun publishKind(list: TierList, actions: TierDetailActions): Publishing? {
    if (actions.onPublish == null) return null
    val kind = publishingOf(list, actions.publishedIsBehind) ?: Publishing.Update.takeIf { updateDone(list, actions) != null }
    // Share stands here, and offers the Rankings among the rest; only the sending of it is said by this button.
    return kind?.takeUnless { it == Publishing.ShareRanking && !actions.publishing }
}

/** Out and as sent: for a moment after an Update the button says how it went, then gives way to Share. */
private fun updateDone(list: TierList, actions: TierDetailActions) =
    actions.updateDone?.takeIf { !actions.publishing && !actions.publishedIsBehind && list.isPublic }

internal fun publishButton(list: TierList, actions: TierDetailActions, narrow: Boolean, room: Dp): PublishButton? {
    val onPublish = actions.onPublish ?: return null
    val kind = publishKind(list, actions) ?: return null
    return PublishButton(
        kind = kind,
        primary = actions.updateFilled.takeIf { kind == Publishing.Update } ?: everyCardPlaced(list),
        narrow = narrow,
        room = room,
        busy = actions.publishing,
        onClick = { onPublish(kind) },
        waiting = actions.waitingForConnection,
        done = updateDone(list, actions),
        changedElsewhere = actions.changedElsewhere && kind == Publishing.Update,
    )
}

/** Beside the counts, an Update others see only after a check, as the website says it (QA 15.12, N2). */
@Composable
internal fun withReview(counts: String, review: UpdateReview?): String =
    if (review == UpdateReview.Waiting) stringResource(R.string.board_header_counts, counts, stringResource(R.string.update_under_review_short)) else counts
