package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.settings.Features
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.color.TierYourLifeMedia
import com.artiuillab.tieryourlife.core.theme.layout.LocalBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.tips.Tip
import com.artiuillab.tieryourlife.core.theme.tips.tipAnchor
import com.artiuillab.tieryourlife.core.theme.ui.AutoAwesomeIcon
import com.artiuillab.tieryourlife.core.theme.ui.CheckCircleIcon
import com.artiuillab.tieryourlife.core.theme.ui.PanelCloseIcon
import com.artiuillab.tieryourlife.core.theme.ui.PanelOpenIcon
import com.artiuillab.tieryourlife.core.theme.ui.PlusIcon
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.common.dashedBorder
import com.artiuillab.tieryourlife.feature.tier.board.components.drag.DraggableTile
import com.artiuillab.tieryourlife.feature.tier.board.components.drag.TierDragController
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.LocalPickedCard
import com.artiuillab.tieryourlife.feature.tier.board.components.previewTierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier

/** Open in a short window: three cards abreast, readable and draggable. Nothing narrower is either. */
val POOL_COLUMN_WIDTH: Dp = 216.dp

/** Ranking one card at a time in a short window: wide enough for a row of tier buttons a thumb wide. */
val POOL_COLUMN_ONE_BY_ONE_WIDTH: Dp = 320.dp

/** Open beside a board held sideways on a tablet; a little narrower when the pane of boards stands beside it too. */
val POOL_COLUMN_WIDE_WIDTH: Dp = 300.dp
val POOL_COLUMN_WIDE_WIDTH_BESIDE_INDEX: Dp = 268.dp

/** Folded: a strip with the way back, the count and Add. */
val POOL_STRIP_WIDTH: Dp = 56.dp

/** Around the column, so it reads as a card beside the rows rather than a wall. */
val POOL_COLUMN_MARGIN: Dp = 8.dp

private val POOL_TILE_WIDTH = 52.dp
private val POOL_TILE_HEIGHT = 76.dp
private val POOL_CORNER = 16.dp
private const val WIDTH_MILLIS = 200

/** Everything placed: the success green of the design, light and dark. */
private val PlacedLight = Color(0xFF3F7F55)
private val PlacedDark = Color(0xFF7BD394)

/**
 * The pool beside the rows instead of under them, for a window whose height
 * is better spent on rows: a phone held sideways, a tablet held as one. Open
 * while anything is left to rank, a card as tall as what it holds; folded to
 * a strip when it is empty or the person folds it. The person's choice is kept
 * on this device and wins until the pool's count changes. Cards are dragged
 * out of it and back exactly as from the strip under the rows; a drop lands
 * where the finger points, by the rule the rows use for their grids. While a
 * card is lifted the head becomes the trash.
 */
