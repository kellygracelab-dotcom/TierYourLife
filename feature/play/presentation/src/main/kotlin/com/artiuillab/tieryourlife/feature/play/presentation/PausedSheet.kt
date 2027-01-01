package com.artiuillab.tieryourlife.feature.play.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.AdaptiveSheet
import com.artiuillab.tieryourlife.core.theme.layout.SheetWidth
import com.artiuillab.tieryourlife.core.theme.ui.saying
import com.artiuillab.tieryourlife.feature.tier.board.common.forSmallText
import com.artiuillab.tieryourlife.feature.tier.board.common.tierRowColors
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.ItemTile
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem

/** What "Paused" can do: put the tiers so far on the list, play on, or keep the game for later. */
internal data class PausedActions(
    val onPutOnList: () -> Unit = {},
    val onKeepPlaying: () -> Unit = {},
    val onContinueLater: () -> Unit = {},
)

private const val TIERS_SHOWN = 4
private val BADGE_WIDTH = 40.dp
private val TILE_WIDTH = 36.dp
private val TILE_HEIGHT = 48.dp
private val GAP = 6.dp

/**
 * ✕ during a game (design brief of 22.12, picture 5): the tiers the answers so
 * far give, unsure cards dashed, and three ways on. Letting the sheet go plays on.
 */
@Composable
internal fun PausedSheet(paused: PausedState, progress: String, actions: PausedActions) {
    AdaptiveSheet(onDismiss = actions.onKeepPlaying, width = SheetWidth.Choosing, modifier = Modifier.testTag(PlayTestTags.PAUSED)) {
        PausedContent(paused, progress, actions)
    }
}

@Composable
internal fun PausedContent(paused: PausedState, progress: String, actions: PausedActions) {
    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
    ) {
        Text(stringResource(R.string.play_paused), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(4.dp))
        Text(
            text = progress,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        PausedTiers(paused)
        Spacer(Modifier.height(20.dp))
        PausedButtons(paused.canApply, actions)
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.play_paused_note),
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PausedTiers(paused: PausedState) {
    val filled = paused.tiers.filter { it.cards.isNotEmpty() }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val rows = filled.take(TIERS_SHOWN).map { it to cardsShown(it.cards.size, maxWidth) }
        Column {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { (tier, shown) -> PausedTier(tier, shown) }
            }
            val more = filled.size - TIERS_SHOWN
            if (more > 0) UnderTiers(pluralStringResource(R.plurals.play_more_tiers, more, more))
            if (paused.left > 0) UnderTiers(staysInPool(paused.left))
            // It explains the dashes, so only when one is on screen: a card inside «+N» shows none.
            if (rows.any { (tier, shown) -> tier.cards.take(shown).any { it.dashed } }) UnderTiers(stringResource(R.string.play_paused_dashed))
        }
    }
}

@Composable
internal fun staysInPool(left: Int): String = pluralStringResource(R.plurals.play_stay_in_pool, left, left)

/** A quiet line below a result's tiers. */
@Composable
internal fun UnderTiers(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(top = 8.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** As many cards of a row as fit in [width], with room kept for «+N» when not all do. */
private fun cardsShown(cards: Int, width: Dp): Int {
    val all = BADGE_WIDTH + (TILE_WIDTH + GAP) * cards <= width
    return if (all) cards else ((width - BADGE_WIDTH - COUNT_ROOM) / (TILE_WIDTH + GAP)).toInt().coerceAtLeast(1)
}

@Composable
private fun PausedButtons(canApply: Boolean, actions: PausedActions) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val wide = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
        Button(onClick = actions.onPutOnList, enabled = canApply, modifier = wide.testTag(PlayTestTags.PUT_ON_LIST)) {
            Text(stringResource(R.string.play_put_on_my_list))
        }
        FilledTonalButton(onClick = actions.onKeepPlaying, modifier = wide.testTag(PlayTestTags.KEEP_PLAYING)) {
            Text(stringResource(R.string.play_keep_playing))
        }
        OutlinedButton(onClick = actions.onContinueLater, modifier = wide.testTag(PlayTestTags.CONTINUE_LATER)) {
            Text(stringResource(R.string.play_continue_later))
        }
    }
}

/** A tier's letter on its colour and as many of its cards as fit, the rest counted. */
@Composable
private fun PausedTier(tier: ResultTier, shown: Int) {
    val colors = tierRowColors(tier.colorLight, tier.colorDark).forSmallText()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GAP)) {
        Box(
            Modifier
                .size(width = BADGE_WIDTH, height = TILE_HEIGHT)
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
        tier.cards.take(shown).forEach { ResultTile(it.item, it.dashed, TILE_WIDTH, TILE_HEIGHT) }
        val hidden = tier.cards.size - shown
        if (hidden > 0) {
            Text(text = "+$hidden", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
        }
    }
}

/** Room for «+N» beside the cards, so the count never wraps. */
private val COUNT_ROOM = 36.dp

/** A card of a result; an unsure one has a dashed outline round a softer picture. A name stays full: softer, it falls short of 4.5 to 1. */
@Composable
internal fun ResultTile(item: TierItem, dashed: Boolean, width: Dp, height: Dp, background: Color = Color.Unspecified) {
    val outline = MaterialTheme.colorScheme.outline
    Box(
        Modifier.drawWithContent {
            drawContent()
            if (dashed) {
                drawRoundRect(
                    color = outline,
                    cornerRadius = CornerRadius(6.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
                )
            }
        },
    ) {
        Box(Modifier.alpha(if (dashed && item.imageUrl != null) DASHED_ALPHA else 1f)) { ItemTile(item = item, width = width, height = height, named = false, background = background) }
    }
}

private const val DASHED_ALPHA = 0.7f
