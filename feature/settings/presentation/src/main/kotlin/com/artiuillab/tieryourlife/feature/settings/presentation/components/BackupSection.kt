package com.artiuillab.tieryourlife.feature.settings.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.type.TierYourLifeType
import com.artiuillab.tieryourlife.feature.settings.presentation.R
import com.artiuillab.tieryourlife.feature.settings.presentation.SettingsTestTags
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BackupRefusal
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BackupSettings

/**
 * No status on purpose: "backed up · 2 minutes ago" teaches people to come
 * and check. The one line that does appear is for the silence that costs
 * somebody their boards.
 */
@Composable
internal fun BackupSection(
    settings: BackupSettings,
    stuckSince: String?,
    onBackUpChange: (Boolean) -> Unit,
    onPicturesOnWifiOnlyChange: (Boolean) -> Unit,
) {
    Column(Modifier.testTag(SettingsTestTags.BACKUP_ROW)) {
        SwitchRow(
            label = stringResource(R.string.settings_backup_label),
            supporting = stringResource(R.string.settings_backup_sub),
            checked = settings.on,
            testTag = SettingsTestTags.BACKUP_SWITCH,
            onCheckedChange = onBackUpChange,
        )
        if (settings.on) {
            SwitchRow(
                label = stringResource(R.string.settings_backup_pictures_label),
                supporting = stringResource(
                    R.string.settings_backup_pictures_sub,
                    readableSize(settings.storedBytes),
                ),
                checked = settings.picturesOnWifiOnly,
                testTag = SettingsTestTags.BACKUP_PICTURES_SWITCH,
                onCheckedChange = onPicturesOnWifiOnlyChange,
            )
        }
        val refusal = settings.refusal?.takeIf { settings.on }
        // A refusal first: it says which board and why, where a day's silence only guesses.
        val trouble = when {
            refusal != null -> stringResource(refusal.reason.message(), refusal.boardTitle)
            stuckSince != null -> stringResource(R.string.settings_backup_stuck, stuckSince)
            else -> null
        }
        if (trouble != null) {
            Text(
                text = trouble,
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                    .testTag(SettingsTestTags.BACKUP_STUCK),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        // A privacy boundary, not a feature description.
        Text(
            text = stringResource(R.string.settings_backup_note),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            style = TierYourLifeType.current.supportingLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun BackupRefusal.Reason.message(): Int = when (this) {
    BackupRefusal.Reason.TooLarge -> R.string.settings_backup_refused_too_large
    BackupRefusal.Reason.TooManyTiers -> R.string.settings_backup_refused_too_many_tiers
    BackupRefusal.Reason.TooManyCards -> R.string.settings_backup_refused_too_many_cards
    BackupRefusal.Reason.TooManyTrashed -> R.string.settings_backup_refused_too_many_trashed
    BackupRefusal.Reason.TooManyBoards -> R.string.settings_backup_refused_too_many
    BackupRefusal.Reason.NotAccepted -> R.string.settings_backup_refused_not_accepted
}

/** Asked only on the way off: "off" has to mean the copy is gone. */
@Composable
internal fun StopBackingUpDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(SettingsTestTags.BACKUP_OFF_DIALOG),
        title = { Text(stringResource(R.string.settings_backup_off_title)) },
        text = { Text(stringResource(R.string.settings_backup_off_body)) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag(SettingsTestTags.BACKUP_OFF_CONFIRM),
            ) {
                Text(
                    text = stringResource(R.string.settings_backup_off_confirm),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_backup_off_cancel))
            }
        },
    )
}

@Composable
internal fun SwitchRow(
    label: String,
    supporting: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .testTag(testTag)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = supporting,
                style = TierYourLifeType.current.supportingLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** Whole megabytes above a megabyte: nobody reads the decimal. */
internal fun readableSize(bytes: Long): String = when {
    bytes >= MEGABYTE -> "${bytes / MEGABYTE} MB"
    bytes > 0 -> "${(bytes + KILOBYTE - 1) / KILOBYTE} KB"
    else -> "0 KB"
}

private const val KILOBYTE = 1024L
private const val MEGABYTE = KILOBYTE * KILOBYTE
