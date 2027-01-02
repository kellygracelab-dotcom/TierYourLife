package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.feature.community.domain.model.Ranking
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportReason
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.components.OnFiled
import com.artiuillab.tieryourlife.feature.community.presentation.components.ReportDialog
import com.artiuillab.tieryourlife.feature.community.presentation.components.ReportReceipt
import com.artiuillab.tieryourlife.feature.community.presentation.components.ReportSentDialog
import com.artiuillab.tieryourlife.feature.community.presentation.components.file
import com.artiuillab.tieryourlife.feature.tier.board.common.sectionLabel
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.PlacedTray
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.SubtitleLink
import com.artiuillab.tieryourlife.feature.tier.board.R as BoardR

/** "Anime · 25 cards" under the title: where the list is filed and how many cards it holds. */
@Composable
internal fun sectionAndCards(loaded: CommunityListUiState.Success): String {
    val count = cardsText(loaded.list.tiers.sumOf { it.items.size })
    val section = loaded.section?.let { sectionLabel(it) } ?: return count
    return stringResource(BoardR.string.board_header_counts, section, count)
}

/** "4 rankings" after the section and cards on someone else's list, or "Rankings" while nobody has shown one. */
@Composable
internal fun rankingsLink(loaded: CommunityListUiState.Success, onOpen: () -> Unit): SubtitleLink? {
    return if (loaded.own) null else SubtitleLink(rankingsLinkText(loaded.rankingCount), onOpen)
}

@Composable
internal fun rankingsLinkText(count: Int): String =
    if (count > 0) pluralStringResource(R.plurals.community_rankings_count, count, count) else stringResource(R.string.community_rankings_title)

/** Under the title: the author and the list this one was changed from. */
@Composable
internal fun UnderTheTitle(
    loaded: CommunityListUiState.Success,
    onOpenList: (String) -> Unit,
    onSeeTheirs: () -> Unit,
    onShowMine: () -> Unit = {},
) {
    // One of the app's own lists has no line to pin here; somebody's anonymous one has a line that leads nowhere.
    if (loaded.own) {
        OwnListLine(loaded)
    }
    WhereItCameFrom(loaded, onOpenList)
    YourVersionLine(loaded, onSeeTheirs, onShowMine = onShowMine)
}

/** The list this one was changed from, and a house list's source. */
@Composable
internal fun WhereItCameFrom(loaded: CommunityListUiState.Success, onOpenList: (String) -> Unit) {
    val basedOn = loaded.basedOn
    if (basedOn != null) {
        BasedOnLine(basedOn = basedOn, onOpen = { onOpenList(basedOn.id) })
    }
    loaded.source?.let { SourceLine(it) }
}

/**
 * What the reader does with the board, in the pool sheet's strip: whose
 * arrangement is on screen, the save (or the copy once there is one), and
 * under them the sentence that explains the button.
 */
@Composable
internal fun ReaderStrip(
    state: CommunityListUiState.Success,
    lifted: Boolean,
    onShow: (Showing) -> Unit,
    onOwnBoard: () -> Unit,
    onShareLink: () -> Unit,
    onTurnGame: () -> Unit,
    onStartOver: () -> Unit,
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
        // The caption above the tiers identifies this view. Keep the way back within reach.
        if (state.peeking) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Spacer(Modifier.weight(1f))
                BackToYoursButton(onClick = { onShow(Showing.Mine) })
            }
            return@Column
        }
        if (state.pickedUp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PickedUpText(Modifier.weight(1f))
                StartOverButton(onStartOver)
            }
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                if (state.foldsToRankIt && !lifted) {
                    RankItYourselfLine()
                } else if ((!state.nothingToSaveYet || lifted) && !state.statusAboveTiers) {
                    StripStatus(state, lifted, Modifier.padding(top = 4.dp))
                }
            }
            GameStepButton(state, onTurnGame)
        }
    }
}

/**
 * The tray once nothing is left in it: one line with Undo and the plus. Work
 * picked up from an earlier visit keeps its own line above, with Start over.
 */
@Composable
internal fun placedTray(state: CommunityListUiState.Success, lifted: Boolean, onTurnGame: () -> Unit, onShare: () -> Unit): PlacedTray? {
    if (state.own || state.peeking || state.pickedUp) return null
    val startsYours = lifted && state.dropStartsYours
    return PlacedTray(
        line = when {
            startsYours -> { -> StripStatus(state, lifted) }
            state.foldsToRankIt -> { -> RankItYourselfLine() }
            else -> null
        },
        end = { GameStepButton(state, onTurnGame) },
        onShare = onShare,
    )
}

