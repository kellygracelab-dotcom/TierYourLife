package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.ui.BookmarkAddIcon
import com.artiuillab.tieryourlife.core.theme.ui.ShareIcon
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.components.AuthorPill
import com.artiuillab.tieryourlife.feature.tier.board.BoardBar
import com.artiuillab.tieryourlife.feature.tier.board.common.sectionLabel
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.ReaderHeaderActions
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
            Text(text = stringResource(state.saveLabel), maxLines = 1)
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
                text = stringResource(state.saveLabel),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

internal fun CommunityListUiState.Success.headerActions(onSave: () -> Unit, onOpen: (Long) -> Unit, onShare: () -> Unit): ReaderHeaderActions? {
    if (own) return null
    return ReaderHeaderActions(
        share = { ReaderShareAction(onShare) },
        copy = { ReaderCopyAction(this, onSave, onOpen) },
        emphasizeCopy = unsaved && showing == Showing.Mine,
    )
}

@Composable
internal fun ReaderCopyAction(
    state: CommunityListUiState.Success,
    onSaveClick: () -> Unit,
    onOpenSaved: (Long) -> Unit,
) {
    val savedId = state.savedId.takeUnless { state.unsaved }
    val primary = state.unsaved && state.showing == Showing.Mine
    Button(
        colors = if (primary) ButtonDefaults.buttonColors() else ButtonDefaults.outlinedButtonColors(),
        border = if (primary) null else ButtonDefaults.outlinedButtonBorder(savedId != null || !state.saving),
        onClick = { if (savedId != null) onOpenSaved(savedId) else onSaveClick() },
        enabled = savedId != null || !state.saving,
        contentPadding = PaddingValues(start = 12.dp, end = 16.dp),
        modifier = Modifier
            .testTag(if (savedId != null) CommunityListTestTags.OPEN_SAVED else CommunityListTestTags.SAVE),
    ) {
        if (state.savedId == null) {
            BookmarkAddIcon(18.dp, LocalContentColor.current)
            Spacer(Modifier.width(8.dp))
        }
        Column {
            ReaderCopyLabel(state)
            if (!state.signedIn) Text(stringResource(R.string.reader_on_device), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
internal fun ReaderShareAction(onClick: () -> Unit, enabled: Boolean = true) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        // Tight enough to stand beside Play and the copy on a 360 dp phone in English.
        contentPadding = PaddingValues(horizontal = 4.dp),
        modifier = Modifier.widthIn(min = 48.dp, max = 120.dp).heightIn(min = 48.dp).testTag(CommunityListTestTags.SHARE_LINK),
    ) {
        ShareIcon(18.dp, LocalContentColor.current)
        Spacer(Modifier.width(6.dp))
        Text(stringResource(BoardR.string.share_button), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** The first edit changes the label while the user's finger is still over the board: it keeps the room of both. */
@Composable
private fun ReaderCopyLabel(state: CommunityListUiState.Success) {
    val hasCopy = state.savedId != null
    val original = stringResource(if (hasCopy) R.string.reader_open_copy else R.string.reader_save_copy)
    val edited = stringResource(if (hasCopy) R.string.reader_update_copy else R.string.reader_save_my_version)
    val style = LocalTextStyle.current
    val measurer = rememberTextMeasurer()
    Text(
        text = if (state.unsaved) edited else original,
        modifier = Modifier.layout { measurable, constraints ->
            val limits = constraints.copy(minWidth = 0, minHeight = 0)
            val first = measurer.measure(original, style, constraints = limits).size
            val second = measurer.measure(edited, style, constraints = limits).size
            val label = measurable.measure(constraints)
            // Both labels' room, wide and tall: Share beside it must not move to another line at the first edit.
            val width = maxOf(label.width, first.width, second.width).coerceAtMost(constraints.maxWidth)
            val height = maxOf(label.height, first.height, second.height)
            layout(width, height) { label.placeRelative((width - label.width) / 2, (height - label.height) / 2) }
        },
    )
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
    get() = when {
        savedId != null && unsaved -> R.string.reader_update_copy
        savedId != null -> R.string.reader_open_copy
        unsaved -> R.string.reader_save_my_version
        else -> R.string.reader_save_copy
    }