@Composable
fun PoolColumn(
    pool: Tier,
    onAddClick: (() -> Unit)?,
    onGenerateClick: () -> Unit,
    dragController: TierDragController,
    onMoveItem: (itemId: Long, toTierId: Long, toPosition: Int) -> Unit,
    onDeleteItem: (itemId: Long) -> Unit,
    modifier: Modifier = Modifier,
    onDoubleTap: (itemId: Long) -> Unit = {},
    readOnly: Boolean = false,
    canAddCards: Boolean = !readOnly,
    /** A tablet's column: wider, four cards abreast, a larger head. */
    roomy: Boolean = false,
    indexBeside: Boolean = false,
    /** A line under the pool's title from the screen around the board: a reader's word on what their copy is. */
    note: (@Composable () -> Unit)? = null,
    /**
     * Which of a screen's arrangements is shown: the choice then belongs to
     * that side alone, kept for this screen rather than for the device, and
     * starts again from the rule each time the side changes.
     */
    side: Any? = null,
    /** The pool ranked one card at a time, offered by a switch in the head; null where the board is not one's own. */
    oneByOnePanel: (@Composable (beside: Boolean) -> Unit)? = null,
    openAtStart: Boolean = false,
    /** Popular cards to start with, in the place of the pool's own. */
    starters: StarterTray? = null,
    /** What the head asks for in place of its count, on one's own list with almost nothing on it. */
    ask: String? = null,
) {
    val memory = LocalBoardLayoutMemory.current
    val count = pool.items.size
    var sideChoice by rememberSaveable(pool.id, side) { mutableStateOf<Boolean?>(null) }
    // The count the person's choice was made against; a different count hands
    // the decision back to the board.
    var seenCount by rememberSaveable(pool.id) { mutableIntStateOf(count) }
    LaunchedEffect(count) {
        if (count != seenCount) {
            if (side == null) memory.poolColumnCollapsed = null
            sideChoice = null
            seenCount = count
        }
    }
    val choice = if (side != null) sideChoice else memory.poolColumnCollapsed
    val collapsed = choice ?: !poolInitiallyExpanded(count, openAtStart)
    val choose: (Boolean) -> Unit = { fold -> if (side != null) sideChoice = fold else memory.poolColumnCollapsed = fold }
    OpenPoolAfterAdd { choose(false) }
    OpenForStarters(starters) { choose(false) }
    val panel = oneByOnePanel.takeIf { memory.oneCardAtATime && starters == null }
    // In a short window the panel brings its own count and switch; the head keeps only the way to fold.
    val panelOwnsHead = panelOwnsHead(panel != null, roomy)
    val openWidth = openColumnWidth(roomy, indexBeside, panelOwnsHead)
    val width by animateDpAsState(if (collapsed) POOL_STRIP_WIDTH else openWidth, tween(WIDTH_MILLIS), label = "pool column width")
    val isHovered = dragController.isDragging && dragController.hoveredTierId == pool.id
    val lifting = dragController.draggedPayload != null && !readOnly

    // The strip under the rows registered its row of cards for drops along
    // it; a column has none, so a drop here goes by the cards' own places.
    SideEffect { dragController.unregisterItemsRow(pool.id) }
    DisposableEffect(pool.id) {
        onDispose { dragController.unregisterRowBounds(pool.id) }
    }

    Column(
        modifier = modifier
            .width(width)
            .clip(RoundedCornerShape(POOL_CORNER))
            .onGloballyPositioned { coordinates -> dragController.registerRowBounds(pool.id, coordinates.boundsInRoot()) }
            .testTag(TierDetailTestTags.POOL_COLUMN)
            .poolReturnTarget(LocalReturnToPool.current)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .hoverOutline(isHovered),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (collapsed) {
            FoldedStrip(
                count = count,
                readOnly = !canAddCards,
                lifting = lifting,
                dragController = dragController,
                onOpen = { choose(false) },
                onAddClick = onAddClick,
            )
            return@Column
        }
        OpenColumnHead(
            count = count,
            roomy = roomy,
            readOnly = !canAddCards,
            lifting = lifting,
            dragController = dragController,
            note = note,
            onFold = { choose(true) },
            onAddClick = onAddClick.takeUnless { panelOwnsHead },
            onGenerateClick = onGenerateClick,
            cardsLeft = panelOwnsHead,
            ask = ask.takeUnless { panelOwnsHead },
        )
        OpenColumnBody(
            pool = pool,
            roomy = roomy,
            starters = starters,
            panel = panel,
            panelOwnsHead = panelOwnsHead,
            calls = TrayCalls(pool.id, dragController, onMoveItem, onDeleteItem, onDoubleTap),
            modifier = Modifier.weight(1f, fill = false),
        )
        // At the foot, so the head leaves a short window's cards their room.
        if (!panelOwnsHead) {
            oneByOneSwitch(offered = oneByOnePanel != null, waiting = count, memory = memory)?.let { Box(Modifier.padding(bottom = 10.dp)) { it(true) } }
        }
    }
}

/** The open column's cards, three or four abreast; while a card hovers, its slot takes a cell and the lifted card goes last. */
@Composable
private fun OpenForStarters(starters: StarterTray?, open: () -> Unit) {
    val offered = starters != null
    LaunchedEffect(offered) { if (offered) open() }
}

/** What an open column holds: popular cards to start with, one card at a time, or the pool's own cards. */
@Composable
private fun OpenColumnBody(
    pool: Tier,
    roomy: Boolean,
    starters: StarterTray?,
    panel: (@Composable (beside: Boolean) -> Unit)?,
    panelOwnsHead: Boolean,
    calls: TrayCalls,
    modifier: Modifier = Modifier,
) {
    val controller = calls.dragController
    when {
        starters != null -> StarterGrid(starters, roomy, calls, modifier)

        panel != null -> Box(modifier.scrollUnless(panelOwnsHead, rememberScrollState())) { panel(false) }

        else -> PoolColumnCards(
            pool = pool,
            roomy = roomy,
            slot = controller.hoverIndex.takeIf { controller.isDragging && controller.hoveredTierId == pool.id },
            dragController = controller,
            onMoveItem = calls.onMoveItem,
            onDeleteItem = calls.onDeleteItem,
            onDoubleTap = calls.onDoubleTap,
            modifier = modifier,
        )
    }
}

