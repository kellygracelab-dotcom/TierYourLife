package com.artiuillab.tieryourlife.feature.tier.board.components.note

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.color.TierYourLifeMedia
import com.artiuillab.tieryourlife.core.theme.layout.AdaptiveSheet
import com.artiuillab.tieryourlife.core.theme.ui.asWritten
import com.artiuillab.tieryourlife.core.theme.ui.saying
import com.artiuillab.tieryourlife.feature.community.domain.model.words
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.components.FocusedImage
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

/** Before words nobody has read go out (Designer, 02.01.2027): the cards themselves, and a second answer that keeps them. */
@Composable
fun ThoughtsAskSheet(ask: ThoughtsAsk, calls: ThoughtsCalls) {
    AdaptiveSheet(onDismiss = calls::closeAsk) { ThoughtsAskContent(ask, calls) }
}

@Composable
internal fun ThoughtsAskContent(ask: ThoughtsAsk, calls: ThoughtsCalls) {
    Column(Modifier.navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 24.dp).testTag(TierDetailTestTags.THOUGHTS_ASK)) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AskTitle(ask)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ask.cards.take(SHOWN_CARDS).forEach { AskedCard(it) }
                val more = ask.cards.size - SHOWN_CARDS
                if (more > 0) Text(stringResource(R.string.thoughts_ask_more, more), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(ask.secondAnswer(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (ask.failed) {
                Text(
                    stringResource(R.string.thoughts_not_saved),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag(TierDetailTestTags.THOUGHTS_ASK_FAILED),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        AskButtons(ask, calls)
    }
}

/** Holds the focus as the window opens, so that a second Enter sends nothing. */
@Composable
private fun AskTitle(ask: ThoughtsAsk) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Text(
        text = if (ask.kind == ThoughtsAsk.Kind.New) {
            pluralStringResource(R.plurals.thoughts_ask_title, ask.cards.size, ask.cards.size)
        } else {
            stringResource(R.string.thoughts_first_title)
        },
        modifier = Modifier.focusRequester(focus).focusable().semantics { heading() },
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun ThoughtsAsk.secondAnswer(): String = when (kind) {
    ThoughtsAsk.Kind.New -> stringResource(if (cards.size == 1) R.string.thoughts_ask_keep_one else R.string.thoughts_ask_keep_many)
    ThoughtsAsk.Kind.First -> stringResource(R.string.thoughts_first_keep)
    ThoughtsAsk.Kind.FromCard -> pluralStringResource(R.plurals.thoughts_first_sends, cards.size, cards.size)
}

@Composable
private fun AskedCard(item: TierItem) {
    Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        item.imageUrl?.let { picture ->
            Box(Modifier.size(32.dp, 48.dp).clip(RoundedCornerShape(4.dp)).background(TierYourLifeMedia.current.tilePlaceholder)) {
                FocusedImage(model = picture, focus = item.focus, modifier = Modifier.fillMaxSize(), cardPicture = picture)
            }
        }
        Column(Modifier.weight(1f)) {
            if (item.title.isNotBlank()) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleSmall.saying(item.title),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val words = item.words.replace('\n', ' ')
            Text(
                words,
                style = MaterialTheme.typography.bodyMedium.asWritten(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AskButtons(ask: ThoughtsAsk, calls: ThoughtsCalls) {
    Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { calls.answer(show = true) },
            enabled = !ask.busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(TierDetailTestTags.THOUGHTS_ASK_SHOW),
        ) {
            if (ask.busy) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Text(stringResource(if (ask.kind == ThoughtsAsk.Kind.New) R.string.board_publish_update else R.string.thoughts_show))
            }
        }
        OutlinedButton(
            onClick = { calls.answer(show = false) },
            enabled = !ask.busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(TierDetailTestTags.THOUGHTS_ASK_KEEP),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) { Text(stringResource(if (ask.kind == ThoughtsAsk.Kind.FromCard) ThemeR.string.action_cancel else R.string.thoughts_keep)) }
    }
}

private const val SHOWN_CARDS = 3
