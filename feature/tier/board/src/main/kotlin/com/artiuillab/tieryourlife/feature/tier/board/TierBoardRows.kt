@file:OptIn(ExperimentalMaterial3Api::class)

package com.artiuillab.tieryourlife.feature.tier.board

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.CenteredContent
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.layout.systemBarsContentPadding
import com.artiuillab.tieryourlife.core.theme.tips.Tip
import com.artiuillab.tieryourlife.core.theme.tips.tipRest
import com.artiuillab.tieryourlife.feature.tier.board.components.drag.TierDragController
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.BoardFastScroll
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.LocalTierRowDensity
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.POOL_COLUMN_MARGIN
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.PoolColumn
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.PoolSheet
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.RankedList
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.RankedPoolSection
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TierReorderOverlay
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TierRow
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TierRowDensity
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.wordsFor
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListDisplayMode

/** How the window lays the board out, worked out once by the screen. */
internal class BoardLayout(
    val glanceable: Boolean,
    val short: Boolean,
    val poolBeside: Boolean,
    val docked: Boolean,
    val barMode: BoardBar?,
    val rowDensity: TierRowDensity,
    val tierRoom: Dp,
    val indexBeside: Boolean,
)

/** What a card or a band does on the board: the screen's callbacks, with the snackbar's words already in them. */
internal class BoardCalls(
    val moveOnBoard: (Long, Long, Int) -> Unit,
    val deleteAndAnnounce: (Long) -> Unit,
    val deleteTierAndAnnounce: (Long) -> Unit,
    val onPick: (Long) -> Unit,
    val onEditTier: (Long) -> Unit,
    val onGenerateClick: () -> Unit,
)

/** The rows, and the pool under them, beside them, or as the ranked list's own. */
@Composable
internal fun BoardRowsAndPool(
    modifier: Modifier,
    list: TierList,
    actions: TierDetailActions,
    layout: BoardLayout,
    calls: BoardCalls,
    tierListState: LazyListState,
    dragController: TierDragController,
    bounds: MutableState<Rect>,
    autoscrollEdgePx: Float,
    scrollReaderBar: Modifier,
    readOnly: Boolean,
    savedPoolEmpty: Boolean,
    footer: (@Composable () -> Unit)?,
    poolAccessories: (@Composable (folded: Boolean) -> Unit)?,
    poolNote: (@Composable (BoardBar) -> Unit)?,
    oneByOnePanel: (@Composable (Boolean) -> Unit)?,
) {
    val foot = footWithIgdb(list, footer, side = if (list.displayMode == TierListDisplayMode.FLAT_RANKED) 16.dp else 0.dp)
    val rows = BoardRows(list, actions, layout, calls, tierListState, dragController, bounds, autoscrollEdgePx, scrollReaderBar, readOnly, savedPoolEmpty, foot, poolAccessories, poolNote, oneByOnePanel)
    Row(modifier) {
        CenteredContent(max = ContentWidth.Board, modifier = Modifier.weight(1f)) {
            if (list.displayMode == TierListDisplayMode.FLAT_RANKED) RankedBoard(rows) else TierRowsBoard(rows)
        }
        if (rows.pool != null && layout.poolBeside && list.displayMode != TierListDisplayMode.FLAT_RANKED) PoolBeside(rows)
    }
}

/** Everything the rows and the pool are drawn from, passed on as one. */
@Suppress("LongParameterList")
internal class BoardRows(
    val list: TierList,
    val actions: TierDetailActions,
    val layout: BoardLayout,
    val calls: BoardCalls,
    val tierListState: LazyListState,
    val dragController: TierDragController,
    val bounds: MutableState<Rect>,
    val autoscrollEdgePx: Float,
    val scrollReaderBar: Modifier,
    val readOnly: Boolean,
    val savedPoolEmpty: Boolean,
    val footer: (@Composable () -> Unit)?,
    val poolAccessories: (@Composable (folded: Boolean) -> Unit)?,
    val poolNote: (@Composable (BoardBar) -> Unit)?,
    val oneByOnePanel: (@Composable (Boolean) -> Unit)?,
) {
    val rankedTiers = list.tiers.filterNot { it.isPool }
    val pool = list.tiers.firstOrNull { it.isPool }
    val canAddCards = !readOnly || actions.readerTierEditable

    /** Only one's own list, which can be added to, asks for its first cards. */
    val trayAsk = actions.trayAsk.takeIf { !readOnly && actions.onAddClick != null }
}

