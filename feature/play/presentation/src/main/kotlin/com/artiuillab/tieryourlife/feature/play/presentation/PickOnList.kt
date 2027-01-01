package com.artiuillab.tieryourlife.feature.play.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.layout.atMost
import com.artiuillab.tieryourlife.core.theme.layout.isShortWindow
import com.artiuillab.tieryourlife.core.theme.layout.statusBarRoom
import com.artiuillab.tieryourlife.core.theme.ui.CheckIcon
import com.artiuillab.tieryourlife.core.theme.ui.ClearIcon
import com.artiuillab.tieryourlife.feature.play.domain.MIN_PLAY_CARDS
import com.artiuillab.tieryourlife.feature.tier.board.common.forSmallText
import com.artiuillab.tieryourlife.feature.tier.board.common.tierRowColors
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.ItemTile
import com.artiuillab.tieryourlife.feature.tier.board.R as BoardR

/** What picking cards on the list can do. */
internal data class PickActions(
    val onToggleCard: (Long) -> Unit = {},
    val onToggleTier: (Long) -> Unit = {},
    val onToggleAll: () -> Unit = {},
    val onPlay: () -> Unit = {},
    val onLeave: () -> Unit = {},
)

private val SIDE = 16.dp
private val TILE_WIDTH = 48.dp
private val TILE_HEIGHT = 68.dp
private val GAP = 6.dp
private val ROW_PADDING = 8.dp
private val ROW_CORNER = 12.dp
private val TILE_SHAPE = RoundedCornerShape(6.dp)

/** One line of a tier's cards; a big tier is many of them, and only those on screen are composed. */
private data class PickLine(val group: CardGroup, val cards: List<CardOption>, val first: Boolean, val last: Boolean)

/**
 * The board while its cards are picked for a game (design brief of 22.12,
 * picture 6): a tap picks a card, a tap on a tier's letter all of the tier,
 * and nothing is dragged. Cards left stand below, or, where the window is
 * short or nothing is ranked yet, among the rows.
 */
@Composable
internal fun PickOnList(picker: Picker, actions: PickActions) {
    val ranked = picker.groups.filterNot { it.isPool }
    val pool = picker.groups.firstOrNull { it.isPool }
    val poolInRows = isShortWindow || ranked.isEmpty()
    val byTier = remember(picker.cards) { picker.cards.groupBy { it.tierId } }
    Surface(Modifier.fillMaxSize().testTag(PlayTestTags.PICK_ON_LIST), color = MaterialTheme.colorScheme.surface) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            PickBar(allPicked = picker.picked.size == picker.total, actions)
            BoxWithConstraints(Modifier.weight(1f).atMost(ContentWidth.Board)) {
                val across = maxWidth - SIDE * 2 - ROW_PADDING * 2 + GAP
                val withLetter = columns(across - TILE_WIDTH - GAP)
                val withoutLetter = columns(across)
                LazyColumn(Modifier.fillMaxSize().testTag(PlayTestTags.PICK_ROWS), contentPadding = PaddingValues(start = SIDE, end = SIDE, bottom = 8.dp)) {
                    item(key = "hint") {
                        Text(
                            text = pickHint(picker.picked.size),
                            modifier = Modifier.padding(vertical = 12.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ranked.forEach { group -> pickLines(group, byTier[group.tierId].orEmpty(), withLetter, picker.picked, actions) }
                    if (pool != null && poolInRows) {
                        item(key = "pool-head") { PoolHead(pool, byTier[pool.tierId].orEmpty(), picker.picked, actions) }
                        pickLines(pool, byTier[pool.tierId].orEmpty(), withoutLetter, picker.picked, actions)
                    }
                }
            }
            if (pool != null && !poolInRows) PickPool(pool, byTier[pool.tierId].orEmpty(), picker.picked, actions)
            PickFooter(picker.picked.size, actions.onPlay)
        }
    }
}

/** How to pick, and once something is, how many cards a game needs while there are too few. */
@Composable
private fun pickHint(picked: Int): String =
    if (picked in 1 until MIN_PLAY_CARDS) {
        pluralStringResource(R.plurals.play_pick_at_least, MIN_PLAY_CARDS, MIN_PLAY_CARDS)
    } else {
        stringResource(R.string.play_pick_hint)
    }

private fun columns(room: Dp): Int = (room / (TILE_WIDTH + GAP)).toInt().coerceAtLeast(1)

private fun LazyListScope.pickLines(group: CardGroup, cards: List<CardOption>, columns: Int, picked: Set<Long>, actions: PickActions) {
    val lines = cards.chunked(columns)
    itemsIndexed(lines, key = { index, _ -> "${group.tierId}-$index" }) { index, line ->
        val whole = cards.all { it.item.id in picked }
        PickRow(PickLine(group, line, first = index == 0, last = index == lines.lastIndex), whole, picked, actions)
    }
}

@Composable
private fun PickRow(line: PickLine, whole: Boolean, picked: Set<Long>, actions: PickActions) {
    val top = if (line.first) ROW_CORNER else 0.dp
    val bottom = if (line.last) ROW_CORNER else 0.dp
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = if (line.last) 8.dp else 0.dp)
            .clip(RoundedCornerShape(top, top, bottom, bottom))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(start = ROW_PADDING, end = ROW_PADDING, top = ROW_PADDING, bottom = if (line.last) ROW_PADDING else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(GAP),
    ) {
        when {
            line.group.isPool -> Unit
            line.first -> TierLetter(line.group, whole) { actions.onToggleTier(line.group.tierId) }
            else -> Spacer(Modifier.size(TILE_WIDTH, TILE_HEIGHT))
        }
        line.cards.forEach { PickTile(it, it.item.id in picked, actions.onToggleCard) }
    }
}

