package com.artiuillab.tieryourlife.feature.community.presentation.explore

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artiuillab.tieryourlife.core.theme.ui.openNotificationSettings
import com.artiuillab.tieryourlife.core.theme.ui.rememberNotificationPermission
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.push.domain.SearchWaits

/** What «Notify me» under an empty search shows and does; none where the screen does not offer it. */
class NotifyMe(
    val waiting: Set<String>,
    val problem: NotifyProblem?,
    val onNotify: (String) -> Unit,
    val onCancel: (String) -> Unit,
    val onOpenSettings: () -> Unit,
)

internal val LocalNotifyMe = staticCompositionLocalOf<NotifyMe?> { null }

/** Community's search offers «Notify me»; a section's or a topic's does not. */
@Composable
fun ProvideNotifyMe(viewModel: NotifyMeViewModel = hiltViewModel(), content: @Composable () -> Unit) {
    val waiting by viewModel.waiting.collectAsStateWithLifecycle()
    val problem by viewModel.problem.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Kept across the system's dialog: its answer is for the search asked about.
    var asked by rememberSaveable { mutableStateOf("") }
    val permission = rememberNotificationPermission(onAsked = viewModel::asked) { allowed -> viewModel.notify(asked, allowed) }
    val notifyMe = NotifyMe(
        waiting = waiting,
        problem = problem,
        onNotify = { query ->
            asked = query
            viewModel.pressed()
            permission()
        },
        onCancel = viewModel::cancel,
        onOpenSettings = { context.openNotificationSettings(viewModel.blockedChannel()) },
    )
    CompositionLocalProvider(LocalNotifyMe provides notifyMe, content = content)
}

@Composable
internal fun NotifyMeBlock(query: String, notifyMe: NotifyMe) {
    val waiting = SearchWaits.key(query) in notifyMe.waiting
    val problem = notifyMe.problem?.takeIf { SearchWaits.key(it.query) == SearchWaits.key(query) }?.kind
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp).testTag(ExploreTestTags.NOTIFY_ME),
    ) {
        when {
            waiting -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.search_notify_waiting),
                    modifier = Modifier.testTag(ExploreTestTags.NOTIFY_WAITING),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(" · ", color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { notifyMe.onCancel(query) }, modifier = Modifier.testTag(ExploreTestTags.NOTIFY_CANCEL)) {
                    Text(stringResource(R.string.search_notify_cancel))
                }
            }

            problem == NotifyProblem.Kind.Off -> {
                Line(stringResource(R.string.search_notify_off))
                TextButton(onClick = notifyMe.onOpenSettings, modifier = Modifier.testTag(ExploreTestTags.NOTIFY_OPEN_SETTINGS)) {
                    Text(stringResource(R.string.search_notify_open_settings))
                }
            }

            else -> {
                FilledTonalButton(
                    onClick = { notifyMe.onNotify(query) },
                    modifier = Modifier
                        .widthIn(max = EMPTY_SEARCH_BUTTON)
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag(ExploreTestTags.NOTIFY_BUTTON),
                ) {
                    Text(stringResource(R.string.search_notify_me), textAlign = TextAlign.Center)
                }
                problem?.let { kind ->
                    Spacer(Modifier.height(8.dp))
                    Line(
                        stringResource(
                            when (kind) {
                                NotifyProblem.Kind.TooMany -> R.string.search_notify_too_many
                                NotifyProblem.Kind.NotKept -> R.string.search_notify_not_kept
                                else -> R.string.search_notify_failed
                            },
                        ),
                        error = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun Line(text: String, error: Boolean = false) {
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodyMedium,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
