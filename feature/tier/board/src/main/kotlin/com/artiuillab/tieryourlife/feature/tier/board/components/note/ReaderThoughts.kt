package com.artiuillab.tieryourlife.feature.tier.board.components.note

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.FullScreenTask
import com.artiuillab.tieryourlife.core.theme.ui.MoreIcon
import com.artiuillab.tieryourlife.core.theme.ui.asWritten
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

/** What the author of a published list lets others read about its cards, over the author's own arrangement and nowhere else. */
class ReaderThoughts(
    /** The cards with words, by their id on the board. */
    val cards: Set<Long>,
    /** Null until they are here. */
    val words: Map<Long, String>?,
    val failed: Boolean = false,
    val onRetry: () -> Unit = {},
    /** Null on one's own list. */
    val onReport: ((TierItem) -> Unit)? = null,
    /** Under the words; null where nobody is named. */
    val author: (@Composable () -> Unit)? = null,
)

@Composable
internal fun BoxScope.ReaderPageLayer(list: TierList, thoughts: ReaderThoughts, screens: CardScreens) =
    PageLayer(screens) { ReaderPage(list, it, thoughts, screens) }

/** The author's page of a card as others read it: no writing, and only the cards with words to leaf through. */
@Composable
internal fun ReaderPage(list: TierList, openedId: Long, thoughts: ReaderThoughts, screens: CardScreens) {
    // Words that were here when the page opened stay until it is left, whatever the author does meanwhile.
    var read by remember { mutableStateOf(thoughts) }
    if (read.words == null && read !== thoughts) read = thoughts
    val cards = remember(list, read.cards) { list.placedCards().filter { it.item.id in read.cards } }
    val at = cards.indexOfFirst { it.item.id == openedId }
    val close = { screens.page.value = null }
    if (at < 0) {
        // Hidden before its words came: the card opens as any other.
        LaunchedEffect(openedId) {
            close()
            list.placedCards().firstOrNull { it.item.id == openedId }?.let {
                if (it.item.imageUrl != null) screens.picture.value = openedId else screens.details.value = openedId
            }
        }
        return
    }
    FullScreenTask()
    BackHandler(onBack = close)
    val onPicture = { id: Long -> screens.picture.value = id }
    Surface(Modifier.fillMaxSize().testTag(TierDetailTestTags.CARD_PAGE), color = MaterialTheme.colorScheme.surface) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val room = PageRoom(maxWidth, maxHeight)
            ReadingPage(
                cards, at,
                PageCalls(onShown = { screens.page.value = it }, onBack = close) { card ->
                    ReaderMenu(
                        onPicture = if (card.imageUrl == null) null else ({ onPicture(card.id) }),
                        onReport = thoughts.onReport?.let { report -> { report(card) } },
                    )
                },
            ) { card ->
                val text = read.words?.get(card.item.id)
                val look = text?.let(NoteLook::of) ?: NoteLook.Short
                ReadCard(card, list.title, look, room, onPicture) { centred ->
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(26.dp)) {
                        if (text != null) ReadOnlyWords(text, look, centred) else OnTheirWay(read.failed, thoughts.onRetry, centred)
                        read.author?.let { author -> Box(Modifier.align(if (centred) Alignment.CenterHorizontally else Alignment.Start)) { author() } }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadOnlyWords(text: String, look: NoteLook, centred: Boolean) {
    val colour = MaterialTheme.colorScheme.onSurface
    SelectionContainer(Modifier.testTag(TierDetailTestTags.NOTE_WORDS)) {
        if (look == NoteLook.Long) {
            Column(verticalArrangement = Arrangement.spacedBy(BETWEEN_PASSAGES)) {
                remember(text) { text.passages() }.forEach { Text(it.text, Modifier.fillMaxWidth(), style = plainWords().asWritten(), color = colour) }
            }
        } else {
            Text(
                text = text.trim(),
                modifier = Modifier.fillMaxWidth(),
                style = largeWords().asWritten(),
                color = colour,
                textAlign = if (centred) TextAlign.Center else TextAlign.Start,
            )
        }
    }
}

@Composable
private fun OnTheirWay(failed: Boolean, onRetry: () -> Unit, centred: Boolean) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (centred) Alignment.CenterHorizontally else Alignment.Start) {
        if (failed) {
            Text(
                stringResource(R.string.thoughts_load_failed),
                modifier = Modifier.testTag(TierDetailTestTags.NOTE_LOAD_FAILED),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = if (centred) TextAlign.Center else TextAlign.Start,
            )
            TextButton(onRetry, if (centred) Modifier else Modifier.wordFirst()) { Text(stringResource(ThemeR.string.action_try_again), Modifier.wordEdges()) }
        } else {
            CircularProgressIndicator(Modifier.size(24.dp).testTag(TierDetailTestTags.NOTE_LOADING), strokeWidth = 2.dp)
        }
    }
}

@Composable
private fun ReaderMenu(onPicture: (() -> Unit)?, onReport: (() -> Unit)?) {
    if (onPicture == null && onReport == null) return
    var open by remember { mutableStateOf(false) }
    val more = stringResource(ThemeR.string.tier_detail_content_description_more)
    Box {
        IconButton({ open = true }, Modifier.semantics { contentDescription = more }.testTag(TierDetailTestTags.CARD_PAGE_MORE)) { MoreIcon() }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            val entry: @Composable (Int, String, () -> Unit) -> Unit = { words, tag, go ->
                DropdownMenuItem(
                    text = { Text(stringResource(words), Modifier.padding(end = 8.dp)) },
                    onClick = {
                        open = false
                        go()
                    },
                    modifier = Modifier.testTag(tag),
                )
            }
            onPicture?.let { entry(R.string.view_picture, TierDetailTestTags.CARD_PAGE_VIEW_PICTURE, it) }
            onReport?.let { entry(R.string.thoughts_report, TierDetailTestTags.CARD_PAGE_REPORT, it) }
        }
    }
}
