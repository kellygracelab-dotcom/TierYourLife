package com.artiuillab.tieryourlife.feature.tier.board.components.drag

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TextCardRoom
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardNote
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus

val TIER_LIST_ITEM_SPACING = 8.dp

data class DragPayload(
    val itemId: Long,
    val title: String,
    val imageUrl: String?,
    val sourceTierId: Long,
    val width: Dp,
    val height: Dp,
    /** A picture-less card is drawn lifted as it was in its row. */
    val textRoom: TextCardRoom = TextCardRoom(),
    val focus: CoverFocus? = null,
    /** Lifted, a card keeps its folded corner. */
    val note: CardNote? = null,
)

sealed interface DragTarget {
    data class Tier(val tierId: Long) : DragTarget
    data object Trash : DragTarget
}

/** A card let go over nothing, on its way back to where it was lifted from. */
data class ReturnTrip(val payload: DragPayload, val from: Offset, val to: Offset)

sealed interface DropOutcome {
    data class MoveTo(val itemId: Long, val toTierId: Long, val toPosition: Int) : DropOutcome
    data class Delete(val itemId: Long) : DropOutcome
}

sealed interface TierDropOutcome {
    data class Reorder(val orderedTierIds: List<Long>) : TierDropOutcome
    data class Delete(val tierId: Long) : TierDropOutcome
}

private data class ItemsRowInfo(
    val bounds: Rect? = null,
    val state: LazyListState? = null,
    val itemIds: List<Long> = emptyList(),
    /** Each card's place in [itemIds], kept until the row's cards change. */
    val positions: Map<Long, Int> = emptyMap(),
)

private data class TileRecord(val tierId: Long, val index: Int, val bounds: Rect)

// Keeps drag geometry outside composables and ignores bounds for stale item IDs.
@Stable
class TierDragController {
    var draggedPayload by mutableStateOf<DragPayload?>(null)
        private set
    var pointerPositionInRoot by mutableStateOf(Offset.Zero)
        private set
    var hoveredTarget by mutableStateOf<DragTarget?>(null)
        private set

    var draggedTierId by mutableStateOf<Long?>(null)
        private set
    var settlingTierId by mutableStateOf<Long?>(null)
        private set
    var tierPointerPositionInRoot by mutableStateOf(Offset.Zero)
        private set

    var draggedTierBandWidthPx by mutableFloatStateOf(0f)
        private set
    var visualTierOrder by mutableStateOf<List<Long>>(emptyList())
        private set
    var draggedTierOffsetYPx by mutableFloatStateOf(0f)
        private set
    internal var tierPickupY: Float = 0f
        private set
    private var tierSlotHeightPx: Float = 0f
    private var rankedTierIdsAtDragStart: List<Long> = emptyList()

    val isDragging: Boolean get() = draggedPayload != null || draggedTierId != null
    val isDraggingTier: Boolean get() = draggedTierId != null
    val isSettlingTier: Boolean get() = settlingTierId != null
    val hoveredTierId: Long? get() = (hoveredTarget as? DragTarget.Tier)?.tierId

    /** Where in the hovered row the card would land: the place its slot is drawn. */
    var hoverIndex by mutableStateOf<Int?>(null)
        private set

    /** Set while a card dropped over nothing springs back to its place. */
    var returning by mutableStateOf<ReturnTrip?>(null)
        private set

    /** The centre of the card where it was lifted, in the window. */
    private var home: Offset? = null
    val isHoveringTrash: Boolean get() = hoveredTarget is DragTarget.Trash

    private val rowBounds = mutableStateMapOf<DragTarget, Rect>()
    private var boardViewport = Rect.Zero
    private var halfGap = 0f
    private var edgeBand = 0f
    private var poolId: Long? = null

    internal fun registerBoardViewport(bounds: Rect, rowGap: Float, pool: Long?, autoscrollEdge: Float = 0f) {
        boardViewport = bounds
        halfGap = rowGap / 2f
        edgeBand = autoscrollEdge
        poolId = pool
    }

    private val itemsRowInfo = mutableStateMapOf<Long, ItemsRowInfo>()

    private val tileBounds = mutableStateMapOf<Long, TileRecord>()

    private val wrappedGrids = mutableMapOf<Long, WrappedDropGrid>()

    internal fun registerWrappedGrid(tierId: Long, grid: WrappedDropGrid) {
        wrappedGrids[tierId] = grid
    }

    internal fun unregisterWrappedGrid(tierId: Long) {
        wrappedGrids.remove(tierId)
    }

    private var rightToLeft: Boolean = false
    private var validTierIds: Set<Long> = emptySet()
    private var validItemIds: Set<Long> = emptySet()
    private var givenTierIds: Collection<Long>? = null
    private var givenItemIds: Collection<Long>? = null

