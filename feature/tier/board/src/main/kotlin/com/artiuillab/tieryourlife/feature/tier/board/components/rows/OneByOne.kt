package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artiuillab.tieryourlife.core.theme.layout.BoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.ui.ViewCarouselIcon
import com.artiuillab.tieryourlife.core.theme.ui.saying
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.common.forLetterOnButton
import com.artiuillab.tieryourlife.feature.tier.board.common.tierRowColors
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/** A card on the board tapped while ranking one at a time: [selectedId] is drawn picked, [onPick] picks or lets go. */
@Stable
class CardPicking(
    val selectedId: Long?,
    val onPick: (itemId: Long) -> Unit,
    /** What a screen reader calls [onPick], where it is not picking the card or letting it go. */
    @param:StringRes val label: Int? = null,
)

/** Null where cards are not picked by a tap (a board only looked at, a cover): a double tap still opens a card. */
val LocalCardPicking = compositionLocalOf<CardPicking?> { null }

/**
 * While a card is picked on an ordinary board, a tap on a tier puts it at that tier's end (as on the site);
 * null otherwise, and a tap on a tier's band edits it.
 */
val LocalTierPlacing = compositionLocalOf<((tierId: Long) -> Unit)?> { null }

/** "Tap a card, then the tier it belongs in" on an ordinary board: the card picked, and where it goes. */
@Stable
internal class TapPlacing(private val move: (itemId: Long, toTierId: Long, toPosition: Int) -> Unit) {
    var selectedId by mutableStateOf<Long?>(null)
        private set

    fun pick(itemId: Long) {
        selectedId = itemId.takeUnless { it == selectedId }
    }

    fun letGo() {
        selectedId = null
    }

    /** The picked card, if it is still on [list]. */
    fun picked(list: TierList): Long? = selectedId?.takeIf { id -> list.where(id) != null }

    /** The picked card into [tierId]; with none picked, [offered], the one a tip rings. */
    fun place(list: TierList, tierId: Long, offered: Long? = null) {
        val itemId = picked(list) ?: offered
        selectedId = null
        val tier = list.tiers.firstOrNull { it.id == tierId }
        val from = itemId?.let { list.where(it) }
        if (itemId == null || tier == null || from == null) return
        val end = if (from.fromTierId == tierId) tier.items.size - 1 else tier.items.size
        if (from.fromTierId != tierId || from.fromIndex != end) move(itemId, tierId, end)
    }
}

@Composable
internal fun rememberTapPlacing(move: (itemId: Long, toTierId: Long, toPosition: Int) -> Unit): TapPlacing {
    val latest by rememberUpdatedState(move)
    return remember { TapPlacing { itemId, toTierId, toPosition -> latest(itemId, toTierId, toPosition) } }
}

/** Where a placed card came from, to put it back. */
internal data class Placement(val itemId: Long, val fromTierId: Long, val fromIndex: Int)

/**
 * Ranking one card at a time: the pool's cards come up in the pool's order,
 * a tier's button sends the card to that tier's end, Skip passes it over
 * without moving it, and a card tapped on the board comes up instead, to move
 * again or go back to the pool. Agreed with the site, 16.11.2026.
 */
@Stable
class OneByOne internal constructor(private val move: (itemId: Long, toTierId: Long, toPosition: Int) -> Unit) {
    var selectedId by mutableStateOf<Long?>(null)
        private set
    private var addedPoolId by mutableStateOf<Long?>(null)
    private var skipped by mutableStateOf(emptySet<Long>())
    private val placements = mutableStateListOf<Placement>()

    val canUndo: Boolean get() = placements.isNotEmpty()

    /** The card a tier's button would place: the one picked on the board, or the pool's next. */
    fun current(list: TierList): TierItem? {
        val picked = selectedId?.let { id -> list.ranked().flatMap { it.items }.firstOrNull { it.id == id } }
        if (picked != null) return picked
        val pool = list.pool()?.items.orEmpty()
        addedPoolId?.let { id -> pool.firstOrNull { it.id == id }?.let { return it } }
        return pool.firstOrNull { it.id !in skipped } ?: pool.firstOrNull()
    }

