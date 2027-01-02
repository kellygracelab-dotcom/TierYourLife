package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artiuillab.tieryourlife.core.theme.color.TierYourLifeMedia
import com.artiuillab.tieryourlife.core.theme.ui.asWritten
import com.artiuillab.tieryourlife.core.theme.ui.saying
import com.artiuillab.tieryourlife.feature.community.domain.model.StaffCardText
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.tier.board.components.FocusedImage
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TierBadge
import com.artiuillab.tieryourlife.core.theme.R as ThemeR
import com.artiuillab.tieryourlife.feature.tier.board.R as BoardR

/** False while the words on [noteCards] cards are not here: they are read before a list is let out. */
internal fun CardTextsState?.mayApprove(noteCards: Int): Boolean = noteCards == 0 || this is CardTextsState.Ready

/** The words of a list in the queue of new lists or of reports, asked for once its card is on the screen. */
@Composable
internal fun ListCardTexts(listId: String, noteCards: Int, queue: CardTextsQueue, modifier: Modifier = Modifier) {
    if (noteCards == 0) return
    val state = queue.state[listId]
    LaunchedEffect(listId, state == null) { if (state == null) queue.onRead(listId) }
    CardTextsBlock(state ?: CardTextsState.Loading, noteCards, onRetry = { queue.onRead(listId) }, modifier)
}

/**
 * «Card texts»: always open, for a list is not let out with words nobody read (Designer, 02.01.2027).
 * [count] is how many there will be while they are on their way; null when that is not known.
 */
@Composable
internal fun CardTextsBlock(state: CardTextsState, count: Int?, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val texts = (state as? CardTextsState.Ready)?.texts
    if (texts != null && texts.isEmpty()) return
    var all by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxWidth().testTag(CardTextsTestTags.BLOCK), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val title = stringResource(R.string.queue_texts_title, texts?.size ?: count ?: 0)
        Text(
            text = if (texts == null && count == null) title.substringBefore('·').trim() else title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        when (state) {
            CardTextsState.Loading -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            CardTextsState.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(BoardR.string.thoughts_load_failed),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp).testTag(CardTextsTestTags.AGAIN)) {
                    Text(stringResource(ThemeR.string.action_try_again))
                }
            }
            is CardTextsState.Ready -> {
                state.texts.take(if (all) Int.MAX_VALUE else FIRST_SHOWN).forEach { CardTextRow(it) }
                val more = state.texts.size - FIRST_SHOWN
                if (more > 0 && !all) {
                    TextButton(onClick = { all = true }, modifier = Modifier.heightIn(min = 48.dp).testTag(CardTextsTestTags.MORE)) {
                        Text(stringResource(R.string.queue_show_more, more))
                    }
                }
            }
        }
    }
}

@Composable
private fun CardTextRow(shown: StaffCardText) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val picture = shown.card.imageUrl
        if (picture != null) {
            Box(Modifier.size(40.dp, 60.dp).clip(RoundedCornerShape(4.dp)).background(TierYourLifeMedia.current.tilePlaceholder)) {
                FocusedImage(model = picture, focus = shown.card.focus, modifier = Modifier.fillMaxSize(), cardPicture = picture)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val name = shown.card.title.ifBlank { stringResource(BoardR.string.card_unnamed) }
                Text(
                    name,
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.titleSmall.saying(name),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                shown.tier?.let { TierBadge(it, height = 20.dp) }
            }
            val was = shown.was
            if (was != null) {
                Side(stringResource(R.string.queue_text_before))
                Words(was, quiet = true)
                Side(stringResource(R.string.queue_text_after))
            }
            Words(shown.text, quiet = false)
        }
    }
}

@Composable
private fun Side(label: String) = Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)

@Composable
private fun Words(text: String, quiet: Boolean) {
    var whole by rememberSaveable(text) { mutableStateOf(false) }
    var cut by rememberSaveable(text) { mutableStateOf(false) }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp).asWritten(),
        color = if (quiet) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        maxLines = if (whole) Int.MAX_VALUE else LINES_SHOWN,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { if (!whole) cut = it.hasVisualOverflow },
    )
    if (cut && !whole) {
        TextButton(
            onClick = { whole = true },
            modifier = Modifier.heightIn(min = 48.dp).testTag(CardTextsTestTags.WHOLE),
            contentPadding = PaddingValues(horizontal = 0.dp),
        ) { Text(stringResource(R.string.queue_whole_text)) }
    }
}

private const val FIRST_SHOWN = 5
private const val LINES_SHOWN = 6

internal object CardTextsTestTags {
    const val BLOCK = "admin_card_texts"
    const val AGAIN = "admin_card_texts_again"
    const val MORE = "admin_card_texts_more"
    const val WHOLE = "admin_card_texts_whole"
}
