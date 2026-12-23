package com.artiuillab.tieryourlife.feature.play.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.AdaptiveSheet
import com.artiuillab.tieryourlife.core.theme.layout.SheetWidth
import com.artiuillab.tieryourlife.core.theme.layout.currentWindowShape
import com.artiuillab.tieryourlife.core.theme.ui.PushAsk
import com.artiuillab.tieryourlife.core.theme.ui.PushAskSlot
import com.artiuillab.tieryourlife.feature.play.domain.GameKind
import com.artiuillab.tieryourlife.feature.tier.board.common.TierRowColors
import com.artiuillab.tieryourlife.feature.tier.board.common.forSmallText
import com.artiuillab.tieryourlife.feature.tier.board.common.tierRowColors
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.ItemTile
import com.artiuillab.tieryourlife.feature.tier.board.play.PlayRankings
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.core.theme.R as ThemeR
import com.artiuillab.tieryourlife.feature.tier.board.R as BoardR

/** How many tiers the window draws; the rest are counted under them. */
private const val TIERS_SHOWN = 4

/** How many of a tier's pictures stand beside its letter. */
private const val CARDS_SHOWN = 5
private val BADGE_WIDTH = 40.dp
private val TILE_WIDTH = 36.dp
private val GAP = 6.dp

/**
 * The game's end (artboard 35): the result in a few lines over the board —
 * how many cards from how many duels, the first tiers with their cards — and
 * what to do with it: look at the list, share it as a picture, show it among
 * the list's rankings, or play again. The result is on the board already;
 * closing the window leaves it there, and Undo where it always is.
 */
@Composable
internal fun ReadySheet(
    ready: ReadyState,
    rankings: PlayRankings?,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onAgain: () -> Unit,
    pushAsk: PushAsk? = null,
    onPlayNext: () -> Unit = {},
) {
    AdaptiveSheet(onDismiss = onDismiss, width = SheetWidth.Choosing, modifier = Modifier.testTag(PlayTestTags.READY)) {
        ReadyContent(ready, rankings, onDismiss, onShare, onAgain, top = if (currentWindowShape.hasRail) 24.dp else 0.dp, pushAsk = pushAsk, onPlayNext = onPlayNext)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReadyContent(
    ready: ReadyState,
    rankings: PlayRankings?,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onAgain: () -> Unit,
    top: Dp = 0.dp,
    pushAsk: PushAsk? = null,
    onPlayNext: () -> Unit = {},
) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = top, bottom = 16.dp),
        ) {
            Text(
                text = stringResource(R.string.play_ready_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = readySummary(ready),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag(PlayTestTags.READY_SUMMARY),
            )
            Spacer(Modifier.height(16.dp))
            ready.winner?.let { WinnerPlate(it) }
            val filled = ready.board.tiers.filter { !it.isPool && it.items.isNotEmpty() }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                filled.take(TIERS_SHOWN).forEach { ReadyTier(it, ready.dashed) }
            }
            val more = filled.size - TIERS_SHOWN
            if (more > 0) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = pluralStringResource(R.plurals.play_more_tiers, more, more),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (ready.rough) RoughTiers()
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(PlayTestTags.SEE_MY_LIST),
            ) { Text(stringResource(R.string.play_see_my_list)) }
            Spacer(Modifier.height(4.dp))
            // Design brief of 22.12: See my list is the one button; Share and Play again are links under it.
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                TextButton(onClick = onShare, modifier = Modifier.testTag(PlayTestTags.SHARE_RESULT)) {
                    Text(stringResource(BoardR.string.list_settings_share))
                }
                ready.playNext?.let { next ->
                    TextButton(onClick = onPlayNext, modifier = Modifier.testTag(PlayTestTags.PLAY_NEXT)) {
                        Text(stringResource(R.string.play_tier_too, next.label))
                    }
                }
                TextButton(onClick = onAgain, modifier = Modifier.testTag(PlayTestTags.PLAY_AGAIN)) {
                    Text(stringResource(R.string.play_play_again))
                }
                if (rankings != null) {
                    TextButton(
                        onClick = {
                            onDismiss()
                            rankings.onShow()
                        },
                        modifier = Modifier.testTag(PlayTestTags.READY_RANKINGS),
                    ) {
                        Text(stringResource(if (rankings.signedIn) ThemeR.string.ranking_offer_show else R.string.play_sign_in_to_show))
                    }
                }
            }
            if (pushAsk != null) PushAskSlot(stringResource(ThemeR.string.push_ask_result_title), pushAsk)
        }
}

@Composable
private fun readySummary(ready: ReadyState): String {
    if (ready.kind == GameKind.Edges) {
        return if (ready.cards == 0) stringResource(R.string.play_ready_edges_held) else pluralStringResource(R.plurals.play_ready_edges_moved, ready.cards, ready.cards)
    }
    // Quick sort whose first tier took too few cards to play between.
    if (ready.duels == 0) return pluralStringResource(R.plurals.play_ready_sorted, ready.cards, ready.cards)
    val cards = pluralStringResource(ThemeR.plurals.list_items_count, ready.cards, ready.cards)
    val duels = pluralStringResource(R.plurals.play_estimate_duels, ready.duels, ready.duels)
    return stringResource(R.string.play_ready_summary, cards, duels)
}

/** A tier's letter on its colour, and its first pictures beside it. */
@Composable
private fun ReadyTier(tier: Tier, dashed: Set<Long>) {
    val colors = tierRowColors(tier.colorLight, tier.colorDark).forSmallText()
    BoxWithConstraints(Modifier.fillMaxWidth()) { TierLine(tier, colors, maxWidth, dashed) }
}

/** A bracket's winner on a plate of its own: the one thing a knockout is sure of (design brief of 22.12). */
@Composable
private fun WinnerPlate(winner: TierItem) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(10.dp)
            .testTag(PlayTestTags.WINNER),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ItemTile(item = winner, width = TILE_WIDTH, height = 52.dp, named = false, background = MaterialTheme.colorScheme.surfaceContainerLow)
        Column {
            Text(stringResource(R.string.play_winner), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = winner.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Hill and Bracket cut rough tiers: what the dashes mean, and the game that fills every tier. */
@Composable
private fun RoughTiers() {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(PlayTestTags.ROUGH_TIERS),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(stringResource(R.string.play_rough_tiers), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        Text(stringResource(R.string.play_rough_tiers_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun TierLine(tier: Tier, colors: TierRowColors, maxWidth: Dp, dashed: Set<Long>) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GAP)) {
        Box(
            Modifier
                .size(width = BADGE_WIDTH, height = 52.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.band),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = tier.label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onBand,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
        val shown = cardsThatFit(tier.items.size, maxWidth)
        tier.items.take(shown).forEach { item -> ResultTile(item, item.id in dashed, TILE_WIDTH, 52.dp) }
        val hidden = tier.items.size - shown
        if (hidden > 0) {
            Text(
                text = "+$hidden",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * Designer 13.12 (64): «+N» stays on one line. Where it would not fit beside the
 * cards, as in Russian on a 320 dp phone, one more card goes into the count.
 */
@Composable
private fun cardsThatFit(cards: Int, width: Dp): Int {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val density = LocalDensity.current
    fun counter(hidden: Int): Dp =
        if (hidden <= 0) 0.dp else with(density) { measurer.measure("+$hidden", style, softWrap = false).size.width.toDp() } + GAP
    var shown = minOf(cards, CARDS_SHOWN)
    while (shown > 0 && BADGE_WIDTH + (TILE_WIDTH + GAP) * shown + counter(cards - shown) > width) shown--
    return shown
}