    fun showAdded(id: Long) {
        selectedId = null
        addedPoolId = id
    }

    val isPicked: Boolean get() = selectedId != null

    fun pick(itemId: Long) {
        selectedId = itemId.takeUnless { it == selectedId }
    }

    fun place(list: TierList, item: TierItem, tier: Tier) {
        val from = list.where(item.id) ?: return
        val end = if (from.fromTierId == tier.id) tier.items.size - 1 else tier.items.size
        if (from.fromTierId == tier.id && from.fromIndex == end) return done()
        placements += from
        move(item.id, tier.id, end)
        done()
    }

    fun toPool(list: TierList, item: TierItem) {
        val pool = list.pool() ?: return
        val from = list.where(item.id) ?: return
        if (from.fromTierId == pool.id) return done()
        placements += from
        move(item.id, pool.id, pool.items.size)
        done()
    }

    fun skip(list: TierList, item: TierItem) {
        if (selectedId != null) return done()
        val pool = list.pool()?.items.orEmpty()
        addedPoolId = null
        val passed = skipped + item.id
        // Past the last card the pool starts again from the first it passed.
        skipped = if (pool.all { it.id in passed }) emptySet() else passed
    }

    fun undo() {
        val last = placements.removeLastOrNull() ?: return
        skipped = skipped - last.itemId
        move(last.itemId, last.fromTierId, last.fromIndex)
        done()
    }

    private fun done() {
        addedPoolId = null
        selectedId = null
    }
}

private fun TierList.ranked() = tiers.filterNot { it.isPool }

private fun TierList.pool() = tiers.firstOrNull { it.isPool }

internal fun TierList.where(itemId: Long): Placement? = tiers.firstNotNullOfOrNull { tier ->
    tier.items.indexOfFirst { it.id == itemId }.takeIf { it >= 0 }?.let { Placement(itemId, tier.id, it) }
}

@Composable
internal fun rememberOneByOne(move: (itemId: Long, toTierId: Long, toPosition: Int) -> Unit): OneByOne {
    val latest by rememberUpdatedState(move)
    return remember { OneByOne { itemId, toTierId, toPosition -> latest(itemId, toTierId, toPosition) } }
}

/** The pool's switch where one at a time is [offered], or null; with nothing [waiting] in the pool only the way out of it. */
internal fun oneByOneSwitch(offered: Boolean, waiting: Int, memory: BoardLayoutMemory): (@Composable (worded: Boolean) -> Unit)? = if (offered && (waiting > 0 || memory.oneCardAtATime)) {
    { worded -> OneByOneToggle(on = memory.oneCardAtATime, onToggle = { memory.oneCardAtATime = !memory.oneCardAtATime }, worded = worded) }
} else {
    null
}

/**
 * The switch between dragging and one card at a time: a chip with its word,
 * as on the site, since the picture alone said nothing. 32 to see, 48 to touch.
 */
