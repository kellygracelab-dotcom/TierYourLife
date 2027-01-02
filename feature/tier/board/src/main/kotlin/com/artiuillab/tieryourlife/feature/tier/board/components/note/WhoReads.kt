package com.artiuillab.tieryourlife.feature.tier.board.components.note

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artiuillab.tieryourlife.core.theme.ui.FailedIcon
import com.artiuillab.tieryourlife.core.theme.ui.GlobeIcon
import com.artiuillab.tieryourlife.core.theme.ui.LockIcon
import com.artiuillab.tieryourlife.core.theme.ui.ScheduleIcon
import com.artiuillab.tieryourlife.core.theme.ui.VisibilityIcon
import com.artiuillab.tieryourlife.feature.community.domain.model.ListNotes
import com.artiuillab.tieryourlife.feature.community.domain.model.NoteReaders
import com.artiuillab.tieryourlife.feature.community.domain.model.mayShowNotes
import com.artiuillab.tieryourlife.feature.community.domain.model.words
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.spokenName
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardNote
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/** What a card's own page says of who reads its words, and the one thing that can be done about it there. */
@Immutable
internal data class WhoReads(
    val mark: Mark,
    @param:StringRes val words: Int,
    val press: Press? = null,
    /** Under the line, when the last press did not work. */
    @param:StringRes val trouble: Int? = null,
) {
    enum class Mark { Lock, Globe, Clock, Hidden, Failed, Busy }

    enum class Press { ShowOthers, Hide, HideAgain, Show }
}

/** Null where it is not known: then nothing is claimed. */
internal fun whoReads(list: TierList, item: TierItem, text: String, thoughts: Thoughts?): WhoReads? {
    val private = WhoReads(WhoReads.Mark.Lock, R.string.note_only_you)
    if (thoughts == null || list.publishedId == null || !list.mayShowNotes) return private
    val notes = thoughts.state.notes ?: return null
    val card = item.copy(note = CardNote(text, 0, 0).takeIf { text.isNotBlank() })
    val stands = notes.stands(card)
    val change = thoughts.state.card?.takeIf { it.card == item.uid } ?: return stands
    val seenByOthers = item.uid in notes.out
    return when {
        change.trouble == null -> stands.copy(mark = WhoReads.Mark.Busy, press = null)
        change.trouble == ThoughtsTrouble.ChangedElsewhere -> stands.copy(trouble = R.string.thoughts_changed)
        change.hiding && seenByOthers -> WhoReads(WhoReads.Mark.Failed, R.string.thoughts_hide_failed, WhoReads.Press.HideAgain)
        else -> stands.copy(trouble = R.string.thoughts_not_saved)
    }
}

private fun ListNotes.stands(card: TierItem): WhoReads {
    val written = card.words.isNotEmpty()
    return when (readersOf(card)) {
        NoteReaders.OnlyYou -> WhoReads(WhoReads.Mark.Lock, R.string.note_only_you, WhoReads.Press.ShowOthers.takeIf { written })
        NoteReaders.Everyone -> WhoReads(WhoReads.Mark.Globe, R.string.thoughts_everyone, WhoReads.Press.Hide)
        NoteReaders.AfterUpdate -> WhoReads(WhoReads.Mark.Clock, R.string.thoughts_after_update, WhoReads.Press.Hide.takeIf { written })
        NoteReaders.Older -> WhoReads(WhoReads.Mark.Clock, R.string.thoughts_older, WhoReads.Press.Hide)
        NoteReaders.Erased -> WhoReads(WhoReads.Mark.Clock, R.string.thoughts_erased, WhoReads.Press.Hide)
        NoteReaders.AfterCheck -> WhoReads(WhoReads.Mark.Clock, R.string.thoughts_after_check, WhoReads.Press.Hide)
        NoteReaders.OlderUntilChecked -> WhoReads(WhoReads.Mark.Clock, R.string.thoughts_older_check, WhoReads.Press.Hide)
        NoteReaders.Hidden -> WhoReads(WhoReads.Mark.Hidden, R.string.thoughts_hidden, WhoReads.Press.Show)
    }
}

