package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.artiuillab.tieryourlife.core.theme.ui.saying
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.common.tierRowColors
import com.artiuillab.tieryourlife.feature.tier.board.components.drag.TierDragController
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import kotlin.math.abs
import kotlin.math.roundToInt

internal val CompactTierHeight = 52.dp

/** The poster list and the pointer input on its band stay mounted under this layer. */
@Composable
internal fun TierReorderOverlay(tiers: List<Tier>, controller: TierDragController, viewportTop: Float) {
    val held = controller.draggedTierId ?: return
    val order = controller.visualTierOrder
    val index = order.indexOf(held)
    if (index < 0) return
    val byId = remember(tiers) { tiers.associateBy { it.id } }
    val slot = with(LocalDensity.current) { CompactTierHeight.roundToPx() }
    val finger = controller.tierPointerPositionInRoot.y - viewportTop
    val groupTop = finger - slot * (index + .5f) - controller.draggedTierOffsetYPx
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds().background(Color.Black.copy(alpha = .52f)).padding(horizontal = 12.dp)) {
        val viewport = constraints.maxHeight
        ScrollTierOrderAtEdge(controller, finger, viewport, slot, index, order.lastIndex)
        order.forEachIndexed { position, id ->
            val active = held == id
            val top = if (active) finger - slot / 2f else groupTop + position * slot
            if (top < viewport && top + slot > 0) {
                val tier = byId[id] ?: return@forEachIndexed
                key(id) {
                    CompactTier(
                        tier, active, position, order.lastIndex,
                        Modifier.offset { IntOffset(0, top.roundToInt()) }.zIndex(if (active) 1f else 0f),
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactTier(tier: Tier, active: Boolean, index: Int, last: Int, modifier: Modifier) {
    val colors = tierRowColors(tier.colorLight, tier.colorDark)
    val surface = MaterialTheme.colorScheme
    val top = if (index == 0) 12.dp else 0.dp
    val bottom = if (index == last) 12.dp else 0.dp
    val shape = RoundedCornerShape(top, top, bottom, bottom)
    Row(
        modifier.fillMaxWidth().height(CompactTierHeight).clip(shape)
            .background(if (active) surface.surfaceContainerHighest else surface.surfaceContainer)
            .border(if (active) 2.dp else .5.dp, if (active) colors.band else surface.outlineVariant, shape)
            .testTag("compact_tier_${tier.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(LocalTierRowDensity.current.bandWidth).fillMaxHeight().background(colors.band), contentAlignment = Alignment.Center) {
            Text(tier.label, color = colors.onBand, style = MaterialTheme.typography.titleLarge.saying(tier.label), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(pluralStringResource(R.plurals.tier_detail_collapsed_item_count, tier.items.size, tier.items.size), Modifier.padding(horizontal = 12.dp))
    }
}

/** Long tier lists can pass under the grip at the viewport edge once the user has actually moved. */
@Composable
private fun ScrollTierOrderAtEdge(controller: TierDragController, y: Float, height: Int, slot: Int, index: Int, last: Int) {
    val moved = abs(controller.tierPointerPositionInRoot.y - controller.tierPickupY) > slot / 4f
    val direction = when {
        !moved -> 0
        y in 0f..slot / 2f && index > 0 -> -1
        y in (height - slot / 2f)..height.toFloat() && index < last -> 1
        else -> 0
    }
    LaunchedEffect(direction) {
        if (direction == 0) return@LaunchedEffect
        var previous = withFrameNanos { it }
        while (controller.isDraggingTier) {
            val now = withFrameNanos { it }
            controller.shiftTierOrder(direction * slot * 4f * ((now - previous) / 1_000_000_000f))
            previous = now
        }
    }
}