@Composable
internal fun OneByOneToggle(on: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier, worded: Boolean = true) {
    val word = stringResource(R.string.one_by_one_toggle)
    val icon: @Composable () -> Unit = {
        ViewCarouselIcon(FilterChipDefaults.IconSize, if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
    }
    FilterChip(
        selected = on,
        onClick = onToggle,
        // Where the pool's count would break across lines, the picture stays, centred, and the word is only said.
        label = { if (worded) Text(text = word, maxLines = 1) else icon() },
        modifier = modifier
            .then(if (worded) Modifier else Modifier.semantics { contentDescription = word })
            .testTag(TierDetailTestTags.ONE_BY_ONE_TOGGLE),
        leadingIcon = icon.takeIf { worded },
    )
}

/**
 * The pool while ranking one card at a time: the card large, a button in each
 * tier's colour, Skip, and Undo once something was placed. [beside] lays the
 * buttons beside the card, as under the rows; a narrow column puts them under it.
 * On a phone's tray ([strip]) the card's name and what is left stand beside it,
 * the switch comes down from the tray's head, and the tiers take one row. In
 * the column beside a short window's rows ([column]) the same, the card smaller
 * and the count left to the column's head.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OneByOnePanel(
    list: TierList,
    state: OneByOne,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    beside: Boolean = true,
    strip: Boolean = false,
    column: Boolean = false,
) {
    val ranked = list.ranked()
    val left = list.pool()?.items?.size ?: 0
    val added = LocalAddedPoolCard.current
    LaunchedEffect(added?.id) {
        added?.let {
            state.showAdded(it.id)
            it.shown(it.id)
        }
    }
    val card = state.current(list)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { event -> card != null && onKey(event, list, ranked, card, state) }
            .testTag(TierDetailTestTags.ONE_BY_ONE_PANEL)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (card == null) {
            AllPlaced(canUndo = state.canUndo, onUndo = state::undo, onExit = onExit)
            return@Column
        }
        if (strip) {
            StripPanel(list = list, ranked = ranked, card = card, left = left, state = state, onExit = onExit)
            return@Column
        }
        if (column) {
            ColumnPanel(list = list, ranked = ranked, card = card, state = state, onExit = onExit)
            return@Column
        }
        val buttons: @Composable () -> Unit = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ranked.forEach { tier -> TierButton(tier) { state.place(list, card, tier) } }
            }
        }
        if (beside) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                BigCard(card, picked = state.isPicked)
                Box(Modifier.weight(1f)) { buttons() }
            }
        } else {
            Box(Modifier.align(Alignment.CenterHorizontally)) { BigCard(card, picked = state.isPicked) }
            buttons()
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = pluralStringResource(R.plurals.pool_cards_left, left, left),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            UndoAndToPool(list, card, state)
            SkipButton { state.skip(list, card) }
        }
    }
}

/**
 * The phone's tray: the card, beside it its name, what is left, the switch
 * and Skip; under them every tier in one row of equal buttons, or two rows
 * when there are more than six, each still a thumb wide.
 */
@Composable
private fun StripPanel(list: TierList, ranked: List<Tier>, card: TierItem, left: Int, state: OneByOne, onExit: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        BigCard(card, picked = state.isPicked)
        // Sized by its content, at least the card's height: a weighted spacer here would stretch the tray to the screen.
        Column(Modifier.weight(1f).heightIn(min = BIG_CARD_HEIGHT), verticalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text(
                    text = card.title,
                    modifier = Modifier.testTag(TierDetailTestTags.ONE_BY_ONE_NAME),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, lineHeight = 28.sp).saying(card.title),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = pluralStringResource(R.plurals.pool_cards_left, left, left),
                        modifier = Modifier.weight(1f).testTag(TierDetailTestTags.POOL_COUNT),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    UndoAndToPool(list, card, state)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OneByOneToggle(on = true, onToggle = onExit)
                Spacer(Modifier.weight(1f))
                SkipButton { state.skip(list, card) }
            }
        }
    }
    TierButtonRows(ranked, card) { tier -> state.place(list, card, tier) }
}

/**
 * Beside a short window's rows: the card and its name, the tiers in a row a
 * thumb high, the switch and Skip. The card gives up height first, so the
 * buttons under it stay whole in a window 360 high.
 */