@Composable
private fun PoolColumnCards(
    pool: Tier,
    roomy: Boolean,
    slot: Int?,
    dragController: TierDragController,
    onMoveItem: (itemId: Long, toTierId: Long, toPosition: Int) -> Unit,
    onDeleteItem: (itemId: Long) -> Unit,
    onDoubleTap: (itemId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val gap = if (roomy) 10.dp else 8.dp
    val gridState = rememberLazyGridState()
    ScrollToAddedPoolCard { gridState.scrollToItem(it) }
    val entries = poolEntries(pool.items, slot, dragController.draggedPayload?.itemId)
    HoldPlaceWhileReordering(entries) {
        gridState.requestScrollToItem(gridState.firstVisibleItemIndex, gridState.firstVisibleItemScrollOffset)
    }
    ProvideTextCardRoom(pool.items, POOL_TILE_WIDTH, POOL_TILE_HEIGHT, gap) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(if (roomy) 4 else 3),
            modifier = modifier
                .fillMaxWidth()
                .testTag(TierDetailTestTags.POOL_ITEMS),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            items(entries, key = { it.key }) { entry ->
                Box(contentAlignment = Alignment.Center) {
                    when (entry) {
                        PoolEntry.Slot -> CardSlot(POOL_TILE_WIDTH, POOL_TILE_HEIGHT, dragController.draggedPayload)
                        is PoolEntry.Card -> DraggableTile(
                            item = entry.item,
                            sourceTierId = pool.id,
                            width = POOL_TILE_WIDTH,
                            height = POOL_TILE_HEIGHT,
                            dragController = dragController,
                            onMoveItem = onMoveItem,
                            onDeleteItem = onDeleteItem,
                            onPositioned = { bounds -> dragController.registerTileBounds(pool.id, entry.item.id, entry.index, bounds) },
                            onDoubleTap = onDoubleTap,
                            collapseWhileLifted = slot != null,
                            modifier = if (entry.index == 0) Modifier.tipAnchor(Tip.Place, beside = true) else Modifier,
                        )
                    }
                }
            }
        }
    }
}

/** The open column's head: the count and the way to fold it, the reader's line, the add field; or, while a card is lifted, the trash. */
private fun openColumnWidth(roomy: Boolean, indexBeside: Boolean, panelOwnsHead: Boolean): Dp = when {
    panelOwnsHead -> POOL_COLUMN_ONE_BY_ONE_WIDTH
    !roomy -> POOL_COLUMN_WIDTH
    indexBeside -> POOL_COLUMN_WIDE_WIDTH_BESIDE_INDEX
    else -> POOL_COLUMN_WIDE_WIDTH
}

private fun panelOwnsHead(panelShown: Boolean, roomy: Boolean): Boolean = panelShown && !roomy

/** A short window's panel fits itself to the height left and scrolls only past that. */
private fun Modifier.scrollUnless(fitsItself: Boolean, state: ScrollState): Modifier = if (fitsItself) this else verticalScroll(state)

/** The dashed ring a hovering card draws round the column it would drop into. */
@Composable
private fun Modifier.hoverOutline(hovered: Boolean): Modifier = if (hovered) {
    dashedBorder(width = 2.dp, color = MaterialTheme.colorScheme.primary, cornerRadius = POOL_CORNER)
} else {
    this
}

