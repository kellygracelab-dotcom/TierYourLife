package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.systemBarsContentPadding
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.components.chipsItem
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.components.stateItem
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

@Composable
internal fun ListsAwaitingApproval(
    state: ListApprovalState,
    onApprove: (String) -> Unit,
    onOpen: (String) -> Unit,
    onRetry: () -> Unit,
    chips: (@Composable () -> Unit)?,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = systemBarsContentPadding(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        chipsItem(chips)
        when (state) {
            ListApprovalState.Loading -> stateItem { CircularProgressIndicator() }
            ListApprovalState.Failed -> stateItem {
                Column {
                    Text(stringResource(R.string.approvals_load_failed))
                    TextButton(onClick = onRetry) { Text(stringResource(ThemeR.string.action_try_again)) }
                }
            }
            is ListApprovalState.Ready -> if (state.lists.isEmpty()) {
                stateItem { Text(stringResource(R.string.approvals_empty)) }
            } else {
                items(state.lists, key = { it.id }) { list ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            TextButton(onClick = { onOpen(list.id) }) { Text(list.title, style = MaterialTheme.typography.titleMedium) }
                            if (!list.anonymous && list.authorName.isNotBlank()) Text(list.authorName)
                            Button(onClick = { onApprove(list.id) }, enabled = state.busy == null) {
                                Text(stringResource(R.string.moderation_approve))
                            }
                            if (state.failed == list.id) Text(stringResource(R.string.approvals_not_approved))
                        }
                    }
                }
            }
        }
    }
}