@Composable
private fun ColumnPanel(list: TierList, ranked: List<Tier>, card: TierItem, state: OneByOne, onExit: () -> Unit) {
    BoxWithConstraints {
        val cardHeight = columnCardHeight(maxHeight, tierButtonRows(ranked.size).rows)
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(PANEL_GAP)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigCard(card, picked = state.isPicked, width = cardHeight * SMALL_CARD_WIDTH.value / SMALL_CARD_HEIGHT.value, height = cardHeight)
                Column(Modifier.weight(1f)) {
                    Text(
                        text = card.title,
                        modifier = Modifier.testTag(TierDetailTestTags.ONE_BY_ONE_NAME),
                        style = MaterialTheme.typography.bodyLarge.saying(card.title),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = if (cardHeight < SMALL_CARD_HEIGHT) 2 else 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) { UndoAndToPool(list, card, state) }
                }
            }
            TierButtonRows(ranked, card, top = 0.dp) { tier -> state.place(list, card, tier) }
            Row(Modifier.heightIn(min = SWITCH_ROW_HEIGHT), verticalAlignment = Alignment.CenterVertically) {
                OneByOneToggle(on = true, onToggle = onExit)
                Spacer(Modifier.weight(1f))
                SkipButton { state.skip(list, card) }
            }
        }
    }
}

/** What is left for the card once the tier buttons and the switch's row are under it, between the smallest card and the usual one. */
internal fun columnCardHeight(room: Dp, tierRows: Int): Dp {
    val below = PANEL_GAP * 2 + TIER_BUTTON_ROW_HEIGHT * tierRows + TIER_ROW_GAP * (tierRows - 1) + SWITCH_ROW_HEIGHT
    return (room - below).coerceIn(SMALLEST_CARD_HEIGHT, SMALL_CARD_HEIGHT)
}

@Composable
private fun UndoAndToPool(list: TierList, card: TierItem, state: OneByOne) {
    if (state.canUndo) {
        TextButton(onClick = state::undo, contentPadding = TIGHT_TEXT_BUTTON, modifier = Modifier.testTag(TierDetailTestTags.ONE_BY_ONE_UNDO)) {
            Text(stringResource(R.string.tier_detail_snackbar_undo), maxLines = 1)
        }
    }
    if (state.isPicked) {
        TextButton(onClick = { state.toPool(list, card) }, contentPadding = TIGHT_TEXT_BUTTON, modifier = Modifier.testTag(TierDetailTestTags.ONE_BY_ONE_TO_POOL)) {
            Text(stringResource(R.string.one_by_one_to_pool), maxLines = 1)
        }
    }
}

@Composable
private fun SkipButton(onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.testTag(TierDetailTestTags.ONE_BY_ONE_SKIP)) {
        Text(stringResource(R.string.one_by_one_skip), maxLines = 1)
    }
}

/** Equal buttons, at most six to a row, the rows as even as the count allows. */
@Composable
private fun TierButtonRows(ranked: List<Tier>, card: TierItem, top: Dp = 12.dp, onPlace: (Tier) -> Unit) {
    val rows = tierButtonRows(ranked.size)
    Column(Modifier.padding(top = top), verticalArrangement = Arrangement.spacedBy(TIER_ROW_GAP)) {
        ranked.chunked(rows.perRow).forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                line.forEach { tier ->
                    WideTierButton(tier, card, Modifier.weight(1f)) { onPlace(tier) }
                }
                repeat(rows.perRow - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** How many rows the tier buttons take and how many stand in each. */
internal data class TierButtonLayout(val rows: Int, val perRow: Int)

internal fun tierButtonRows(tiers: Int): TierButtonLayout {
    val rows = ((tiers + MAX_TIER_BUTTONS_IN_A_ROW - 1) / MAX_TIER_BUTTONS_IN_A_ROW).coerceAtLeast(1)
    return TierButtonLayout(rows = rows, perRow = ((tiers + rows - 1) / rows).coerceAtLeast(1))
}

@Composable
private fun WideTierButton(tier: Tier, card: TierItem, modifier: Modifier, onClick: () -> Unit) {
    val colors = tierRowColors(tier.colorLight, tier.colorDark).forLetterOnButton()
    val description = stringResource(R.string.one_by_one_place_in, card.title, tier.label)
    Box(
        modifier = modifier
            .height(TIER_BUTTON_ROW_HEIGHT)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.band)
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = description
            }
            .testTag(TierDetailTestTags.oneByOneTier(tier.id))
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = tier.label,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp).saying(tier.label),
            color = colors.onBand,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

/** 1 to 9 for the tiers, Space or → to skip, Backspace back to the pool, Ctrl+Z to undo: the site's keys. */
private fun onKey(event: KeyEvent, list: TierList, ranked: List<Tier>, card: TierItem, state: OneByOne): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    val digit = DIGITS.indexOf(event.key)
    when {
        digit >= 0 -> ranked.getOrNull(digit)?.let { state.place(list, card, it) } ?: return false
        event.key == Key.Spacebar || event.key == Key.DirectionRight -> state.skip(list, card)
        event.key == Key.Backspace && state.isPicked -> state.toPool(list, card)
        event.key == Key.Z && event.isCtrlPressed -> state.undo()
        else -> return false
    }
    return true
}

private val DIGITS = listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine)

