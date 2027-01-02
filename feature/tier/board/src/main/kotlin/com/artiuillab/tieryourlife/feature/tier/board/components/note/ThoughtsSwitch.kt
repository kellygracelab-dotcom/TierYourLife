package com.artiuillab.tieryourlife.feature.tier.board.components.note

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.type.TierYourLifeType
import com.artiuillab.tieryourlife.core.theme.ui.WrittenSheetIcon
import com.artiuillab.tieryourlife.feature.community.domain.model.ListNotes
import com.artiuillab.tieryourlife.feature.community.domain.model.mayShowNotes
import com.artiuillab.tieryourlife.feature.community.domain.model.writtenCards
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/** Whether there is anything to show others: words on a card of a list that is, or goes out as, the person's own. */
fun TierList.hasThoughtsToShow(): Boolean = mayShowNotes && writtenCards().isNotEmpty()

/** In List settings of a published list, a row like the others there. */
@Composable
internal fun ThoughtsRow(list: TierList, notes: ListNotes, state: ThoughtsState, onTurn: (Boolean) -> Unit) {
    val counts = notes.counts(list)
    val on = notes.show == true
    val said = if (!on) {
        pluralStringResource(R.plurals.thoughts_off, counts.written, counts.written)
    } else {
        listOfNotNull(
            counts.seen.said(R.plurals.thoughts_seen),
            if (counts.checked > 0) counts.checked.said(R.plurals.thoughts_check) else counts.next.said(R.plurals.thoughts_next),
            counts.hidden.said(R.plurals.thoughts_hidden_count),
        ).joinToString(" ")
    }
    val trouble = when (state.trouble) {
        ThoughtsTrouble.NotSaved -> R.string.thoughts_not_saved
        ThoughtsTrouble.StillShown -> R.string.thoughts_off_failed
        ThoughtsTrouble.ChangedElsewhere -> R.string.thoughts_changed
        null -> null
    }
    SwitchRow(
        on = on, busy = state.turning != null, said = said, trouble = trouble?.let { stringResource(it) }, onTurn = onTurn,
        icon = { WrittenSheetIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant) },
    )
}

/** In the window of a first publish: nothing is asked of the server, the choice goes with the list. */
@Composable
fun ThoughtsBlock(list: TierList, on: Boolean, enabled: Boolean, onTurn: (Boolean) -> Unit) {
    val written = list.writtenCards().size
    val shape = RoundedCornerShape(12.dp)
    SwitchRow(
        on = on, busy = false, trouble = null, onTurn = onTurn, enabled = enabled,
        said = pluralStringResource(if (on) R.plurals.thoughts_first else R.plurals.thoughts_off, written, written),
        modifier = Modifier.clip(shape).border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), shape),
    )
}

@Composable
private fun Int.said(words: Int): String? = if (this == 0) null else pluralStringResource(words, this, this)

@Composable
private fun SwitchRow(
    on: Boolean,
    busy: Boolean,
    said: String,
    trouble: String?,
    onTurn: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = on, enabled = enabled && !busy, role = Role.Switch, onValueChange = onTurn)
            .testTag(TierDetailTestTags.SHOW_THOUGHTS)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.invoke()
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.thoughts_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(said, style = TierYourLifeType.current.supportingLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (trouble != null) {
                Text(
                    text = trouble,
                    modifier = Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite }.testTag(TierDetailTestTags.SHOW_THOUGHTS_TROUBLE),
                    style = TierYourLifeType.current.supportingLabel,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        Switch(
            checked = on,
            onCheckedChange = null,
            enabled = enabled && !busy,
            thumbContent = if (busy) {
                { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) }
            } else {
                null
            },
        )
    }
}
