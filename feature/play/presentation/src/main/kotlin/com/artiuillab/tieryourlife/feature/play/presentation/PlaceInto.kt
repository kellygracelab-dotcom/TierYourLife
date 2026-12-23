package com.artiuillab.tieryourlife.feature.play.presentation

import android.icu.text.ListFormatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.feature.play.domain.GameKind
import com.artiuillab.tieryourlife.feature.tier.board.common.forSmallText
import com.artiuillab.tieryourlife.feature.tier.board.common.tierRowColors

/**
 * The run of tiers a result goes into (design brief of 22.12, picture 7).
 * [range] and [leaves] are null until the person has a say: every tier then,
 * or the one tier being ordered, and the rest left only where the run stops
 * short of the lowest tier.
 */
@Immutable
data class PlaceInto(
    /** The board's tiers top to bottom, empty ones too; Cards left is none of them. */
    val tiers: List<CardGroup> = emptyList(),
    val range: IntRange? = null,
    val leaves: Boolean? = null,
) {
    /**
     * A tap on a tier moves the nearer edge of [now] to it, the lower one when
     * both are as near. A tap on an edge itself leaves that tier alone, so any
     * run is two taps away.
     */
    fun tapped(at: Int, now: IntRange): PlaceInto = copy(
        range = when {
            at == now.first || at == now.last -> at..at
            at < now.first -> at..now.last
            at > now.last || now.last - at <= at - now.first -> now.first..at
            else -> at..now.last
        },
    )
}

/** What a game is told before it starts, beside its kind and its cards. */
internal data class GamePlan(
    val scope: List<Long>? = null,
    val keepTier: Boolean = false,
    /** Null for all of the board's tiers. */
    val into: List<Long>? = null,
    val leaveRest: Boolean = false,
    /** "Check the tier edges": how many of its cards are each tier's. */
    val groups: List<Int>? = null,
)

private val LETTER = 40.dp
private val LETTER_GAP = 4.dp
private const val PALE = 0.3f

/** "Place into": the board's letters with the chosen run outlined, what it is, and whether the rest stays in Cards left, which stands beside them in a [wide] dialog. */
@Composable
internal fun PlaceIntoRow(picker: Picker, actions: PickerActions, wide: Boolean = false) {
    if (!picker.newGames) return
    picker.spread?.let { return SpreadButton(it, actions.onSpread) }
    if (picker.placeInto.tiers.size < 2) return
    val tag = Modifier.testTag(PlayTestTags.PLACE_INTO)
    val rest: @Composable (Modifier) -> Unit = { modifier ->
        // Quick sort leaves a card by Skip instead.
        if (picker.canLeaveRest && picker.game != GameKind.Quick) LeaveRest(picker.into.last().label, picker.leaveRest, actions.onLeaveRest, modifier)
    }
    if (wide) {
        Row(tag, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Run(picker, actions.onTapInto, Modifier.weight(1f))
            rest(Modifier.weight(1f))
        }
    } else {
        Column(tag, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Run(picker, actions.onTapInto, Modifier)
            rest(Modifier.fillMaxWidth())
        }
    }
}

/** On a board of one tier: the letters it could be placed into, which come onto it with the game. */
@Composable
private fun SpreadButton(spread: PlaceInto, onClick: () -> Unit) {
    val into = spread.range?.let { spread.tiers.slice(it) } ?: return
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .heightIn(min = 44.dp)
            .testTag(PlayTestTags.SPREAD),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) { Text(stringResource(R.string.play_place_into_range, into.first().label, into.last().label)) }
}

@Composable
private fun Run(picker: Picker, onTap: (Int) -> Unit, modifier: Modifier) {
    val tiers = picker.placeInto.tiers
    val range = picker.intoRange
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.play_place_into), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LETTER_GAP)) {
            Letters(tiers, 0 until range.first, chosen = false, onTap)
            Row(
                Modifier
                    .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                    .padding(LETTER_GAP),
                horizontalArrangement = Arrangement.spacedBy(LETTER_GAP),
            ) { Letters(tiers, range, chosen = true, onTap) }
            Letters(tiers, range.last + 1..tiers.lastIndex, chosen = false, onTap)
        }
        Text(rangeText(picker.into), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Letters(tiers: List<CardGroup>, range: IntRange, chosen: Boolean, onTap: (Int) -> Unit) {
    range.forEach { at ->
        val tier = tiers[at]
        val colors = tierRowColors(tier.colorLight, tier.colorDark).forSmallText()
        val spoken = listOfNotNull(tier.label, tier.caption?.takeIf { it.isNotBlank() }).joinToString(" · ")
        Box(
            Modifier
                .size(LETTER)
                .clip(RoundedCornerShape(8.dp))
                .background(if (chosen) colors.band else colors.band.copy(alpha = PALE).compositeOver(MaterialTheme.colorScheme.surfaceContainerLow))
                .clickable(role = Role.Button) { onTap(at) }
                .semantics {
                    contentDescription = spoken
                    selected = chosen
                }
                .testTag(PlayTestTags.intoTier(tier.tierId)),
            contentAlignment = Alignment.Center,
        ) {
            val color = if (chosen) colors.onBand else MaterialTheme.colorScheme.onSurface
            TierName(tier.label, MaterialTheme.typography.titleMedium, color, Modifier.padding(horizontal = 2.dp))
        }
    }
}

@Composable
private fun rangeText(into: List<CardGroup>): String {
    val count = into.size
    return if (count == 1) {
        stringResource(R.string.play_place_into_one_hint, into.first().label)
    } else {
        pluralStringResource(R.plurals.play_place_into_hint, count, into.first().label, into.last().label, count)
    }
}

@Composable
private fun LeaveRest(lowest: String, on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier) {
    Row(
        modifier
            .heightIn(min = 48.dp)
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .testTag(PlayTestTags.LEAVE_REST),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Switch(checked = on, onCheckedChange = null)
        Text(stringResource(R.string.play_below_stay, lowest), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** "S, A and B" for a few tiers, "S–D" for more. */
@Composable
internal fun tierNames(tiers: List<CardGroup>): String {
    val locale = LocalConfiguration.current.locales[0]
    return if (tiers.size <= TIERS_NAMED) ListFormatter.getInstance(locale).format(tiers.map { it.label }) else "${tiers.first().label}–${tiers.last().label}"
}

private const val TIERS_NAMED = 3
