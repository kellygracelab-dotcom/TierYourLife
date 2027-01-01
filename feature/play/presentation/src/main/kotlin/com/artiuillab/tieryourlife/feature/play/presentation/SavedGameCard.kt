package com.artiuillab.tieryourlife.feature.play.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artiuillab.tieryourlife.core.theme.ui.saying
import com.artiuillab.tieryourlife.feature.tier.board.common.forSmallText
import com.artiuillab.tieryourlife.feature.tier.board.common.tierRowColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * The game put down for this board (design brief of 22.12, picture 8): when it
 * was saved, how far it got, the tiers so far, and a filled Continue. One that
 * cannot go on as it was has Start again or Discard, and no progress.
 */
@Composable
internal fun SavedGameCard(offer: ResumeOffer, actions: PickerActions) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(PlayTestTags.RESUME_ROW),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SavedGameHead(offer, actions)
            if (!offer.changed) SavedGameProgress(offer, actions.onPutOnList)
        }
    }
}

@Composable
private fun SavedGameHead(offer: ResumeOffer, actions: PickerActions) {
    BoxWithConstraints {
        // A narrow window leaves the text too little beside the button: then it goes under the text.
        if (maxWidth < SAVED_SIDE_BY_SIDE_WIDTH) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SavedGameText(offer)
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { SavedGameButton(offer, actions) }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SavedGameText(offer, Modifier.weight(1f))
                Spacer(Modifier.width(12.dp))
                SavedGameButton(offer, actions)
            }
        }
    }
}

private val SAVED_SIDE_BY_SIDE_WIDTH = 280.dp

@Composable
private fun SavedGameText(offer: ResumeOffer, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = savedFirstLine(offer), style = SAVED_FIRST, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = savedStage(offer), style = SAVED_SECOND, color = MaterialTheme.colorScheme.onSurface)
        savedProblem(offer)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** The game and where it stands: a duel, a bracket's round, or the card being sorted. */
@Composable
private fun savedStage(offer: ResumeOffer): String {
    val name = offer.kind.title(offer.cards)
    val bracket = offer.bracket
    return when {
        offer.changed -> name
        offer.sorting?.over == false -> stringResource(R.string.play_saved_count, name, offer.played, offer.total)
        bracket != null -> stringResource(R.string.play_saved_round_progress, name, bracket.round, bracket.rounds, bracket.asked, bracket.duels)
        // The duel it opens on, not the one last answered.
        else -> stringResource(R.string.play_saved_progress, name, (offer.played + 1).coerceAtMost(offer.total), offer.total)
    }
}

@Composable
private fun SavedGameButton(offer: ResumeOffer, actions: PickerActions) {
    val modifier = Modifier.heightIn(min = 44.dp)
    if (offer.changed && !offer.canStartAgain) {
        // Nothing can pick it up again: letting it go is the one thing left to do.
        FilledTonalButton(onClick = actions.onDiscard, modifier = modifier.testTag(PlayTestTags.DISCARD_SAVED)) {
            Text(stringResource(R.string.play_snack_discard))
        }
    } else {
        Button(
            onClick = if (offer.changed) actions.onStartAgain else actions.onResume,
            modifier = modifier.testTag(PlayTestTags.RESUME),
        ) {
            Text(stringResource(if (offer.changed) R.string.play_start_again else R.string.play_resume))
        }
    }
}

@Composable
private fun SavedGameProgress(offer: ResumeOffer, onPutOnList: () -> Unit) {
    if (offer.total > 0) {
        LinearProgressIndicator(
            progress = { (offer.played.toFloat() / offer.total).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp),
            drawStopIndicator = {},
        )
    }
    offer.sorting?.let { Stages(it) }
    if (offer.tiers.isEmpty()) return
    SoFar(offer.tiers, offer.left)
    OutlinedButton(
        onClick = onPutOnList,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .testTag(PlayTestTags.PUT_ON_LIST_NOW),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Text(stringResource(R.string.play_put_on_my_list_now), textAlign = TextAlign.Center)
    }
}

/** Quick sort's two parts, the one it is in filled. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Stages(sorting: SortingOffer) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        StageChip("1 · " + stringResource(R.string.play_stage_sort) + " · ${sorting.sorted}/${sorting.cards}", now = !sorting.over)
        StageChip("2 · " + stringResource(R.string.play_stage_duels_inside, sorting.top), now = sorting.over)
    }
}

@Composable
private fun StageChip(text: String, now: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Text(
        text = text,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (now) scheme.primaryContainer else scheme.surfaceContainerLow)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        style = SAVED_FIRST,
        color = if (now) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
    )
}

private const val TIERS_SHOWN = 4
private const val CARDS_SHOWN = 6
private val TILE_WIDTH = 24.dp
private val TILE_HEIGHT = 30.dp

/** The first tiers with their first cards, and how many every tier holds. */
@Composable
private fun SoFar(tiers: List<ResultTier>, left: Int) {
    val filled = tiers.filter { it.cards.isNotEmpty() }
    // The line under it says the same in words.
    Column(Modifier.clearAndSetSemantics { }, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        filled.take(TIERS_SHOWN).forEach { SoFarTier(it) }
    }
    val counts = filled.map { "${it.label} ${it.cards.size}" } + if (left > 0) listOf(stringResource(R.string.play_pool) + " $left") else emptyList()
    Text(
        text = stringResource(R.string.play_so_far) + " " + counts.joinToString(" · "),
        style = SAVED_FIRST,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SoFarTier(tier: ResultTier) {
    val colors = tierRowColors(tier.colorLight, tier.colorDark).forSmallText()
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(
            Modifier
                .size(TILE_WIDTH, TILE_HEIGHT)
                .clip(RoundedCornerShape(6.dp))
                .background(colors.band),
            contentAlignment = Alignment.Center,
        ) {
            Text(tier.label, style = SAVED_FIRST.saying(tier.label), fontWeight = FontWeight.Bold, color = colors.onBand, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        tier.cards.take(CARDS_SHOWN).forEach { ResultTile(it.item, it.dashed, TILE_WIDTH, TILE_HEIGHT, MaterialTheme.colorScheme.surfaceContainerLow) }
    }
}

private val SAVED_FIRST = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium)
private val SAVED_SECOND = TextStyle(fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium)

/** «Your game · saved 2 days ago», and the cards that joined a Swiss game since it was put down. */
@Composable
private fun savedFirstLine(offer: ResumeOffer): String {
    val days = remember(offer.savedAt) { daysSince(offer.savedAt) }
    val saved = when (days) {
        0 -> stringResource(R.string.play_your_game_saved_today)
        1 -> stringResource(R.string.play_your_game_saved_yesterday)
        else -> pluralStringResource(R.plurals.play_your_game_saved_days_ago, days, days)
    }
    if (offer.changed || offer.joined == 0) return saved
    return saved + " · " + pluralStringResource(R.plurals.play_new_cards_join, offer.joined, offer.joined)
}

/** Why a game put down cannot go on as it was. */
@Composable
private fun savedProblem(offer: ResumeOffer): String? = when {
    offer.tierGone -> stringResource(R.string.play_tier_gone)
    offer.changed && !offer.canStartAgain && !offer.kind.keepsBoard -> stringResource(R.string.play_too_few_to_start_again)
    offer.changed -> stringResource(R.string.play_board_changed)
    else -> null
}

/** Calendar days, not periods of 24 hours: a game put down last night was put down yesterday. */
internal fun daysSince(then: Long, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): Int {
    val day: (Long) -> LocalDate = { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
    return ChronoUnit.DAYS.between(day(then), day(now)).toInt().coerceAtLeast(0)
}