    fun registerRowBounds(tierId: Long, bounds: Rect) {
        rowBounds[DragTarget.Tier(tierId)] = bounds
        // The list scrolls on its own near an edge: the rows move under a finger that does not.
        refreshHover()
    }

    fun unregisterRowBounds(tierId: Long) {
        rowBounds.remove(DragTarget.Tier(tierId))
    }

    fun registerTrashBounds(bounds: Rect) {
        rowBounds[DragTarget.Trash] = bounds
    }

    fun unregisterTrashBounds() {
        rowBounds.remove(DragTarget.Trash)
    }

    fun tierBounds(tierId: Long): Rect? = rowBounds[DragTarget.Tier(tierId)]

    fun registerItemsRowBounds(tierId: Long, bounds: Rect) {
        itemsRowInfo[tierId] = (itemsRowInfo[tierId] ?: ItemsRowInfo()).copy(bounds = bounds)
    }

    fun registerItemsRowMeta(tierId: Long, state: LazyListState, itemIds: List<Long>) {
        val row = itemsRowInfo[tierId] ?: ItemsRowInfo()
        if (row.state === state && row.itemIds == itemIds) return
        val positions = if (row.itemIds == itemIds) row.positions else itemIds.withIndex().associate { (at, id) -> id to at }
        itemsRowInfo[tierId] = row.copy(state = state, itemIds = itemIds, positions = positions)
    }

    fun unregisterItemsRow(tierId: Long) {
        itemsRowInfo.remove(tierId)
    }

    fun registerTileBounds(tierId: Long, itemId: Long, index: Int, bounds: Rect) {
        tileBounds[itemId] = TileRecord(tierId, index, bounds)
    }

    /** Where the cards outside [poolId] show, in the root. */
    fun placedCardBounds(poolId: Long): List<Rect> =
        tileBounds.values.filter { it.tierId != poolId && !it.bounds.isEmpty }.map { it.bounds }

    fun unregisterTileBounds(itemId: Long) {
        tileBounds.remove(itemId)
    }

    fun setValidTargets(
        tierIds: Collection<Long>,
        itemIds: Collection<Long>,
        rightToLeft: Boolean = false,
    ) {
        // The same collections again are the same board: their sets stand.
        if (tierIds !== givenTierIds) {
            validTierIds = tierIds.toSet()
            givenTierIds = tierIds
        }
        if (itemIds !== givenItemIds) {
            validItemIds = itemIds.toSet()
            givenItemIds = itemIds
        }
        this.rightToLeft = rightToLeft
    }

    fun beginDrag(payload: DragPayload, rootPosition: Offset, homeCentre: Offset? = null) {
        returning = null
        draggedPayload = payload
        pointerPositionInRoot = rootPosition
        home = homeCentre
        recomputeHover()
    }

    fun updateDrag(delta: Offset) {
        if (draggedPayload == null) return
        pointerPositionInRoot += delta
        recomputeHover()
    }

    fun endDrag(): DropOutcome? {
        val drop = computeDrop()
        if (drop == null) startReturn()
        clear()
        return drop
    }

    fun cancelDrag() {
        startReturn()
        clear()
    }

    fun finishReturn() {
        returning = null
    }

    private fun startReturn() {
        val payload = draggedPayload ?: return
        val to = home ?: return
        returning = ReturnTrip(payload, pointerPositionInRoot, to)
    }

    private fun clear() {
        draggedPayload = null
        hoveredTarget = null
        hoverIndex = null
        home = null
    }

    /** The cards moved under a finger that did not: a strip scrolled on its own. */
    fun refreshHover() {
        if (draggedPayload != null) recomputeHover()
    }

    private fun recomputeHover() {
        val position = pointerPositionInRoot
        hoveredTarget = if (rowBounds[DragTarget.Trash]?.contains(position) == true) {
            DragTarget.Trash
        } else {
            rowBounds.entries.firstOrNull { (target, rect) ->
                target is DragTarget.Tier && target.tierId in validTierIds && rect.contains(position)
            }?.key ?: tierBesideGap(position)
        }
        val payload = draggedPayload
        val tierId = hoveredTierId
        hoverIndex = if (payload != null && tierId != null) computeMove(payload, tierId)?.toPosition else null
    }