/** The tier's letter: a tap picks all of it, or lets all of it go, and a ring says all of it is picked. */
@Composable
private fun TierLetter(group: CardGroup, whole: Boolean, onToggle: () -> Unit) {
    val colors = tierRowColors(group.colorLight, group.colorDark).forSmallText()
    val spoken = listOfNotNull(group.label, group.caption?.takeIf { it.isNotBlank() }).joinToString(" · ")
    Box(
        Modifier
            .size(TILE_WIDTH, TILE_HEIGHT)
            .then(if (whole) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp)).padding(4.dp) else Modifier)
            .clip(RoundedCornerShape(if (whole) 6.dp else 8.dp))
            .background(colors.band)
            .toggleable(value = whole, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = spoken }
            .testTag(PlayTestTags.pickTier(group.tierId)),
        contentAlignment = Alignment.Center,
    ) {
        TierName(group.label, MaterialTheme.typography.titleMedium, colors.onBand, Modifier.padding(horizontal = 2.dp))
    }
}

@Composable
private fun PickTile(option: CardOption, picked: Boolean, onToggle: (Long) -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .toggleable(value = picked, role = Role.Checkbox, onValueChange = { onToggle(option.item.id) })
            .testTag(PlayTestTags.pickCard(option.item.id)),
    ) {
        ItemTile(item = option.item, width = TILE_WIDTH, height = TILE_HEIGHT)
        if (picked) {
            Box(Modifier.matchParentSize().border(3.dp, primary, TILE_SHAPE))
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-4).dp)
                    .size(20.dp)
                    .background(primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) { CheckIcon(14.dp, MaterialTheme.colorScheme.onPrimary) }
        }
    }
}

@Composable
private fun PickBar(allPicked: Boolean, actions: PickActions) {
    val leave = stringResource(BoardR.string.tier_detail_credits_close)
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer)
            .statusBarRoom()
            .heightIn(min = 56.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val content = MaterialTheme.colorScheme.onPrimaryContainer
        IconButton(onClick = actions.onLeave, modifier = Modifier.semantics { contentDescription = leave }.testTag(PlayTestTags.PICK_LEAVE)) { ClearIcon(24.dp, content) }
        Text(
            text = stringResource(R.string.play_pick_cards_title),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge.copy(lineHeight = 1.25.em),
            autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = MaterialTheme.typography.titleLarge.fontSize, stepSize = 1.sp),
            color = content,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        TextButton(onClick = actions.onToggleAll, modifier = Modifier.testTag(PlayTestTags.PICK_ALL)) {
            Text(stringResource(if (allPicked) R.string.play_clear_selection else R.string.play_select_all), color = content)
        }
    }
}

@Composable
private fun PoolHead(pool: CardGroup, cards: List<CardOption>, picked: Set<Long>, actions: PickActions) {
    val whole = cards.all { it.item.id in picked }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(BoardR.string.tier_detail_pool_count, pool.count),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        TextButton(onClick = { actions.onToggleTier(pool.tierId) }, modifier = Modifier.testTag(PlayTestTags.pickTier(pool.tierId))) {
            Text(if (whole) stringResource(R.string.play_clear_selection) else stringResource(R.string.play_select_all_n, pool.count))
        }
    }
}

/** Cards left under the rows, one line that scrolls sideways, as the board keeps them. */
@Composable
private fun PickPool(pool: CardGroup, cards: List<CardOption>, picked: Set<Long>, actions: PickActions) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.atMost(ContentWidth.Board)) {
            Box(Modifier.padding(start = SIDE, end = 4.dp)) { PoolHead(pool, cards, picked, actions) }
            LazyRow(
                contentPadding = PaddingValues(start = SIDE, end = SIDE, top = 4.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(GAP),
            ) {
                items(cards, key = { it.item.id }) { PickTile(it, it.item.id in picked, actions.onToggleCard) }
            }
        }
    }
}

@Composable
private fun PickFooter(count: Int, onPlay: () -> Unit) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        Modifier
            .atMost(ContentWidth.Board)
            .navigationBarsPadding()
            .padding(horizontal = SIDE, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = pluralStringResource(R.plurals.play_n_selected, count, count),
            modifier = Modifier.testTag(PlayTestTags.PICK_COUNT),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onClick = onPlay,
            enabled = count >= MIN_PLAY_CARDS,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(PlayTestTags.PICK_PLAY),
        ) {
            Text(
                text = if (count == 0) stringResource(R.string.play_title) else pluralStringResource(R.plurals.play_play_n_cards, count, count),
                textAlign = TextAlign.Center,
            )
        }
    }
}
