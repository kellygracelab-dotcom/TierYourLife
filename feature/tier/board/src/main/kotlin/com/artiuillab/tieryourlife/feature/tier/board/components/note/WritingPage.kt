@file:OptIn(ExperimentalLayoutApi::class)

package com.artiuillab.tieryourlife.feature.tier.board.components.note

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artiuillab.tieryourlife.core.theme.color.TierYourLifeMedia
import com.artiuillab.tieryourlife.core.theme.layout.statusBarRoom
import com.artiuillab.tieryourlife.core.theme.ui.BackIcon
import com.artiuillab.tieryourlife.core.theme.ui.asWritten
import com.artiuillab.tieryourlife.core.theme.ui.saying
import com.artiuillab.tieryourlife.core.theme.ui.wholeNumber
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.components.FocusedImage
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.spokenName
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardNote
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

/** The words being written, all of one look however many there are, so that nothing jumps on the way. */
@Composable
internal fun WritingPage(item: TierItem, field: NoteField, short: Boolean, who: WhoReads?, onDone: () -> Unit) {
    val keyboard = LocalSoftwareKeyboardController.current
    val done = {
        keyboard?.hide()
        onDone()
    }
    BackHandler(onBack = done)
    WhenTheKeyboardLeaves(onDone)
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarRoom()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        WritingBar(item, field, short, who, done)
        NoteInput(item, field, Modifier.weight(1f).widthIn(max = WIDEST_TEXT).fillMaxWidth().padding(start = SIDE, end = SIDE, top = 4.dp, bottom = UNDER_THE_LINE))
    }
}

/** Put away by its own key, the keyboard ends the writing; one that never came, as with keys of iron, ends nothing. */
@Composable
private fun WhenTheKeyboardLeaves(onLeft: () -> Unit) {
    val shown = WindowInsets.isImeVisible
    var came by remember { mutableStateOf(false) }
    val left by rememberUpdatedState(onLeft)
    LaunchedEffect(shown) { if (shown) came = true else if (came) left() }
}

@Composable
private fun WritingBar(item: TierItem, field: NoteField, short: Boolean, who: WhoReads?, onDone: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = if (short) 48.dp else BAR_HEIGHT).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val back = stringResource(ThemeR.string.tier_detail_content_description_back)
        IconButton(onDone, Modifier.semantics { contentDescription = back }.testTag(TierDetailTestTags.CARD_PAGE_BACK)) { BackIcon() }
        item.imageUrl?.let { picture ->
            Box(
                Modifier
                    .size(if (short) 28.dp else 32.dp, if (short) 40.dp else 46.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(TierYourLifeMedia.current.tilePlaceholder),
            ) { FocusedImage(model = picture, focus = item.focus, modifier = Modifier.fillMaxSize(), cardPicture = picture) }
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            if (item.title.isNotBlank()) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, lineHeight = 22.sp).saying(item.title),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            HowItStands(field, who)
        }
        TextButton(onDone, Modifier.testTag(TierDetailTestTags.NOTE_DONE)) { Text(stringResource(R.string.note_done), maxLines = 1, softWrap = false) }
    }
}

/**
 * Who sees the words; that they are kept on this device only where nobody else will read them, for that matters more.
 * Near the end of the room, how much of it is left.
 */
@Composable
private fun HowItStands(field: NoteField, who: WhoReads?) {
    val style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp)
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val length = field.value.text.length
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = when {
                who != null && who.words != R.string.note_only_you -> stringResource(who.words)
                field.saved -> stringResource(R.string.note_saved)
                who != null -> stringResource(who.words)
                else -> ""
            },
            modifier = Modifier.weight(1f).testTag(TierDetailTestTags.NOTE_STATE),
            style = style,
            color = quiet,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (length >= COUNTED_FROM) {
            Text(
                text = "${wholeNumber(length)} / ${wholeNumber(CardNote.LONGEST)}",
                modifier = Modifier.testTag(TierDetailTestTags.NOTE_COUNT),
                style = style,
                color = if (length >= CardNote.LONGEST) MaterialTheme.colorScheme.error else quiet,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun NoteInput(item: TierItem, field: NoteField, modifier: Modifier) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focus.requestFocus()
        keyboard?.show()
    }
    val name = stringResource(R.string.note_field_name, item.spokenName())
    val style = plainWords()
    BasicTextField(
        value = field.value,
        onValueChange = field::typed,
        modifier = modifier.focusRequester(focus).semantics { contentDescription = name }.testTag(TierDetailTestTags.NOTE_FIELD),
        textStyle = style.asWritten().copy(color = MaterialTheme.colorScheme.onSurface),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { input ->
            Box(Modifier.fillMaxSize()) {
                if (field.value.text.isEmpty()) Text(stringResource(R.string.note_empty), style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
                input()
            }
        },
    )
}

internal const val COUNTED_FROM = 3_800
private val UNDER_THE_LINE = 12.dp