/** A ranked list: the one column, and its pool under it. */
@Composable
private fun ColumnScope.RankedBoard(rows: BoardRows) {
    val actions = rows.actions
    val rankedTiers = rows.rankedTiers
    val pool = rows.pool
    val glanceable = rows.layout.glanceable
    val tierRoom = rows.layout.tierRoom
    val onPick = rows.calls.onPick
    val onGenerateClick = rows.calls.onGenerateClick
    val onAddClick = actions.onAddClick
    val canAddCards = rows.canAddCards
    val tierListState = rows.tierListState
    val scrollReaderBar = rows.scrollReaderBar
    val readOnly = rows.readOnly
    val footer = rows.footer
    RankedList(
        rankedTiers = rankedTiers,
        listState = tierListState,
        onSelect = { itemId -> onPick(itemId) },
        modifier = Modifier.weight(1f).then(scrollReaderBar),
        footer = footer,
    )

    if (pool != null && !glanceable) {

        ReaderPoolViewport(tierRoom) {
            RankedPoolSection(
                pool = pool,
                openAtStart = actions.openPoolAtStart,
                onAddClick = onAddClick,
                onGenerateClick = onGenerateClick,
                onSelect = { itemId -> onPick(itemId) },
                readOnly = readOnly,
                canAddCards = canAddCards,
            )
        }
    }
}

/** The tiers, each a row; dropped cards and moved bands keep their place in view. */
@Composable
private fun ColumnScope.TierRowsBoard(rows: BoardRows) {
    val density = LocalDensity.current
    val list = rows.list
    val rankedTiers = rows.rankedTiers
    val pool = rows.pool
    val glanceable = rows.layout.glanceable
    val poolBeside = rows.layout.poolBeside
    val rowDensity = rows.layout.rowDensity
    val tierListState = rows.tierListState
    val dragController = rows.dragController
    val bounds = rows.bounds
    val autoscrollEdgePx = rows.autoscrollEdgePx
    val scrollReaderBar = rows.scrollReaderBar
    val footer = rows.footer
    val padding = rowsPadding(poolUnder = pool != null && !poolBeside && !glanceable)
    val tierIds = remember(rankedTiers) { rankedTiers.map { it.id } }
    var landing by remember(list.id) { mutableStateOf<CardLanding?>(null) }
    landing?.takeIf { it.before != rankedTiers }?.let { drop ->
        val index = rankedTiers.indexOfFirst { it.id == drop.tierId }
        SideEffect {
            if (index >= 0 && rankedTiers[index].items.any { it.id == drop.itemId } && !dragController.isDragging) {
                tierListState.requestScrollToItem(index, -drop.rowOffset)
            }
            landing = null
        }
    }
    var movedTier by remember(list.id) { mutableStateOf<Pair<Long, Int>?>(null) }
    LaunchedEffect(tierIds) {
        movedTier?.let { (id, index) ->
            if (tierIds.getOrNull(index) == id) tierListState.scrollToItem(index)
            movedTier = null
        }
    }
    Box(Modifier.weight(1f).fillMaxWidth()) {
        LazyColumn(
            state = tierListState,
            modifier = Modifier.fillMaxSize().then(scrollReaderBar).testTag(TierDetailTestTags.TIER_LIST)
                .onGloballyPositioned { coordinates ->
                    bounds.value = coordinates.boundsInRoot()
                    dragController.registerBoardViewport(bounds.value, with(density) { rowDensity.rowGap.toPx() }, pool?.id, autoscrollEdgePx)
                },
            contentPadding = padding,
            verticalArrangement = Arrangement.spacedBy(LocalTierRowDensity.current.rowGap),
        ) {
            itemsIndexed(rankedTiers, key = { _, tier -> tier.id }) { index, tier ->
                TierRowOf(rows, tier, index, tierIds, onLanding = { landing = it }, onMovedTier = { movedTier = it })
            }
            if (footer != null) item { footer() }
        }
        RowsOverlay(rows, padding)
        PlayTipRest(rows, Modifier.matchParentSize())
    }
    if (pool != null && !poolBeside && !glanceable) DockedPool(rows, pool)
}

