package com.artiuillab.tieryourlife.feature.tier.board.components.sheets

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import com.artiuillab.tieryourlife.core.settings.takeWhole
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags

/** The website's Rename card: the name all selected, so typing replaces it; an empty name is not saved. */
@Composable
fun RenameCardDialog(name: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var field by rememberSaveable(name, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(name, selection = TextRange(0, name.length)))
    }
    val focusRequester = remember { FocusRequester() }
    val trimmed = field.text.trim()
    val save = { if (trimmed.isNotEmpty()) onSave(trimmed) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_card_title), style = MaterialTheme.typography.headlineSmall) },
        text = {
            // Asked at once, and again when the dialog's own window takes focus: on API 34 that comes a moment later.
            val windowFocused = LocalWindowInfo.current.isWindowFocused
            LaunchedEffect(windowFocused) { focusRequester.requestFocus() }
            OutlinedTextField(
                value = field,
                onValueChange = { field = it.copy(text = it.text.takeWhole(CARD_TITLE_MAX_LENGTH)) },
                label = { Text(stringResource(R.string.rename_card_field)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).testTag(TierDetailTestTags.RENAME_CARD_FIELD),
            )
        },
        confirmButton = {
            TextButton(
                onClick = save,
                enabled = trimmed.isNotEmpty(),
                modifier = Modifier.testTag(TierDetailTestTags.RENAME_CARD_SAVE),
            ) { Text(stringResource(R.string.rename_card_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.manual_dialog_cancel)) } },
    )
}