    /**
     * The space between two ranked rows belongs to the nearest row on that board. So does the board's
     * own margin over its first row and under its last, where a finger rests to scroll (CT-006): the
     * scroll that carried the card to the end leaves the finger there, past the last row.
     */
    private fun tierBesideGap(position: Offset): DragTarget.Tier? {
        if (!boardViewport.contains(position)) return null
        val rows = rowBounds.entries.filter { (target, rect) -> isRankedRow(target) && !rect.isEmpty && position.x in rect.left..rect.right }
        val gaps = rows.map { (target, rect) -> target to maxOf(rect.top - position.y, position.y - rect.bottom) }
        val closest = gaps.minOfOrNull { (_, gap) -> gap }
        val nearest = gaps.lastOrNull { (_, gap) -> gap == closest && gap <= halfGap }
        return (nearest?.first ?: edgeRow(rows, position)) as DragTarget.Tier?
    }

    private fun isRankedRow(target: DragTarget): Boolean = target is DragTarget.Tier && target.tierId != poolId && target.tierId in validTierIds

    private fun edgeRow(rows: List<Map.Entry<DragTarget, Rect>>, position: Offset): DragTarget? {
        val highest = rows.minByOrNull { it.value.top }
        val lowest = rows.maxByOrNull { it.value.bottom }
        return when {
            highest != null && position.y < highest.value.top && position.y <= boardViewport.top + edgeBand -> highest.key
            lowest != null && position.y > lowest.value.bottom && position.y >= boardViewport.bottom - edgeBand -> lowest.key
            else -> null
        }
    }

    fun beginTierDrag(tierId: Long, rankedTierIds: List<Long>, rootPosition: Offset, bandWidthPx: Float, slotHeightPx: Float) {
        if (settlingTierId != null) finishSettling()
        draggedTierId = tierId
        rankedTierIdsAtDragStart = rankedTierIds
        tierPointerPositionInRoot = rootPosition
        tierPickupY = rootPosition.y
        draggedTierBandWidthPx = bandWidthPx
        tierSlotHeightPx = slotHeightPx
        visualTierOrder = rankedTierIds
        draggedTierOffsetYPx = 0f
        recomputeTierHover()
    }

    fun updateTierDrag(delta: Offset) {
        if (!isDraggingTier) return
        tierPointerPositionInRoot += delta
        shiftTierOrder(delta.y)
        recomputeTierHover()
    }

    internal fun shiftTierOrder(distance: Float) {
        val tierId = draggedTierId ?: return
        draggedTierOffsetYPx += distance
        val halfSlot = tierSlotHeightPx / 2f
        var order = visualTierOrder
        var index = order.indexOf(tierId)
        while (draggedTierOffsetYPx > halfSlot && index >= 0 && index < order.size - 1) {
            order = order.toMutableList().apply { add(index, removeAt(index + 1)) }
            draggedTierOffsetYPx -= tierSlotHeightPx
            index += 1
        }
        while (draggedTierOffsetYPx < -halfSlot && index > 0) {
            order = order.toMutableList().apply { add(index, removeAt(index - 1)) }
            draggedTierOffsetYPx += tierSlotHeightPx
            index -= 1
        }
        visualTierOrder = order
    }

    fun endTierDrag(): TierDropOutcome? {
        val tierId = draggedTierId
        val drop = computeTierDrop()
        if (drop is TierDropOutcome.Delete) {
            clearTierDrag()
        } else {
            settleTierDrag(tierId)
        }
        return drop
    }

    fun cancelTierDrag() {
        clearTierDrag()
    }

    fun finishSettling() {
        settlingTierId = null
        visualTierOrder = emptyList()
        draggedTierOffsetYPx = 0f
    }

    private fun settleTierDrag(tierId: Long?) {
        settlingTierId = tierId
        draggedTierId = null
        hoveredTarget = null
        rankedTierIdsAtDragStart = emptyList()
        draggedTierBandWidthPx = 0f
        tierSlotHeightPx = 0f
    }

    private fun clearTierDrag() {
        draggedTierId = null
        settlingTierId = null
        hoveredTarget = null
        rankedTierIdsAtDragStart = emptyList()
        draggedTierBandWidthPx = 0f
        visualTierOrder = emptyList()
        draggedTierOffsetYPx = 0f
        tierSlotHeightPx = 0f
    }

    private fun recomputeTierHover() {
        val position = tierPointerPositionInRoot
        hoveredTarget = if (rowBounds[DragTarget.Trash]?.contains(position) == true) {
            DragTarget.Trash
        } else {
            null
        }
    }

    private fun computeTierDrop(): TierDropOutcome? {
        val tierId = draggedTierId ?: return null
        if (hoveredTarget is DragTarget.Trash) return TierDropOutcome.Delete(tierId)
        return if (visualTierOrder != rankedTierIdsAtDragStart) {
            TierDropOutcome.Reorder(visualTierOrder)
        } else {
            null
        }
    }

