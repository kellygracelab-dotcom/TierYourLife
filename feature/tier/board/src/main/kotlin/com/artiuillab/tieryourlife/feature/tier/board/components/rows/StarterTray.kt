package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.LocalBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.ui.CheckIcon
import com.artiuillab.tieryourlife.core.theme.ui.PlusIcon
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.components.drag.DraggableTile
import com.artiuillab.tieryourlife.feature.tier.board.components.drag.TierDragController
import com.artiuillab.tieryourlife.feature.tier.board.components.drag.TileScroll
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem

/**
 * Popular cards in the tray of a list just started with a theme (UX review 23.12, item 6). They are nobody's
 * until tapped: not counted, not kept, not published. [onLeave] sends them away for good.
 */
@Immutable
class StarterTray(
    val title: String,
    val cards: List<StarterCard>,
    val onToggle: (StarterCard) -> Unit,
    val onLeave: () -> Unit,
)

/** [added] is the card of the list it has become; [checked] already while it is on its way there. */
@Immutable
data class StarterCard(val card: TierItem, val added: TierItem? = null, val checked: Boolean = added != null)

/** What moves a card out of the tray, the same as for the cards of the pool. */
internal class TrayCalls(
    val poolId: Long,
    val dragController: TierDragController,
    val onMoveItem: (itemId: Long, toTierId: Long, toPosition: Int) -> Unit,
    val onDeleteItem: (itemId: Long) -> Unit,
    val onDoubleTap: (itemId: Long) -> Unit,
)

/** The words and one line of cards: on a phone together as tall as the pool's own line, so the tray stays put. */
@Composable
internal fun StarterRow(starters: StarterTray, docked: Boolean, calls: TrayCalls) {
    LeaveOnOneByOne(starters)
    SideEffect { calls.dragController.unregisterItemsRow(calls.poolId) }
    Column(Modifier.fillMaxWidth().testTag(TierDetailTestTags.STARTERS)) {
        StarterTitle(starters.title, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(starters.cards, key = { it.card.id }) { StarterTile(it, starters.onToggle, if (docked) FULL_TILE else LOW_TILE, TileScroll.Sideways, calls) }
        }
    }
}

/** The same beside the rows, where the pool is a column. */
@Composable
internal fun StarterGrid(starters: StarterTray, roomy: Boolean, calls: TrayCalls, modifier: Modifier = Modifier) {
    LeaveOnOneByOne(starters)
    Column(modifier.fillMaxWidth().testTag(TierDetailTestTags.STARTERS)) {
        StarterTitle(starters.title, Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (roomy) 4 else 3),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(starters.cards, key = { it.card.id }) {
                Box(contentAlignment = Alignment.Center) { StarterTile(it, starters.onToggle, FULL_TILE, TileScroll.UpAndDown, calls) }
            }
        }
    }
}

/** Switching to one card at a time is the start of placing. */
@Composable
private fun LeaveOnOneByOne(starters: StarterTray) {
    val oneByOne = LocalBoardLayoutMemory.current.oneCardAtATime
    val atFirst = remember { oneByOne }
    LaunchedEffect(oneByOne) { if (oneByOne != atFirst) starters.onLeave() }
}

@Composable
private fun StarterTitle(title: String, modifier: Modifier) = Text(
    title,
    modifier = modifier,
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
)

/** One that was added is a card like any other: it can be dragged to a tier; a tap takes it off the list again. */
@Composable
private fun StarterTile(starter: StarterCard, onToggle: (StarterCard) -> Unit, size: DpSize, scroll: TileScroll, calls: TrayCalls) {
    Box {
        val added = starter.added
        if (added != null) {
            CompositionLocalProvider(
                LocalCardPicking provides CardPicking(selectedId = null, onPick = { onToggle(starter) }, label = R.string.tier_detail_move_sheet_remove_title),
            ) {
                DraggableTile(
                    item = added,
                    sourceTierId = calls.poolId,
                    width = size.width,
                    height = size.height,
                    dragController = calls.dragController,
                    onMoveItem = calls.onMoveItem,
                    onDeleteItem = calls.onDeleteItem,
                    modifier = Modifier.semantics { toggleableState = ToggleableState.On },
                    onDoubleTap = calls.onDoubleTap,
                    scroll = scroll,
                )
            }
        } else {
            val name = starter.card.spokenName()
            Box(
                Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .toggleable(value = starter.checked, role = Role.Checkbox, onValueChange = { onToggle(starter) })
                    .semantics(mergeDescendants = true) { contentDescription = name }
                    .testTag(TierDetailTestTags.starter(starter.card.id)),
            ) { ItemTile(item = starter.card, width = size.width, height = size.height) }
        }
        Mark(starter.checked, Modifier.align(Alignment.TopEnd).padding(4.dp))
    }
}

/** A plus on a card to be had, a check on one that is on the list; at the top, clear of the title. */
@Composable
private fun Mark(checked: Boolean, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier
            .size(MARK)
            .border(1.5.dp, scheme.surfaceContainer, CircleShape)
            .padding(1.dp)
            .clip(CircleShape)
            .background(if (checked) scheme.primary else scheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) CheckIcon(MARK_ICON, scheme.onPrimary) else PlusIcon(MARK_ICON, scheme.onPrimaryContainer)
    }
}

private val MARK: Dp = 20.dp
private val MARK_ICON: Dp = 13.dp
private val FULL_TILE = DpSize(52.dp, 76.dp)

/** With the words above it, no taller than [FULL_TILE]. */
private val LOW_TILE = DpSize(39.dp, 56.dp)
