package com.artiuillab.tieryourlife.feature.tier.presentation.trash.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.feature.tier.domain.model.TrashEntry
import com.artiuillab.tieryourlife.feature.tier.presentation.R
import com.artiuillab.tieryourlife.feature.tier.presentation.trash.TrashTestTags
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

@Composable
internal fun RemoveConfirmDialog(entry: TrashEntry.DeletedList, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val body = stringResource(
        R.string.remove_dialog_body_list,
        entry.title,
        pluralStringResource(ThemeR.plurals.list_items_count, entry.itemCount, entry.itemCount),
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(TrashTestTags.REMOVE_DIALOG),
        title = { Text(stringResource(R.string.remove_dialog_title), style = MaterialTheme.typography.headlineSmall) },
        text = { DeletedForever(body, entry.cardsWithNotes) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag(TrashTestTags.REMOVE_CONFIRM),
            ) { Text(stringResource(R.string.action_remove)) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag(TrashTestTags.REMOVE_CANCEL),
            ) { Text(stringResource(ThemeR.string.action_cancel)) }
        },
    )
}

/** What goes, and the person's own words with it when some of the cards have them. */
@Composable
private fun DeletedForever(body: String, cardsWithNotes: Int) {
    val style = MaterialTheme.typography.bodyMedium
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(body, style = style, color = color)
        if (cardsWithNotes > 0) Text(pluralStringResource(R.plurals.remove_dialog_notes, cardsWithNotes, cardsWithNotes), style = style, color = color)
    }
}

@Composable
internal fun EmptyTrashDialog(entryCount: Int, cardsWithNotes: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val entryCountText = pluralStringResource(ThemeR.plurals.trash_entry_count, entryCount, entryCount)

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(TrashTestTags.EMPTY_TRASH_DIALOG),
        title = {
            Text(stringResource(R.string.empty_trash_dialog_title), style = MaterialTheme.typography.headlineSmall)
        },
        text = { DeletedForever(stringResource(R.string.empty_trash_dialog_body, entryCountText), cardsWithNotes) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag(TrashTestTags.EMPTY_TRASH_CONFIRM),
            ) { Text(stringResource(R.string.action_empty_trash)) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag(TrashTestTags.EMPTY_TRASH_CANCEL),
            ) { Text(stringResource(ThemeR.string.action_cancel)) }
        },
    )
}