@Composable
private fun BigCard(card: TierItem, picked: Boolean, width: Dp = BIG_CARD_WIDTH, height: Dp = BIG_CARD_HEIGHT) {
    AnimatedContent(targetState = card, transitionSpec = { fadeIn() togetherWith fadeOut() }, contentKey = { it.id }, label = "current card") { shown ->
        val spoken = shown.spokenName()
        Box(
            Modifier
                .testTag(TierDetailTestTags.ONE_BY_ONE_CARD)
                .semantics { contentDescription = spoken },
        ) {
            ProvideTextCardRoom(listOf(shown), width, height, 0.dp) {
                ItemTile(item = shown, width = width, height = height, named = false)
            }
            if (picked) PickedOutline(width, height)
        }
    }
}

@Composable
private fun TierButton(tier: Tier, onClick: () -> Unit) {
    val colors = tierRowColors(tier.colorLight, tier.colorDark).forLetterOnButton()
    Box(
        modifier = Modifier
            .heightIn(min = TIER_BUTTON_HEIGHT)
            .widthIn(min = TIER_BUTTON_WIDTH, max = TIER_BUTTON_MAX_WIDTH)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.band)
            .clickable(onClick = onClick)
            .semantics { role = Role.Button }
            .testTag(TierDetailTestTags.oneByOneTier(tier.id))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = tier.label,
            style = MaterialTheme.typography.titleMedium.saying(tier.label),
            color = colors.onBand,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AllPlaced(canUndo: Boolean, onUndo: () -> Unit, onExit: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.one_by_one_done),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (canUndo) {
            TextButton(onClick = onUndo, modifier = Modifier.testTag(TierDetailTestTags.ONE_BY_ONE_UNDO)) {
                Text(stringResource(R.string.tier_detail_snackbar_undo))
            }
        }
        TextButton(onClick = onExit, modifier = Modifier.testTag(TierDetailTestTags.ONE_BY_ONE_EXIT)) {
            Text(stringResource(R.string.one_by_one_exit))
        }
    }
}

/** The ring around a card picked to move, on the board and in the panel. */
@Composable
internal fun PickedOutline(width: Dp, height: Dp) {
    Box(Modifier.size(width, height).border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp)))
}

private val BIG_CARD_WIDTH = 96.dp
private val BIG_CARD_HEIGHT = 136.dp
private val SMALL_CARD_WIDTH = 72.dp
private val SMALL_CARD_HEIGHT = 100.dp
private val SMALLEST_CARD_HEIGHT = 56.dp
private val PANEL_GAP = 8.dp
private val TIER_ROW_GAP = 6.dp
private val SWITCH_ROW_HEIGHT = 48.dp
private val TIER_BUTTON_ROW_HEIGHT = 48.dp
private const val MAX_TIER_BUTTONS_IN_A_ROW = 6
private val TIGHT_TEXT_BUTTON = PaddingValues(horizontal = 8.dp)
private val TIER_BUTTON_HEIGHT = 44.dp
private val TIER_BUTTON_WIDTH = 52.dp
private val TIER_BUTTON_MAX_WIDTH = 140.dp