/** With the pool beside the rows, Play's tip stands at their foot; under them, the pool's own sheet holds it up. */
@Composable
private fun PlayTipRest(rows: BoardRows, modifier: Modifier) {
    val pool = rows.pool?.takeIf { rows.layout.poolBeside } ?: return
    val dragController = rows.dragController
    val placedCards = remember(dragController, pool.id) { { dragController.placedCardBounds(pool.id) } }
    Box(modifier.navigationBarsPadding().tipRest(Tip.Play, inside = true, cards = placedCards))
}

/** Clear of the system bars, unless a pool under the rows already is. */
@Composable
private fun rowsPadding(poolUnder: Boolean): PaddingValues = if (poolUnder) {
    PaddingValues(horizontal = 12.dp, vertical = 4.dp)
} else {
    systemBarsContentPadding(start = 12.dp, top = 4.dp, end = 12.dp, bottom = 4.dp)
}

/** One band and its cards; a card dropped into another band, or the band moved, is said back to keep it in view. */
@Composable
private fun LazyItemScope.TierRowOf(
    rows: BoardRows,
    tier: Tier,
    index: Int,
    tierIds: List<Long>,
    onLanding: (CardLanding?) -> Unit,
    onMovedTier: (Pair<Long, Int>) -> Unit,
) {
    val list = rows.list
    val rankedTiers = rows.rankedTiers
    val pool = rows.pool
    val tierListState = rows.tierListState
    val dragController = rows.dragController
    val moveOnBoard = rows.calls.moveOnBoard
    val deleteAndAnnounce = rows.calls.deleteAndAnnounce
    val deleteTierAndAnnounce = rows.calls.deleteTierAndAnnounce
    val onPick = rows.calls.onPick
    val onEditTier = rows.calls.onEditTier
    val onReorderTiers = rows.actions.onReorderTiers
    TierRow(
        tier = tier,
        modifier = Modifier.animateItem(),
        displayMode = list.displayMode,
        dragController = dragController,
        rankedTierIds = tierIds,
        onMoveItem = { id, target, at ->
            if (target != tier.id && target != pool?.id) {
                // The first drop on a Community board changes its controls too.
                // Anchor against the layout that actually contains the moved card.
                onLanding(
                    tierListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == target }?.let { row ->
                    CardLanding(id, target, row.offset, rankedTiers)
                },
                )
            }
            moveOnBoard(id, target, at)
        },
        onDeleteItem = deleteAndAnnounce,
        onReorderTiers = { order ->
            onMovedTier(tier.id to order.indexOf(tier.id))
            onReorderTiers(order)
        },
        onDeleteTier = deleteTierAndAnnounce,
        onDoubleTap = { itemId -> onPick(itemId) },
        onEditTier = onEditTier,
        poolHasCards = pool?.items?.isNotEmpty() == true,
        listState = tierListState,
        itemIndex = index,
    )
}

/** Over the rows: the band being moved, or the fast scroll while nothing is lifted. */
@Composable
private fun RowsOverlay(rows: BoardRows, padding: PaddingValues) {
    val list = rows.list
    val rankedTiers = rows.rankedTiers
    val glanceable = rows.layout.glanceable
    val tierListState = rows.tierListState
    val dragController = rows.dragController
    val bounds = rows.bounds
    if (dragController.isDraggingTier) {
        TierReorderOverlay(rankedTiers, dragController, bounds.value.top)
    } else if (!dragController.isDragging && !glanceable) {
        BoardFastScroll(tierListState, rankedTiers, list.displayMode, padding)
    }
}

/** The pool under the rows: the phone's strip, or docked on a tablet held upright. */
@Composable
private fun DockedPool(rows: BoardRows, pool: Tier) {
    val actions = rows.actions
    val rankedTiers = rows.rankedTiers
    val docked = rows.layout.docked
    val tierRoom = rows.layout.tierRoom
    val moveOnBoard = rows.calls.moveOnBoard
    val deleteAndAnnounce = rows.calls.deleteAndAnnounce
    val onPick = rows.calls.onPick
    val onGenerateClick = rows.calls.onGenerateClick
    val onAddClick = rows.actions.onAddClick
    val canAddCards = rows.canAddCards
    val dragController = rows.dragController
    val readOnly = rows.readOnly
    val savedPoolEmpty = rows.savedPoolEmpty
    val poolAccessories = rows.poolAccessories
    val poolNote = rows.poolNote
    val oneByOnePanel = rows.oneByOnePanel
    ReaderPoolViewport(tierRoom) {
        PoolSheet(
            pool = pool,
            openAtStart = actions.openPoolAtStart,
            onAddClick = onAddClick,
            onGenerateClick = onGenerateClick,
            dragController = dragController,
            onMoveItem = moveOnBoard,
            onDeleteItem = deleteAndAnnounce,
            onDoubleTap = { itemId -> onPick(itemId) },
            readOnly = readOnly,
            canAddCards = canAddCards,
            accessories = poolAccessories.takeUnless { docked },
            docked = docked,
            note = poolNote?.takeIf { docked }?.let { note -> { note(BoardBar.Docked) } },
            side = actions.poolSide,
            countWhenEmpty = actions.emptyPoolCounted,
            savedPoolEmpty = savedPoolEmpty,
            oneByOnePanel = oneByOnePanel,
            countsCardsLeft = actions.poolCountsCardsLeft,
            anyPlaced = rankedTiers.any { it.items.isNotEmpty() },
            placedTray = actions.placedTray,
            starters = actions.starters,
            ask = rows.trayAsk.wordsFor(rows.list.tiers),
        )
    }
}