@Composable
private fun OpenColumnHead(
    count: Int,
    roomy: Boolean,
    readOnly: Boolean,
    lifting: Boolean,
    dragController: TierDragController,
    note: (@Composable () -> Unit)?,
    onFold: () -> Unit,
    onAddClick: (() -> Unit)?,
    onGenerateClick: () -> Unit,
    cardsLeft: Boolean = false,
    ask: String? = null,
) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
        if (lifting) {
            PoolHeadTrash(dragController = dragController, caption = stringResource(R.string.tier_detail_drop_unrank_column))
            return@Column
        }
        OpenHead(count = count, roomy = roomy, onFold = onFold, cardsLeft = cardsLeft, ask = ask)
        note?.let { line -> Box(Modifier.fillMaxWidth().padding(bottom = 6.dp)) { line() } }
        val onView = LocalPickedCard.current?.onView
        if (onView != null) {
            ViewPictureButton(onView, worded = true, modifier = Modifier.fillMaxWidth(), touch = 40.dp)
        } else if (!readOnly && onAddClick != null) {
            AddCardField(onAddClick = onAddClick, onGenerateClick = onGenerateClick, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun OpenHead(count: Int, roomy: Boolean, onFold: () -> Unit, cardsLeft: Boolean, ask: String?) {
    val foldDescription = pluralStringResource(R.plurals.tier_detail_ranked_pool_expanded_description, count, count)
    val picked = LocalPickedCard.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (picked != null) {
            PickedWords(picked.item, pickedHint(), Modifier.weight(1f))
        } else {
            AskOrCount(
            ask = ask,
            count = tapATierOr(
                if (cardsLeft) pluralStringResource(R.plurals.pool_cards_left, count, count) else stringResource(R.string.tier_detail_pool_count, count),
            ),
            style = if (roomy) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
            tallest = 40.dp,
            countLines = 1,
            modifier = Modifier.weight(1f),
        )
        }
        IconButton(
            onClick = onFold,
            modifier = Modifier
                .size(40.dp)
                .semantics { contentDescription = foldDescription }
                .testTag(TierDetailTestTags.POOL_TOGGLE),
        ) { PanelCloseIcon(22.dp, MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/**
 * Where a card is added, at the head of the pool it goes into: a field that
 * opens the add flow, and the AI studio at its end where it is offered.
 */
@Composable
internal fun AddCardField(onAddClick: () -> Unit, onGenerateClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .clickable(onClick = onAddClick)
            .tipAnchor(Tip.Add)
            .testTag(TierDetailTestTags.ADD_CHIP)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlusIcon(18.dp, MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.tier_detail_add_card),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (Features.GENERATION_OFFERED) {
            val description = stringResource(R.string.cd_ai_chip)
            IconButton(
                onClick = onGenerateClick,
                modifier = Modifier
                    .size(36.dp)
                    .semantics { contentDescription = description }
                    .testTag(TierDetailTestTags.GENERATE_CHIP),
            ) { AutoAwesomeIcon(18.dp, MaterialTheme.colorScheme.primary) }
        }
    }
}

@Composable
private fun FoldedStrip(
    count: Int,
    readOnly: Boolean,
    lifting: Boolean,
    dragController: TierDragController,
    onOpen: () -> Unit,
    onAddClick: (() -> Unit)?,
) {
    val returnCard = LocalReturnToPool.current
    val openDescription = if (returnCard == null) {
        pluralStringResource(R.plurals.tier_detail_ranked_pool_collapsed_description, count, count)
    } else {
        stringResource(R.string.tier_detail_move_sheet_pool_title)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (lifting) {
            PoolStripTrash(dragController = dragController)
        }
        IconButton(
            onClick = returnCard ?: onOpen,
            modifier = Modifier
                .semantics { contentDescription = openDescription }
                .testTag(TierDetailTestTags.POOL_TOGGLE),
        ) { PanelOpenIcon(22.dp, MaterialTheme.colorScheme.onSurfaceVariant) }
        if (count == 0) {
            val placed = if (TierYourLifeMedia.current.isDark) PlacedDark else PlacedLight
            CheckCircleIcon(22.dp, placed, MaterialTheme.colorScheme.surfaceContainer)
        }
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        val onView = LocalPickedCard.current?.onView
        if (onView != null) {
            ViewPictureButton(onView, worded = false)
        } else if (!readOnly && onAddClick != null) {
            val addDescription = stringResource(R.string.tier_detail_add_card)
            FilledTonalIconButton(
                onClick = onAddClick,
                modifier = Modifier
                    .size(40.dp)
                    .semantics { contentDescription = addDescription },
            ) { PlusIcon(20.dp, MaterialTheme.colorScheme.onSecondaryContainer) }
        }
    }
}

@Preview(widthDp = 320, heightDp = 400, showBackground = true)
@Composable
private fun PoolColumnPreview() = TierYourLifeTheme(false) {
    PoolColumn(
        pool = previewTierList.tiers.first { it.isPool },
        onAddClick = {},
        onGenerateClick = {},
        dragController = remember { TierDragController() },
        onMoveItem = { _, _, _ -> },
        onDeleteItem = {},
    )
}
