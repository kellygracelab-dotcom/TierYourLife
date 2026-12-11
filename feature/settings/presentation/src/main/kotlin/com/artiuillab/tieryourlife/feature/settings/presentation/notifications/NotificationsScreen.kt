package com.artiuillab.tieryourlife.feature.settings.presentation.notifications

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artiuillab.tieryourlife.core.theme.layout.BarredScreen
import com.artiuillab.tieryourlife.core.theme.layout.CenteredContent
import com.artiuillab.tieryourlife.core.theme.layout.ColumnAlignedTopBar
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.ui.BackIcon
import com.artiuillab.tieryourlife.core.theme.ui.OnResumeEffect
import com.artiuillab.tieryourlife.core.theme.ui.openNotificationSettings
import com.artiuillab.tieryourlife.core.theme.ui.rememberTurnOnNotifications
import com.artiuillab.tieryourlife.feature.push.domain.PushChannel
import com.artiuillab.tieryourlife.feature.push.domain.PushState
import com.artiuillab.tieryourlife.feature.settings.presentation.R
import com.artiuillab.tieryourlife.feature.settings.presentation.components.SettingsGroup
import com.artiuillab.tieryourlife.feature.settings.presentation.components.SettingsGroupDivider
import com.artiuillab.tieryourlife.feature.settings.presentation.components.SwitchRow
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

@Composable
fun NotificationsScreen(onBack: () -> Unit, viewModel: NotificationsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    OnResumeEffect(onResume = viewModel::recheck)
    val turnOn = rememberTurnOnNotifications(onDone = viewModel::recheck)
    NotificationsScreenContent(
        state = state,
        onBack = onBack,
        onChoose = { channel, on ->
            // Off in the system for this one channel: only the system can turn it back on.
            if (on && channel in state.blocked) context.openNotificationSettings(channel.id) else viewModel.choose(channel, on)
        },
        onOpenSettings = turnOn,
    )
}

/**
 * Settings → Notifications (Design's brief of 11.12, П6): a switch for each
 * kind, Admin only on the owner's phone; with the system's switch off, one
 * line saying so and the way to the system's settings instead.
 */
@Composable
fun NotificationsScreenContent(
    state: PushState,
    onBack: () -> Unit,
    onChoose: (PushChannel, Boolean) -> Unit = { _, _ -> },
    onOpenSettings: () -> Unit = {},
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        CenteredContent(max = ContentWidth.Reading, modifier = Modifier.fillMaxSize().testTag(NotificationsTestTags.SCREEN)) {
            BarredScreen(bar = { TopBar(onBack) }) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(bottom = 32.dp),
                ) {
                    if (!state.allowed) {
                        SystemOff(onOpenSettings)
                    } else {
                        SettingsGroup(title = stringResource(R.string.settings_notifications)) {
                            val shown = PushChannel.entries.filter { it != PushChannel.Admin || state.owner }
                            shown.forEachIndexed { index, channel ->
                                if (index > 0) SettingsGroupDivider()
                                SwitchRow(
                                    label = stringResource(channel.nameRes),
                                    supporting = stringResource(channel.aboutRes),
                                    checked = channel in state.chosen && channel !in state.blocked,
                                    testTag = NotificationsTestTags.switch(channel),
                                    onCheckedChange = { onChoose(channel, it) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemOff(onOpenSettings: () -> Unit) {
    Column(Modifier.padding(horizontal = 28.dp, vertical = 24.dp).testTag(NotificationsTestTags.SYSTEM_OFF)) {
        Text(
            text = stringResource(R.string.notifications_system_off),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(16.dp))
        FilledTonalButton(onClick = onOpenSettings, modifier = Modifier.testTag(NotificationsTestTags.OPEN_SETTINGS)) {
            Text(stringResource(R.string.notifications_open_settings))
        }
    }
}

@Composable
private fun TopBar(onBack: () -> Unit) {
    val backDescription = stringResource(ThemeR.string.tier_detail_content_description_back)
    ColumnAlignedTopBar(
        title = stringResource(R.string.settings_notifications),
        contentMax = ContentWidth.Reading,
        navigation = {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp).semantics { contentDescription = backDescription },
            ) { BackIcon() }
        },
    )
}

private val PushChannel.nameRes: Int
    get() = when (this) {
        PushChannel.Admin -> R.string.notifications_admin
        PushChannel.AskedFor -> R.string.notifications_asked_for
        PushChannel.News -> R.string.notifications_news
    }

private val PushChannel.aboutRes: Int
    get() = when (this) {
        PushChannel.Admin -> R.string.notifications_admin_about
        PushChannel.AskedFor -> R.string.notifications_asked_for_about
        PushChannel.News -> R.string.notifications_news_about
    }

object NotificationsTestTags {
    const val SCREEN = "notifications_screen"
    const val SYSTEM_OFF = "notifications_system_off"
    const val OPEN_SETTINGS = "notifications_open_settings"

    fun switch(channel: PushChannel) = "notifications_switch_${channel.id}"
}
