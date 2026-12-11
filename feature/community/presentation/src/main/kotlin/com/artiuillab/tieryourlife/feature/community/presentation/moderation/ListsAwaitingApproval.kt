package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.artiuillab.tieryourlife.core.theme.layout.systemBarsContentPadding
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
@Composable
internal fun ListsAwaitingApproval(
    state: ListApprovalState,
    onApprove: (String) -> Unit,
    onRemove: (PublishedListSummary) -> Unit,
    onOpen: (String) -> Unit,
    onRetry: () -> Unit,
) {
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
                    onAction = onRetry,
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
                    AwaitingCard(
                        list = list,
                        busy = state.busy != null,
                        onOpen = { onOpen(list.id) },
                        onApprove = { onApprove(list.id) },
                        onRemove = { onRemove(list) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AwaitingCard(
    list: PublishedListSummary,
    busy: Boolean,
    onOpen: () -> Unit,
    onApprove: () -> Unit,
    onRemove: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(16.dp),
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
                Text(
                    list.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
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
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            TextButton(
                onClick = onRemove,
                enabled = !busy,
                modifier = Modifier.heightIn(min = 48.dp).testTag(ModerationTestTags.remove(list.id)),
            ) { Text(stringResource(R.string.approvals_remove)) }
            Button(
                onClick = onApprove,
                enabled = !busy,
                modifier = Modifier.heightIn(min = 48.dp).testTag(ModerationTestTags.approve(list.id)),
            ) { Text(stringResource(R.string.moderation_approve)) }
        }
    }
}
