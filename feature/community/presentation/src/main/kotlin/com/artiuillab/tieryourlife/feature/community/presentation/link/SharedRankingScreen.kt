package com.artiuillab.tieryourlife.feature.community.presentation.link

import android.text.BidiFormatter
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artiuillab.tieryourlife.core.settings.AppLinks
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.core.theme.ui.ActionFailedSnackbar
import com.artiuillab.tieryourlife.core.theme.ui.MoreIcon
import com.artiuillab.tieryourlife.core.theme.ui.OnResumeEffect
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportReason
import com.artiuillab.tieryourlife.feature.community.domain.model.SharedRanking
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.components.OnFiled
import com.artiuillab.tieryourlife.feature.community.presentation.components.ReportDialog
import com.artiuillab.tieryourlife.feature.community.presentation.components.ReportReceipt
import com.artiuillab.tieryourlife.feature.community.presentation.components.ReportSentDialog
import com.artiuillab.tieryourlife.feature.community.presentation.components.file
import com.artiuillab.tieryourlife.feature.community.presentation.components.shownName
import com.artiuillab.tieryourlife.feature.community.presentation.list.ReaderShareAction
import com.artiuillab.tieryourlife.feature.tier.board.ShownBoardFrame
import com.artiuillab.tieryourlife.feature.tier.board.ShownBoardPage
import com.artiuillab.tieryourlife.feature.tier.board.ShownByline
import com.artiuillab.tieryourlife.feature.tier.board.common.currentWordsTag
import com.artiuillab.tieryourlife.feature.tier.board.share.rememberSharePlacingLink
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

/** Where the page leads. */
class SharedRankingWays(
    val onBack: () -> Unit = {},
    /** The list the placing is of; [toRank] opens it on the reader's own placing. */
    val onOpenList: (listId: String, toRank: Boolean) -> Unit = { _, _ -> },
    val onOpenBoard: (Long) -> Unit = {},
    val onOpenCommunity: () -> Unit = {},
)

@Composable
fun SharedRankingScreen(ways: SharedRankingWays, viewModel: SharedRankingViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    OnResumeEffect(viewModel::returned)
    val editing = remember(ways, viewModel) {
        SharedRankingWays(ways.onBack, ways.onOpenList, onOpenBoard = { id ->
            viewModel.editing()
            ways.onOpenBoard(id)
        }, ways.onOpenCommunity)
    }
    SharedRankingContent(state, editing, onRetry = viewModel::retry, onReport = viewModel::report, userMessages = viewModel.userMessages)
}

@Composable
fun SharedRankingContent(
    state: SharedRankingUiState,
    ways: SharedRankingWays,
    onRetry: () -> Unit = {},
    onReport: (ReportReason, String?, OnFiled) -> Unit = { _, _, _ -> },
    userMessages: Flow<UserMessage> = emptyFlow(),
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Box(Modifier.fillMaxSize()) {
            when (state) {
                SharedRankingUiState.Loading -> SharedRankingSkeleton(ways.onBack)
                is SharedRankingUiState.Shown -> ShownRanking(state, ways, onReport)
                is SharedRankingUiState.TurnedOff -> TurnedOff(state.listId, ways)
                SharedRankingUiState.Missing -> LinkTrouble(
                    title = stringResource(R.string.shared_ranking_unavailable_title),
                    body = stringResource(R.string.shared_ranking_unavailable_body),
                    action = stringResource(R.string.explore_title_community),
                    onAction = ways.onOpenCommunity,
                    onBack = ways.onBack,
                )
                SharedRankingUiState.Failed -> LinkTrouble(
                    title = stringResource(R.string.shared_ranking_failed),
                    body = null,
                    action = stringResource(ThemeR.string.action_try_again),
                    onAction = onRetry,
                    onBack = ways.onBack,
                )
            }
            ActionFailedSnackbar(userMessages)
        }
    }
}

@Composable
private fun TurnedOff(listId: String?, ways: SharedRankingWays) = LinkTrouble(
    title = stringResource(R.string.link_off_title),
    body = stringResource(if (listId == null) R.string.link_off_body_gone else R.string.link_off_body),
    action = stringResource(if (listId == null) R.string.explore_title_community else R.string.link_off_open_list),
    onAction = { if (listId == null) ways.onOpenCommunity() else ways.onOpenList(listId, false) },
    onBack = ways.onBack,
)

