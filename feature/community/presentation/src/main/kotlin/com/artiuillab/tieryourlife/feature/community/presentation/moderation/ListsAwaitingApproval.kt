package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.artiuillab.tieryourlife.core.theme.color.TierYourLifeMedia
import com.artiuillab.tieryourlife.core.theme.layout.systemBarsContentPadding
import com.artiuillab.tieryourlife.feature.community.domain.model.AdultTopic
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.components.reportAuthorName
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.components.stateItem
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

/**
 * Awaiting approval, as the website has it: list after list, opened by a tap,
 * with Remove and Approve along the bottom of each. A decided card goes and
 * the next comes up.
 */
internal class ApprovalCalls(
    val onApprove: (String) -> Unit,
    val onApproveOffHome: (String) -> Unit,
    val onRemove: (PublishedListSummary) -> Unit,
    val onOpen: (String) -> Unit,
    val onRetry: () -> Unit,
    val onRefresh: () -> Unit = onRetry,
    val texts: CardTextsQueue = CardTextsQueue(),
)

@Composable
internal fun ListsAwaitingApproval(state: ListApprovalState, calls: ApprovalCalls) {
    PullToRefreshBox(
        isRefreshing = (state as? ListApprovalState.Ready)?.refreshing == true,
        onRefresh = calls.onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        ApprovalList(state, calls)
    }
}

@Composable
private fun ApprovalList(state: ListApprovalState, calls: ApprovalCalls) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = systemBarsContentPadding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (state) {
            ListApprovalState.Loading -> stateItem { CircularProgressIndicator() }
            ListApprovalState.Failed -> stateItem {
                Message(
                    title = stringResource(R.string.approvals_load_failed),
                    body = stringResource(R.string.home_community_failed_body),
                    action = stringResource(ThemeR.string.action_try_again),
                    onAction = calls.onRetry,
                )
            }
            is ListApprovalState.Ready -> if (state.lists.isEmpty()) {
                stateItem {
                    Message(
                        title = stringResource(R.string.approvals_empty),
                        body = stringResource(R.string.approvals_empty_body),
                        action = null,
                        onAction = {},
                    )
                }
            } else {
                items(state.lists, key = { it.id }) { list ->
                    AwaitingCard(list = list, busy = state.busy != null, calls = calls)
                }
            }
        }
    }
}

@Composable
private fun AwaitingCard(list: PublishedListSummary, busy: Boolean, calls: ApprovalCalls) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { calls.onOpen(list.id) }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val picture = list.coverImageUrl ?: list.previewImages.firstOrNull()
            if (picture != null) {
                AsyncImage(
                    model = picture,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)),
                )
            }
            Column(Modifier.weight(1f).padding(start = if (picture != null) 16.dp else 0.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        list.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    list.adultTopic?.let { HintChip(it, list.id) }
                }
                Text(
                    reportAuthorName(list.authorName, list.anonymous),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    pluralStringResource(R.plurals.explore_cards, list.itemCount, list.itemCount.toString()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        ListCardTexts(list.id, list.noteCards, calls.texts, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
        val mayApprove = !busy && calls.texts.state[list.id].mayApprove(list.noteCards)
        // Three buttons are wider than a phone: the row wraps, the last staying at the end.
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TextButton(
                onClick = { calls.onRemove(list) },
                enabled = !busy,
                modifier = Modifier.heightIn(min = 48.dp).testTag(ModerationTestTags.remove(list.id)),
            ) { Text(stringResource(R.string.approvals_remove)) }
            OutlinedButton(
                onClick = { calls.onApproveOffHome(list.id) },
                enabled = mayApprove,
                modifier = Modifier.heightIn(min = 48.dp).testTag(ApprovalTestTags.approveOffHome(list.id)),
            ) { Text(stringResource(R.string.approvals_approve_off_home)) }
            FilledTonalButton(
                onClick = { calls.onApprove(list.id) },
                enabled = mayApprove,
                modifier = Modifier.heightIn(min = 48.dp).testTag(ModerationTestTags.approve(list.id)),
            ) { Text(stringResource(R.string.moderation_approve)) }
        }
    }
}

/** «Alcohol?»: the server found the words of an adult topic. Only a hint; staff decide. */
@Composable
private fun HintChip(topic: AdultTopic, listId: String) {
    val colour = TierYourLifeMedia.current.caution
    val text = when (topic) {
        AdultTopic.Alcohol -> R.string.approvals_hint_alcohol
        AdultTopic.Tobacco -> R.string.approvals_hint_tobacco
        AdultTopic.Drugs -> R.string.approvals_hint_drugs
        AdultTopic.Gambling -> R.string.approvals_hint_gambling
    }
    Text(
        text = stringResource(text),
        modifier = Modifier
            .border(1.dp, colour, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .testTag(ApprovalTestTags.hint(listId)),
        style = MaterialTheme.typography.labelMedium,
        color = colour,
        maxLines = 1,
    )
}