/** Said until the first change: the reader's work from an earlier visit is where they left it. */
@Composable
private fun PickedUpText(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.community_picked_up),
        modifier = modifier.testTag(CommunityListTestTags.PICKED_UP),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun StartOverButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = STEP_PADDING),
        modifier = modifier
            .height(GAME_STEP_HEIGHT)
            .testTag(CommunityListTestTags.START_OVER),
    ) {
        Text(stringResource(R.string.community_start_over), maxLines = 1)
    }
}

/**
 * Undo after a game, and Redo after that: the board before the game and its
 * result, for as long as nothing else changes on the board. It stays on the
 * page, so an offer opening over the board takes nothing away.
 */
@Composable
private fun GameStepButton(state: CommunityListUiState.Success, onTurnGame: () -> Unit, modifier: Modifier = Modifier) {
    val step = state.gameStep ?: GameStep.Undo.takeIf { state.unsaved } ?: return
    TextButton(
        onClick = onTurnGame,
        contentPadding = PaddingValues(horizontal = STEP_PADDING),
        modifier = modifier
            .height(GAME_STEP_HEIGHT)
            .testTag(CommunityListTestTags.GAME_STEP),
    ) {
        Text(stringResource(if (step == GameStep.Undo) R.string.community_action_undo else R.string.community_action_redo), maxLines = 1)
    }
}

private val GAME_STEP_HEIGHT = 32.dp
private val STEP_PADDING = 12.dp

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

/** What the reader's copy is, in the words of the strip's sentence. */
private val CommunityListUiState.Success.statusRes: Int
    get() = when {
        own -> R.string.community_own_list_line
        unsaved -> R.string.community_version_unsaved
        savedId != null -> R.string.community_saved_to_your_lists
        arranged -> R.string.community_not_saved_yet
        // "Someone else's" would name an owner a list without an author does not have.
        editorial -> R.string.community_rank_it_your_way
        else -> R.string.community_someone_elses
    }

/** A card dropped on their placing, before the reader has a version, starts one. */
private val CommunityListUiState.Success.dropStartsYours: Boolean
    get() = !own && showing == Showing.Theirs && !peeking

@Composable
private fun StripStatus(state: CommunityListUiState.Success, lifted: Boolean, modifier: Modifier = Modifier) {
    Text(
        text = statusText(state, lifted),
        modifier = modifier.testTag(CommunityListTestTags.STATUS),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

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
internal fun ReaderStatusLine(
    state: CommunityListUiState.Success,
    lifted: Boolean,
    onTurnGame: () -> Unit,
    onStartOver: () -> Unit,
    saidAbove: Boolean,
) {
    if (state.peeking || (state.nothingToSaveYet && !lifted)) return
    Column {
        if (state.pickedUp) {
            PickedUpText()
            StartOverButton(onStartOver, Modifier.offset(x = -STEP_PADDING))
            return@Column
        }
        // Beside the rows the line above the tiers already says it is unsaved; said once (reader brief 09.12).
        if (!(saidAbove && state.statusAboveTiers)) {
            Text(
                text = statusText(state, lifted),
                modifier = Modifier.testTag(CommunityListTestTags.STATUS),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // Its letters under the note's and the title's; the padding hangs out (Designer, 23.12).
        GameStepButton(state, onTurnGame, Modifier.offset(x = -STEP_PADDING))
    }
}

internal fun ListPreview?.picturesWhile(arriving: Boolean): List<String> = if (arriving) this?.previewImages.orEmpty() else emptyList()

/** Reporting a reader's placing from the rankings sheet, and hiding its author without leaving the list. */
class RankingReports(
    val onReport: (Ranking, ReportReason, String?, OnFiled) -> Unit = { _, _, _, _ -> },
    val onHideAuthor: (uid: String, name: String) -> Unit = { _, _ -> },
)

/** A reader's placing reported from the rankings sheet, and the receipt once the server took it. */
@Composable
internal fun RankingReport(target: Ranking?, onDismiss: () -> Unit, reports: RankingReports) {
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
internal fun ListReport(
    /** What its note begins with; null while nothing is being reported. */
    about: String?,
    onDismiss: () -> Unit,
    authorName: String?,
    onReport: (ReportReason, String?, OnFiled) -> Unit,
    onBack: () -> Unit,
    onHideAuthor: () -> Unit,
) {
    val receipt = remember { mutableStateOf<ReportReceipt<Unit>?>(null) }
    if (about != null) {
        ReportDialog(
            about = about,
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
