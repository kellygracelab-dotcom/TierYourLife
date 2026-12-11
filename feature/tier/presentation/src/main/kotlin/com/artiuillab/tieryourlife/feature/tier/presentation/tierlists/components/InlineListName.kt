package com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import com.artiuillab.tieryourlife.core.settings.takeWhole
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.TierListsTestTags

/** The list whose name is being typed over in Your lists, and what to do with the name; null once it is done. */
internal class ListRename(val id: Long, val done: (String?) -> Unit)

internal val LocalListRename = compositionLocalOf<ListRename?> { null }

/**
 * A list's name become its own field, as on the website: Done or a tap
 * elsewhere keeps it, Back keeps the old one, and an empty name is not kept.
 */
@Composable
internal fun InlineListName(title: String, rename: ListRename, style: TextStyle, modifier: Modifier = Modifier) {
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(title, selection = TextRange(title.length)))
    }
    var focused by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    fun finish(name: String?) {
        if (finished) return
        finished = true
        rename.done(name?.trim()?.takeIf { it.isNotEmpty() && it != title })
    }
    BackHandler { finish(null) }
    BasicTextField(
        value = field,
        onValueChange = { field = it.copy(text = it.text.takeWhole(LIST_NAME_MAX_LENGTH)) },
        modifier = modifier
            .focusRequester(focusRequester)
            .onFocusChanged {
                if (it.isFocused) focused = true else if (focused) finish(field.text)
            }
            .testTag(TierListsTestTags.RENAME_FIELD),
        textStyle = style.copy(color = MaterialTheme.colorScheme.onSurface),
        singleLine = true,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { finish(field.text) }),
    )
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
}

private const val LIST_NAME_MAX_LENGTH = 80