@Composable
private fun ShownRanking(state: SharedRankingUiState.Shown, ways: SharedRankingWays, onReport: (ReportReason, String?, OnFiled) -> Unit) {
    val ranking = state.ranking
    val languageTag = currentWordsTag(ranking.list.language)
    val board = remember(ranking, languageTag) { ranking.boardIn(languageTag) }
    val sendLink = rememberSharePlacingLink()
    var reporting by remember { mutableStateOf(false) }
    ShownBoardPage(
        list = board,
        frame = ShownBoardFrame(
            byline = byline(ranking),
            onBack = ways.onBack,
            share = { worded -> ReaderShareAction(onClick = { sendLink(board, "${AppLinks.SITE}/r/${ranking.code}", ranking.mine) }, worded = worded) },
            overflow = if (ranking.hasOwnCards && !ranking.mine) ({ ReportMenu { reporting = true } }) else null,
            action = pageAction(state, ways),
            footer = if (ranking.listAvailable) null else ({ ListGoneLine() }),
        ),
    )
    LinkReport(asking = reporting, onDismiss = { reporting = false }, onReport = onReport)
}

/** Whose list it is, unless it stands without an author, and who placed it. */
@Composable
private fun byline(ranking: SharedRanking): ShownByline {
    val placedBy = stringResource(if (ranking.mine) R.string.shared_ranking_by_you else R.string.shared_ranking_by_visitor)
    // A name in Latin keeps its full stop on its own side of an Arabic line.
    val direction = BidiFormatter.getInstance(LocalConfiguration.current.locales[0])
    val author = ranking.author?.let { stringResource(R.string.community_by_author, direction.unicodeWrap(shownName(it))) }
    return ShownByline(author, placedBy)
}

/** A visitor's way to a placing of their own, or whoever placed it back to theirs. */
private fun pageAction(state: SharedRankingUiState.Shown, ways: SharedRankingWays): (@Composable (Modifier) -> Unit)? {
    val listId = state.ranking.list.summary.id
    return when (val own = state.own) {
        is OwnPlacing.OnBoard -> { modifier -> EditButton(modifier) { ways.onOpenBoard(own.id) } }
        OwnPlacing.OnTheList -> { modifier -> EditButton(modifier) { ways.onOpenList(listId, true) } }
        null -> if (state.ranking.mine || !state.ranking.listAvailable) {
            null
        } else {
            { modifier ->
                Button(onClick = { ways.onOpenList(listId, true) }, modifier = modifier.testTag(SharedRankingTestTags.RANK_THIS)) {
                    Text(stringResource(R.string.shared_ranking_rank_this))
                }
            }
        }
    }
}

@Composable
private fun EditButton(modifier: Modifier, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, modifier = modifier.testTag(SharedRankingTestTags.EDIT)) {
        Text(stringResource(R.string.shared_ranking_edit))
    }
}

@Composable
private fun ListGoneLine() {
    Text(
        text = stringResource(R.string.shared_ranking_list_gone),
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp).testTag(SharedRankingTestTags.LIST_GONE),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** The person's own cards are in no list, so they are reported from here (CONTRACT, 26.12). */
@Composable
private fun ReportMenu(onReport: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val description = stringResource(ThemeR.string.tier_detail_content_description_more)
    Box {
        IconButton(
            onClick = { open = true },
            modifier = Modifier.size(48.dp).semantics { contentDescription = description }.testTag(SharedRankingTestTags.MORE),
        ) { MoreIcon() }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.report_ranking)) },
                onClick = {
                    open = false
                    onReport()
                },
                modifier = Modifier.testTag(SharedRankingTestTags.REPORT),
            )
        }
    }
}

@Composable
private fun LinkReport(asking: Boolean, onDismiss: () -> Unit, onReport: (ReportReason, String?, OnFiled) -> Unit) {
    val receipt = remember { mutableStateOf<ReportReceipt<Unit>?>(null) }
    if (asking) {
        ReportDialog(
            title = stringResource(R.string.report_ranking),
            onDismiss = onDismiss,
            onSend = { reason, note ->
                onDismiss()
                receipt.file(Unit) { filed -> onReport(reason, note, filed) }
            },
        )
    }
    receipt.value?.let { filed ->
        ReportSentDialog(
            authorName = null,
            sent = filed.sent,
            title = stringResource(R.string.report_filed_title),
            onDismiss = { receipt.value = null },
            onHideAuthor = {},
        )
    }
}

object SharedRankingTestTags {
    const val RANK_THIS = "shared_ranking_rank_this"
    const val EDIT = "shared_ranking_edit"
    const val LIST_GONE = "shared_ranking_list_gone"
    const val MORE = "shared_ranking_more"
    const val REPORT = "shared_ranking_report"
    const val LOADING = "shared_ranking_loading"
    const val WAITING_ROW = "shared_ranking_waiting_row"
    const val TROUBLE = "shared_ranking_trouble"
}