/** The pool in a column of its own beside the rows. */
@Composable
private fun PoolBeside(rows: BoardRows) {
    val pool = rows.pool ?: return
    val actions = rows.actions
    val short = rows.layout.short
    val barMode = rows.layout.barMode
    val indexBeside = rows.layout.indexBeside
    val moveOnBoard = rows.calls.moveOnBoard
    val deleteAndAnnounce = rows.calls.deleteAndAnnounce
    val onPick = rows.calls.onPick
    val onGenerateClick = rows.calls.onGenerateClick
    val onAddClick = actions.onAddClick
    val canAddCards = rows.canAddCards
    val dragController = rows.dragController
    val readOnly = rows.readOnly
    val poolNote = rows.poolNote
    val oneByOnePanel = rows.oneByOnePanel
    PoolColumn(
        pool = pool,
        openAtStart = actions.openPoolAtStart,
        onAddClick = onAddClick,
        onGenerateClick = onGenerateClick,
        dragController = dragController,
        onMoveItem = moveOnBoard,
        onDeleteItem = deleteAndAnnounce,
        onDoubleTap = { itemId -> onPick(itemId) },
        readOnly = readOnly,
        canAddCards = canAddCards,
        roomy = !short,
        indexBeside = indexBeside,
        note = poolNote?.let { note -> { note(barMode ?: BoardBar.Beside) } },
        side = actions.poolSide,
        oneByOnePanel = oneByOnePanel,
        starters = actions.starters,
        ask = rows.trayAsk.wordsFor(rows.list.tiers),
        modifier = Modifier
            .navigationBarsPadding()
            .padding(POOL_COLUMN_MARGIN),
    )
}

/** An enlarged pool can scroll while leaving at least one poster visible on a small phone. */
@Composable
internal fun ReaderPoolViewport(tierRoom: Dp, content: @Composable () -> Unit) {
    if (tierRoom == 0.dp) {
        content()
        return
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val poolHeight = (maxHeight - tierRoom).coerceAtLeast(maxHeight / 2)
        Box(Modifier.heightIn(max = poolHeight).verticalScroll(rememberScrollState())) { content() }
    }
}

internal data class CardLanding(val itemId: Long, val tierId: Long, val rowOffset: Int, val before: List<Tier>)

/** Brings [focusTierId]'s row into view the first time the board has it, and never again: after that the person scrolls. */
@Composable
internal fun ScrollToTierOnce(state: LazyListState, tiers: List<Tier>, focusTierId: Long?) {
    var done by rememberSaveable(focusTierId) { mutableStateOf(focusTierId == null) }
    val index = tiers.indexOfFirst { it.id == focusTierId }
    LaunchedEffect(index, done) {
        if (!done && index >= 0) {
            state.scrollToItem(index)
            done = true
        }
    }
}

/** A tick under the finger each time a lifted card crosses into another row; the lift itself already had one. */
@Composable
internal fun RowChangeTick(dragController: TierDragController) {
    val haptic = LocalHapticFeedback.current
    val last = remember { arrayOfNulls<Long>(1) }
    val hovered = dragController.hoveredTierId
    val lifted = dragController.draggedPayload != null
    LaunchedEffect(hovered, lifted) {
        val before = last[0]
        val crossed = before != null && before != hovered
        if (lifted && hovered != null && crossed) {
            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
        last[0] = if (lifted) hovered else null
    }
}
