package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.ui.BookmarkAddIcon
import com.artiuillab.tieryourlife.core.theme.ui.ShareIcon
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.components.AuthorPill
import com.artiuillab.tieryourlife.feature.tier.board.BoardBar
import com.artiuillab.tieryourlife.feature.tier.board.common.sectionLabel
import com.artiuillab.tieryourlife.feature.tier.board.R as BoardR

private val BAR_BUTTON_HEIGHT = 36.dp
private val TABLET_CONTROL_HEIGHT = 40.dp
private val BAR_BUTTON_MAX_WIDTH = 168.dp
private val BAR_AUTHOR_MAX_WIDTH = 160.dp

/**
 * The reader's strip, said in the bar: the way to their placing or back from
 * it, and the save, without the sentence under them. In a short window's single bar the
 * author comes along, since the line that names them has no room of its own.
 * The rankings are in the menu. A tablet held upright has the room for a
 * taller switch and a tonal save with its icon.
 */
@Composable
internal fun RowScope.ReaderBarControls(
    state: CommunityListUiState.Success,
    mode: BoardBar,
    onShow: (Showing) -> Unit,
    onSaveClick: () -> Unit,
    onOpenSaved: (Long) -> Unit,
    onOpenAuthor: () -> Unit,
    onOwnBoard: () -> Unit = {},
    onShareLink: () -> Unit = {},
) {
    val compact = mode == BoardBar.Compact
    if (compact && state.own) {
        YourListChip()
        Spacer(Modifier.width(8.dp))
    } else if (compact && state.namedAuthor != null) {
        AuthorPill(
            name = state.authorName,
            photoUrl = state.authorPhotoUrl,
            onClick = onOpenAuthor,
            modifier = Modifier.widthIn(max = BAR_AUTHOR_MAX_WIDTH),
            testTag = CommunityListTestTags.BAR_AUTHOR,
        )
        Spacer(Modifier.width(8.dp))
    }
    val height = if (mode == BoardBar.Docked) TABLET_CONTROL_HEIGHT else BAR_BUTTON_HEIGHT
    if (state.peeking) {
        TheirsRankingLabel(state, Modifier.widthIn(max = BAR_AUTHOR_MAX_WIDTH))
        Spacer(Modifier.width(8.dp))
        BackToYoursButton(onClick = { onShow(Showing.Mine) }, modifier = Modifier.height(height))
        Spacer(Modifier.width(8.dp))
        SaveInBar(state = state, mode = mode, onSaveClick = onSaveClick, onOpenSaved = onOpenSaved)
        return
    }
    // Beside the rows the line under the title says it; a short bar and a tablet's have no such line.
    if (state.mineOverTheirs && mode != BoardBar.Beside) {
        SeeTheirsButton(state, onSeeTheirs = { onShow(Showing.Theirs) }, height = height)
        Spacer(Modifier.width(4.dp))
    }
    if (state.own) {
        ShareLinkButton(onClick = onShareLink, height = height)
        Spacer(Modifier.width(8.dp))
        OwnBoardButton(state = state, onClick = onOwnBoard, height = height, maxLines = 1)
    } else if (!state.nothingToSaveYet) {
        SaveInBar(state = state, mode = mode, onSaveClick = onSaveClick, onOpenSaved = onOpenSaved)
    }
}

/** Save, or Open once the copy exists; a tablet's bar has a tonal one with its icon. */
@Composable
private fun SaveInBar(state: CommunityListUiState.Success, mode: BoardBar, onSaveClick: () -> Unit, onOpenSaved: (Long) -> Unit) {
    val savedId = state.savedId.takeUnless { state.unsaved }
    val onClick = { if (savedId != null) onOpenSaved(savedId) else onSaveClick() }
    val tag = if (savedId != null) CommunityListTestTags.OPEN_SAVED else CommunityListTestTags.SAVE
    if (mode == BoardBar.Docked && savedId == null) {
        val description = stringResource(state.saveLabel)
        FilledTonalButton(
            onClick = onClick,
            enabled = !state.saving,
            contentPadding = PaddingValues(start = 12.dp, end = 16.dp),
            modifier = Modifier
                .height(TABLET_CONTROL_HEIGHT)
                .semantics { contentDescription = description }
                .testTag(tag),
        ) {
            BookmarkAddIcon(18.dp, MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(Modifier.width(8.dp))
            Text(text = stringResource(R.string.community_save_short), maxLines = 1)
        }
    } else {
        Button(
            onClick = onClick,
            enabled = savedId != null || !state.saving,
            contentPadding = PaddingValues(horizontal = 14.dp),
            modifier = Modifier
                .height(if (mode == BoardBar.Docked) TABLET_CONTROL_HEIGHT else BAR_BUTTON_HEIGHT)
                .widthIn(max = BAR_BUTTON_MAX_WIDTH)
                .testTag(tag),
        ) {
            Text(
                text = stringResource(if (savedId != null) R.string.community_saved else state.saveLabel),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Someone else's list on a phone, in the row under its title after Play: Save
 * my list (Saved, which opens the copy, once there is one) and the list's link,
 * as on the site.
 */
@Composable
internal fun RowScope.ReaderActions(
    state: CommunityListUiState.Success,
    onSaveClick: () -> Unit,
    onOpenSaved: (Long) -> Unit,
    onShareLink: () -> Unit,
) {
    val savedId = state.savedId.takeUnless { state.unsaved }
    OutlinedButton(
        onClick = { if (savedId != null) onOpenSaved(savedId) else onSaveClick() },
        enabled = savedId != null || !state.saving,
        contentPadding = PaddingValues(start = 12.dp, end = 16.dp),
        modifier = Modifier
            .weight(1f, fill = false)
            .heightIn(min = 40.dp)
            .testTag(if (savedId != null) CommunityListTestTags.OPEN_SAVED else CommunityListTestTags.SAVE),
    ) {
        if (savedId == null) {
            BookmarkAddIcon(18.dp, LocalContentColor.current)
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = stringResource(if (savedId != null) R.string.community_saved else state.saveLabel),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    Spacer(Modifier.width(8.dp))
    val shareDescription = stringResource(BoardR.string.share_link)
    OutlinedIconButton(
        onClick = onShareLink,
        // The same line as Save's beside it.
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .size(40.dp)
            .semantics { contentDescription = shareDescription }
            .testTag(CommunityListTestTags.SHARE_LINK),
    ) { ShareIcon(18.dp, MaterialTheme.colorScheme.primary) }
}

/** A tablet's line under the title: who made the list and in which section, a tap away from their profile. */
@Composable
internal fun AuthorAndSection(state: CommunityListUiState.Success, onOpenAuthor: () -> Unit) {
    if (state.own) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            YourListChip()
            OwnMetaText(state)
        }
        return
    }
    val section = state.section?.let { sectionLabel(it) }
    val author = state.namedAuthor
    val text = listOfNotNull(author, section).joinToString(" · ")
    if (text.isEmpty()) return
    Text(
        text = if (author != null) "$text ›" else text,
        modifier = Modifier
            .then(if (author == null) Modifier else Modifier.clickable(onClick = onOpenAuthor))
            .testTag(CommunityListTestTags.AUTHOR_AND_SECTION),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

internal val CommunityListUiState.Success.saveLabel: Int
    get() = if (savesTheAuthors) R.string.community_save_authors_list else R.string.community_save_my_list
