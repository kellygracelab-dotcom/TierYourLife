package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.ui.ChevronDownIcon
import com.artiuillab.tieryourlife.core.theme.ui.ExpandLessIcon
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListDisplayMode
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val GripHeight = 48.dp
private val EdgeInset = 28.dp
private const val HIDE_AFTER_MS = 1400L

@Composable
internal fun BoardFastScroll(
    state: LazyListState,
    tiers: List<Tier>,
    mode: TierListDisplayMode,
    padding: PaddingValues,
) {
    val density = LocalDensity.current
    val row = LocalTierRowDensity.current
    val direction = LocalLayoutDirection.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = constraints.maxWidth - with(density) {
            padding.calculateLeftPadding(direction).roundToPx() + padding.calculateRightPadding(direction).roundToPx() +
                row.bandWidth.roundToPx() + 2 * row.padding.roundToPx()
        }
        val map = remember(tiers, mode, width, density, row) {
            with(density) {
                val grid = CellGrid.of(this, row.tileWidth, row.tileHeight, row.gap)
                val inset = row.padding.roundToPx()
                val lines = tiers.map { if (mode == TierListDisplayMode.WRAP) grid.lines(it.items.size, width).coerceAtLeast(1) else 1 }
                val heights = lines.map { grid.cellHeight + (it - 1) * grid.pitch + 2 * inset }
                TierScrollMap(lines, heights, inset, grid.pitch, row.rowGap.roundToPx())
            }
        }
        val viewport = constraints.maxHeight
        if (map.height <= 2 * viewport || viewport <= 0) return@BoxWithConstraints
        val verticalPadding by remember(state) { derivedStateOf { state.layoutInfo.beforeContentPadding + state.layoutInfo.afterContentPadding } }
        val distance = map.height + verticalPadding - viewport
        val travel = viewport - with(density) { GripHeight.roundToPx() }
        if (travel <= 0) return@BoxWithConstraints
        FastScrollTrack(state, tiers, map, viewport, distance, travel)
    }
}

@Composable
private fun FastScrollTrack(state: LazyListState, tiers: List<Tier>, map: TierScrollMap, viewport: Int, distance: Int, travel: Int) {

    var held by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    var gripPosition by remember { mutableFloatStateOf(0f) }
    val scrolling = state.isScrollInProgress
    LaunchedEffect(state) {
        state.interactionSource.interactions.collect { if (it is DragInteraction.Start) visible = true }
    }
    LaunchedEffect(visible, held, scrolling) {
        if (visible && !held && !scrolling) {
            delay(HIDE_AFTER_MS)
            visible = false
        }
    }
    val fraction by remember(state, map, distance) {
        derivedStateOf {
            if (held) {
                gripPosition
            } else {
                val offset = map.offset(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset)
                (offset.toFloat() / distance).coerceIn(0f, 1f)
            }
        }
    }
    val location by remember(state, map, distance, viewport, travel) {
        derivedStateOf {
            val gripCenter = fraction * travel + (viewport - travel) / 2f
            val pixel = (fraction * distance + gripCenter - state.layoutInfo.beforeContentPadding).roundToInt().coerceIn(0, map.height - 1)
            val tier = map.tierAt(pixel)
            tier to map.lineAt(tier, pixel)
        }
    }
    // The bar says where the grip is while a finger holds it; an ordinary scroll leaves the title there.
    // Only a board with no bar to say it in keeps the label beside the grip.
    val spot = LocalBoardScrollSpot.current
    if (spot != null) {
        val now = if (visible && held) location.let { (tier, line) -> BoardScrollSpot(tiers[tier], line, map.linesIn(tier)) } else null
        SideEffect { spot.value = now }
        DisposableEffect(spot) { onDispose { spot.value = null } }
    }
    AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
        val (tier, line) = location
        val caption = stringResource(R.string.board_scroll_row, tiers[tier].label, line, map.linesIn(tier))
        fun seek(value: Float) {
            gripPosition = value.coerceIn(0f, 1f)
            val target = (gripPosition * distance).roundToInt()
            val index = map.tierAt(target)
            state.requestScrollToItem(index, map.within(index, target))
        }
        Box(Modifier.fillMaxSize().padding(horizontal = EdgeInset)) {
            Box(
                Modifier.align(AbsoluteAlignment.TopRight).width(48.dp).fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                Spacer(Modifier.width(2.dp).fillMaxHeight().background(Color.Gray.copy(alpha = .55f)))
            }
            Box(
                Modifier.align(AbsoluteAlignment.TopRight).fillMaxWidth().offset { IntOffset(0, (fraction * travel).roundToInt()) },
                contentAlignment = AbsoluteAlignment.CenterRight,
            ) {
                if (spot == null) {
                    Text(
                        text = caption,
                        modifier = Modifier.absolutePadding(right = 48.dp).background(MaterialTheme.colorScheme.inverseSurface, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp).testTag("board_scroll_label"),
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    Modifier.size(48.dp, GripHeight).testTag("board_scroll_thumb")
                        .semantics {
                            contentDescription = caption
                            progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                            setProgress {
                                seek(it)
                                true
                            }
                        }
                        .draggable(
                            state = rememberDraggableState { delta -> seek(gripPosition + delta / travel) },
                            orientation = Orientation.Vertical,
                            startDragImmediately = true,
                            onDragStarted = {
                                gripPosition = fraction
                                held = true
                            },
                            onDragStopped = { held = false },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        Modifier.background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp)).padding(vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ExpandLessIcon(20.dp, MaterialTheme.colorScheme.onPrimaryContainer)
                        ChevronDownIcon(20.dp, MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
        }
    }
}