@Composable
internal fun WhoReadsLine(who: WhoReads, item: TierItem, calls: ThoughtsCalls?, centred: Boolean, modifier: Modifier = Modifier) {
    val align = if (centred) Alignment.CenterHorizontally else Alignment.Start
    Column(modifier.fillMaxWidth(), horizontalAlignment = align) {
        LineAndButton(centred) {
            Row(
                Modifier.heightIn(min = 48.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }.testTag(TierDetailTestTags.NOTE_READERS),
                horizontalArrangement = Arrangement.spacedBy(GAP),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WhoMark(who.mark)
                Text(
                    text = stringResource(who.words),
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
                    color = if (who.mark == WhoReads.Mark.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (calls != null) who.press?.let { WhoButton(it, item, calls) }
        }
        who.trouble?.let { said ->
            Text(
                text = stringResource(said),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag(TierDetailTestTags.NOTE_READERS_TROUBLE),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
                color = MaterialTheme.colorScheme.error,
                textAlign = if (centred) TextAlign.Center else TextAlign.Start,
            )
        }
    }
}

/** The button after the words while there is room, and else under them: under the words, not under their mark. */
@Composable
private fun LineAndButton(centred: Boolean, content: @Composable () -> Unit) {
    Layout(content) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val line = measurables.first().measure(loose)
        val button = measurables.getOrNull(1)?.measure(loose)
        val gap = GAP.roundToPx()
        val beside = button != null && line.width + gap + button.width <= constraints.maxWidth
        val under = button != null && !beside
        val buttonAt = when {
            button == null -> 0
            beside -> line.width + gap
            centred -> 0
            else -> MARK.roundToPx() + gap - button.wordInset(layoutDirection)
        }
        val width = maxOf(line.width, if (button == null) 0 else buttonAt + button.width).coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = if (under) line.height + button.height else maxOf(line.height, button?.height ?: 0)
        layout(width, height) {
            val stacked = centred && under
            line.placeRelative(if (stacked) (width - line.width) / 2 else 0, if (under) 0 else (height - line.height) / 2)
            button?.placeRelative(if (stacked) (width - button.width) / 2 else buttonAt, if (under) line.height else (height - button.height) / 2)
        }
    }
}

@Composable
private fun WhoMark(mark: WhoReads.Mark) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    when (mark) {
        WhoReads.Mark.Lock -> LockIcon(MARK, quiet)
        WhoReads.Mark.Globe -> GlobeIcon(MARK, quiet)
        WhoReads.Mark.Clock -> ScheduleIcon(MARK, quiet)
        WhoReads.Mark.Hidden -> VisibilityIcon(MARK, quiet, off = true)
        WhoReads.Mark.Failed -> FailedIcon(MARK, MaterialTheme.colorScheme.error)
        WhoReads.Mark.Busy -> CircularProgressIndicator(Modifier.size(MARK), strokeWidth = 2.dp)
    }
}

@Composable
private fun WhoButton(press: WhoReads.Press, item: TierItem, calls: ThoughtsCalls) {
    val name = item.spokenName()
    val (words, said) = when (press) {
        WhoReads.Press.ShowOthers -> R.string.thoughts_show_others to stringResource(R.string.thoughts_show_name, name)
        WhoReads.Press.Hide -> R.string.thoughts_hide to stringResource(R.string.thoughts_hide_name, name)
        WhoReads.Press.HideAgain -> R.string.thoughts_again to stringResource(R.string.thoughts_hide_name, name)
        WhoReads.Press.Show -> R.string.thoughts_show to stringResource(R.string.thoughts_show_name, name)
    }
    TextButton(
        onClick = {
            when (press) {
                WhoReads.Press.ShowOthers -> calls.showOthers(item)
                WhoReads.Press.Show -> calls.showAgain(item)
                WhoReads.Press.Hide, WhoReads.Press.HideAgain -> calls.hide(item)
            }
        },
        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = said }.testTag(TierDetailTestTags.NOTE_READERS_BUTTON),
        contentPadding = PaddingValues(horizontal = 8.dp),
    ) { Text(stringResource(words), Modifier.wordEdges()) }
}

private val MARK = 18.dp
private val GAP = 8.dp
