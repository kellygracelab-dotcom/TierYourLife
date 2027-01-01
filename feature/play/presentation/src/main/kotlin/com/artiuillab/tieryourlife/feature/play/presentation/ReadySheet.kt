package com.artiuillab.tieryourlife.feature.play.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.AdaptiveSheet
import com.artiuillab.tieryourlife.core.theme.layout.SheetWidth
import com.artiuillab.tieryourlife.core.theme.layout.currentWindowShape
import com.artiuillab.tieryourlife.core.theme.ui.PushAsk
import com.artiuillab.tieryourlife.core.theme.ui.PushAskSlot
import com.artiuillab.tieryourlife.core.theme.ui.ShareIcon
import com.artiuillab.tieryourlife.core.theme.ui.saying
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

private val BADGE_WIDTH = 40.dp
private val TILE_WIDTH = 36.dp
private val GAP = 6.dp

/**
 * The game's end (artboard 35): the result in a few lines over the board —
 * how many cards from how many duels, every tier with as many of its cards as
 * the row holds — and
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

/** The tiers scroll where they do not all fit; what to do with them stays in sight (UX review 23.12, item 10). */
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
    Column(Modifier.padding(top = top, bottom = 16.dp)) {
        Column(
            Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ready.board.tiers.filter { !it.isPool && it.items.isNotEmpty() }.forEach { ReadyTier(it, ready.dashed) }
            }
            if (ready.left > 0) UnderTiers(staysInPool(ready.left))
            if (ready.rough) RoughTiers()
            if (pushAsk != null) PushAskSlot(stringResource(ThemeR.string.push_ask_result_title), pushAsk)
        }
        ReadyActions(ready, rankings, onDismiss, onShare, onAgain, onPlayNext)
    }
}

/** Look at the list or share it, side by side as on the site; the rest are links under them. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReadyActions(ready: ReadyState, rankings: PlayRankings?, onDismiss: () -> Unit, onShare: () -> Unit, onAgain: () -> Unit, onPlayNext: () -> Unit) {
    Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp)) {
        SeeAndShare(onDismiss, onShare)
        val several = rankings != null || ready.playNext != null
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = if (several) Arrangement.SpaceBetween else Arrangement.Center) {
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
            ready.playNext?.let { next ->
                TextButton(onClick = onPlayNext, modifier = Modifier.testTag(PlayTestTags.PLAY_NEXT)) {
                    Text(stringResource(R.string.play_tier_too, next.label))
                }
            }
            TextButton(onClick = onAgain, modifier = Modifier.testTag(PlayTestTags.PLAY_AGAIN)) {
                Text(stringResource(R.string.play_play_again))
            }
        }
    }
}

private val ACTION_PADDING = PaddingValues(horizontal = 16.dp, vertical = 8.dp)

@Composable
private fun readySummary(ready: ReadyState): String {
    if (ready.kind == GameKind.Edges) {
        return if (ready.cards == 0) stringResource(R.string.play_ready_edges_held) else pluralStringResource(R.plurals.play_ready_edges_moved, ready.cards, ready.cards)
    }
    // Quick sort whose first tier took too few cards to play between.
    if (ready.duels == 0) return pluralStringResource(R.plurals.play_ready_sorted, ready.cards, ready.cards)
    val cards = pluralStringResource(ThemeR.plurals.list_items_count, ready.cards, ready.cards)
    val duels = pluralStringResource(R.plurals.play_estimate_duels, ready.duels, ready.duels)
    // Its cards were placed by taps, not by the duels inside the first tier.
    return if (ready.kind == GameKind.Quick) "$cards · $duels" else stringResource(R.string.play_ready_summary, cards, duels)
}

/** A tier's letter on its colour, and as many of its pictures beside it as the window holds. */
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
                style = MaterialTheme.typography.titleMedium.saying(winner.title),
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
                style = MaterialTheme.typography.titleMedium.saying(tier.label),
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
    var shown = minOf(cards, ((width - BADGE_WIDTH) / (TILE_WIDTH + GAP)).toInt())
    while (shown > 0 && BADGE_WIDTH + (TILE_WIDTH + GAP) * shown + counter(cards - shown) > width) shown--
    return shown
}

/** Two halves; where its half is too narrow for the word, Share takes what it needs and the other wraps. */
@Composable
private fun SeeAndShare(onSee: () -> Unit, onShare: () -> Unit) = BoxWithConstraints {
    val half = (maxWidth - ACTION_GAP) / 2
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(ACTION_GAP)) {
        val tall = Modifier.fillMaxHeight().heightIn(min = 48.dp)
        Button(onClick = onSee, contentPadding = ACTION_PADDING, modifier = tall.weight(1f).testTag(PlayTestTags.SEE_MY_LIST)) {
            Text(stringResource(R.string.play_see_my_list), textAlign = TextAlign.Center)
        }
        FilledTonalButton(onClick = onShare, contentPadding = ACTION_PADDING, modifier = tall.widthIn(min = half).testTag(PlayTestTags.SHARE_RESULT)) {
            ShareIcon(18.dp, LocalContentColor.current)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(BoardR.string.share_button), maxLines = 1)
        }
    }
}

private val ACTION_GAP = 8.dp