    private fun computeDrop(): DropOutcome? {
        val payload = draggedPayload ?: return null
        return when (val target = hoveredTarget) {
            is DragTarget.Trash -> DropOutcome.Delete(payload.itemId)
            is DragTarget.Tier -> computeMove(payload, target.tierId)
            null -> null
        }
    }

    private fun computeMove(payload: DragPayload, tierId: Long): DropOutcome.MoveTo? {
        val grid = wrappedGrids[tierId]
        val pool = itemsRowInfo[tierId]
        val index = if (grid != null) {
            grid.insertionIndex(pointerPositionInRoot, payload.itemId, rightToLeft)
        } else if (pool != null) {
            val bounds = pool.bounds
            val state = pool.state
            if (bounds == null || state == null) return null
            val fromStart = if (rightToLeft) {
                bounds.right - pointerPositionInRoot.x
            } else {
                pointerPositionInRoot.x - bounds.left
            }
            insertionIndexInRow(state, fromStart, pool.positions, lifted = pool.positions[payload.itemId])
        } else {
            val tiles = tileBounds.entries
                .filter { (itemId, record) -> record.tierId == tierId && itemId in validItemIds }
                .map { it.value }
            val excludedIndex = tileBounds[payload.itemId]?.takeIf { it.tierId == tierId }?.index
            insertionIndexInGrid(tiles, pointerPositionInRoot, excludedIndex, rightToLeft)
        }
        return DropOutcome.MoveTo(payload.itemId, tierId, index)
    }
}

/**
 * Goes by the cards' keys, so the row may draw a slot and the lifted card where
 * it likes; [positions] are the row's cards' places, [lifted] the carried card's
 * if it is from this row, and the answer counts the row without it. The
 * carried card's centre passes a card before the drawn slot at its far edge and
 * one after it at its near edge, so the slot moves as soon as a card's room is
 * reached and stays; with no slot drawn, by the cards' middles. The same as the web.
 */
private fun insertionIndexInRow(state: LazyListState, fromStart: Float, positions: Map<Long, Int>, lifted: Int?): Int {
    val info = state.layoutInfo
    // Only the cards in sight are looked up, by key, however long the row.
    val visible = info.visibleItemsInfo.mapNotNull { item ->
        val at = (item.key as? Long)?.let(positions::get)?.takeIf { it != lifted } ?: return@mapNotNull null
        (if (lifted != null && at > lifted) at - 1 else at) to item
    }
    if (visible.isEmpty()) return 0
    // Offsets start after the padding before the first card; the finger is measured from the row's edge.
    val x = fromStart + info.viewportStartOffset
    // A card's key is its id; anything else drawn in the row is the slot.
    val slot = info.visibleItemsInfo.firstOrNull { it.key !is Long }
    for ((at, item) in visible) {
        val passed = when {
            slot == null -> x >= item.offset + item.size / 2f
            item.offset < slot.offset -> x > item.offset + item.size
            else -> x > item.offset
        }
        if (!passed) return at
    }
    return visible.last().first + 1
}

private fun insertionIndexInGrid(
    tiles: List<TileRecord>,
    pointer: Offset,
    excludedFullIndex: Int?,
    rightToLeft: Boolean,
): Int {
    val visible = tiles.filter { it.index != excludedFullIndex }
    if (visible.isEmpty()) return 0

    val lines = visible.groupBy { it.bounds.top }.toSortedMap().values.toList()
    val line = lines.firstOrNull { line ->
        pointer.y < (line.minOf { it.bounds.top } + line.maxOf { it.bounds.bottom }) / 2f
    } ?: lines.last()
    // Below every card is the line only the slot holds: answering with the last
    // card line's column moves the slot up, a card drops into its place, and back.
    val belowEveryCard = pointer.y > lines.last().maxOf { it.bounds.bottom }
    val raw = if (belowEveryCard) visible.maxOf { it.index } + 1 else columnIndex(line, pointer.x, rightToLeft)
    return translate(raw, excludedFullIndex)
}

private fun columnIndex(line: List<TileRecord>, pointerX: Float, rightToLeft: Boolean): Int {
    val sorted = if (rightToLeft) {
        line.sortedByDescending { it.bounds.right }
    } else {
        line.sortedBy { it.bounds.left }
    }
    for (tile in sorted) {
        val midX = (tile.bounds.left + tile.bounds.right) / 2f
        val beforeThisTile = if (rightToLeft) pointerX > midX else pointerX < midX
        if (beforeThisTile) return tile.index
    }
    return sorted.last().index + 1
}

private fun translate(rawIndex: Int, excludedFullIndex: Int?): Int =
    if (excludedFullIndex != null && rawIndex > excludedFullIndex) rawIndex - 1 else rawIndex
