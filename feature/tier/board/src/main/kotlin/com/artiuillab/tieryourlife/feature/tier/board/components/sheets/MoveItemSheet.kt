package com.artiuillab.tieryourlife.feature.tier.board.components.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.color.TierYourLifeMedia
import com.artiuillab.tieryourlife.core.theme.layout.AdaptiveSheet
import com.artiuillab.tieryourlife.core.theme.layout.currentWindowShape
import com.artiuillab.tieryourlife.core.theme.layout.isShortWindow
import com.artiuillab.tieryourlife.core.theme.ui.DeleteOutlineIcon
import com.artiuillab.tieryourlife.core.theme.ui.OpenInFullIcon
import com.artiuillab.tieryourlife.core.theme.ui.PencilIcon
import com.artiuillab.tieryourlife.core.theme.ui.SectionLabel
import com.artiuillab.tieryourlife.core.theme.ui.SouthIcon
import com.artiuillab.tieryourlife.core.theme.ui.TuneIcon
import com.artiuillab.tieryourlife.core.theme.ui.saying
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.common.forLetterOnButton
import com.artiuillab.tieryourlife.feature.tier.board.common.tierRowColors
import com.artiuillab.tieryourlife.feature.tier.board.components.LargePicture
import com.artiuillab.tieryourlife.feature.tier.board.components.previewTierList
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.spokenName
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem

private val RemoveIconLight = Color(0xFF8C1D18)
private val RemoveIconDark = Color(0xFFF9DEDC)
private val RemoveTitleLight = Color(0xFFB3261E)
private val RemoveTitleDark = Color(0xFFFFB4AB)

@Composable
fun MoveItemSheet(
    item: TierItem,
    currentTierId: Long,
    rankedTiers: List<Tier>,
    pool: Tier?,
    onMoveToTier: (tierId: Long, toPosition: Int) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
    onAdjustPicture: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    onViewPicture: () -> Unit = {},
) {
    AdaptiveSheet(
        onDismiss = onDismiss,
        width = if (pictureBeside && item.imageUrl != null) WIDTH_BESIDE_PICTURE else DETAILS_WIDTH,
        // As tall as what it holds: a lower limit cut its head and its foot off on a tablet.
        maxHeight = Dp.Infinity,
    ) {
        MoveItemSheetContent(
            item = item,
            currentTierId = currentTierId,
            rankedTiers = rankedTiers,
            pool = pool,
            onMoveToTier = onMoveToTier,
            onRemove = onRemove,
            onAdjustPicture = onAdjustPicture,
            onRename = onRename,
            onViewPicture = onViewPicture,
        )
    }
}

/** A phone held sideways has no height to put the picture over the tiers. */
private val pictureBeside: Boolean
    @Composable get() = isShortWindow && currentWindowShape.hasRail

/**
 * A card's details (Designer, 25.12): its whole picture, which opens on the whole screen, then its name and the tiers
 * as buttons, one tap each and always in sight, then the quieter actions. Short of height, the picture gives way
 * first, then the actions scroll, and the tiers only when nothing else is left to give.
 */
@Composable
fun MoveItemSheetContent(
    item: TierItem,
    currentTierId: Long,
    rankedTiers: List<Tier>,
    pool: Tier?,
    onMoveToTier: (tierId: Long, toPosition: Int) -> Unit,
    onRemove: () -> Unit,
    onAdjustPicture: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    onViewPicture: () -> Unit = {},
) {
    var aboutVisible by rememberSaveable(item.id) { mutableStateOf(false) }
    if (aboutVisible && item.hasAboutThePicture()) {
        BackHandler { aboutVisible = false }
        AboutThePicture(item, onDismiss = { aboutVisible = false })
        return
    }
    val beside = pictureBeside
    val actions = cardActions(item, pool?.takeIf { it.id != currentTierId }, onMoveToTier, onRemove, onAdjustPicture, onRename)
    val parts: @Composable (Dp?, Dp) -> Unit = { picture, width ->
        DetailsColumn(
            picture = picture,
            pictureOf = { DetailsPicture(item, onViewPicture, Modifier.fillMaxSize().padding(horizontal = SIDE)) },
            head = { DetailsHead(item, onAbout = { aboutVisible = true }) },
            tiers = { TierButtons(rankedTiers, currentTierId, width - SIDE * 2, onMoveToTier) },
            actions = { CardActions(actions, columns = if (beside) 2 else 1) },
        )
    }
    BoxWithConstraints(Modifier.testTag(TierDetailTestTags.MOVE_SHEET).padding(bottom = 8.dp)) {
        val width = maxWidth
        when {
            item.imageUrl == null -> Box(Modifier.padding(top = if (currentWindowShape.hasRail) SIDE else 0.dp)) { parts(null, width) }

            beside -> Row(Modifier.padding(top = SIDE, bottom = SIDE - 8.dp), verticalAlignment = Alignment.CenterVertically) {
                val side = minOf(PICTURE_BESIDE, width * BESIDE_SHARE)
                DetailsPicture(item, onViewPicture, Modifier.padding(start = SIDE).width(side).height(PICTURE_BESIDE))
                Box(Modifier.weight(1f)) { parts(null, width - side - SIDE) }
            }

            else -> Box(Modifier.padding(top = if (currentWindowShape.hasRail) SIDE else 0.dp)) {
                parts(if (currentWindowShape.hasRail) PICTURE_ON_A_TABLET else PICTURE_ON_A_PHONE, width)
            }
        }
    }
}

/** The whole picture on a quiet ground, a button as a whole, called by the card's name; the round mark says it opens larger. */
@Composable
private fun DetailsPicture(item: TierItem, onView: () -> Unit, modifier: Modifier) {
    val view = stringResource(R.string.view_picture)
    val name = item.spokenName()
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(onClickLabel = view, role = Role.Button, onClick = onView)
            .semantics(mergeDescendants = true) { contentDescription = name }
            .testTag(TierDetailTestTags.MOVE_SHEET_PICTURE),
    ) {
        LargePicture(item, Modifier.fillMaxSize()) {
            Box(
                Modifier.align(Alignment.BottomEnd).padding(8.dp).size(40.dp).background(MARK_GROUND, CircleShape),
                contentAlignment = Alignment.Center,
            ) { OpenInFullIcon(18.dp, Color.White) }
        }
    }
}

@Composable
private fun DetailsHead(item: TierItem, onAbout: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = SIDE, end = SIDE, top = 4.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = item.title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge.saying(item.title),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (item.hasAboutThePicture()) {
                TextButton(
                    onClick = onAbout,
                    modifier = Modifier.testTag(TierDetailTestTags.MOVE_SHEET_ABOUT_PICTURE),
                ) { Text(stringResource(R.string.tier_detail_about_picture), maxLines = 1) }
            }
        }
        SectionLabel(text = stringResource(R.string.tier_detail_move_sheet_subtitle), modifier = Modifier.padding(top = 2.dp, bottom = 4.dp))
    }
}

/** The tiers in rows of equal buttons, as many in a row as their longest name allows. */
@Composable
private fun TierButtons(tiers: List<Tier>, currentTierId: Long, room: Dp, onMoveToTier: (tierId: Long, toPosition: Int) -> Unit) {
    val style = MaterialTheme.typography.titleMedium
    val columns = tierColumns(tiers.size, widestLabel(tiers, style), room)
    // The ring of the card's own tier stands off its button, so the rows keep room for it at every edge.
    Column(Modifier.padding(horizontal = SIDE, vertical = RING_OUT), verticalArrangement = Arrangement.spacedBy(BUTTON_GAP)) {
        tiers.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(BUTTON_GAP)) {
                row.forEach { tier ->
                    val isCurrent = tier.id == currentTierId
                    MoveSheetTierButton(tier, isCurrent, style, Modifier.weight(1f)) { if (!isCurrent) onMoveToTier(tier.id, tier.items.size) }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun widestLabel(tiers: List<Tier>, style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    return with(LocalDensity.current) { tiers.maxOfOrNull { measurer.measure(it.label, style, maxLines = 1).size.width.toDp() } ?: 0.dp }
}

/** Rows as even as they can be, and never one long name to a row while two would stand, the rest of it cut. */
internal fun tierColumns(count: Int, widest: Dp, room: Dp): Int {
    if (count <= 1) return 1
    val button = maxOf(widest + BUTTON_PADDING * 2, 48.dp)
    val most = ((room + BUTTON_GAP) / (button + BUTTON_GAP)).toInt().coerceIn(2, count)
    val rows = (count + most - 1) / most
    return (count + rows - 1) / rows
}

/** A tier as a button in its colour, a thumb high; the card's own is ringed and does nothing. */
@Composable
private fun MoveSheetTierButton(tier: Tier, isCurrent: Boolean, style: TextStyle, modifier: Modifier, onClick: () -> Unit) {
    val colors = tierRowColors(tier.colorLight, tier.colorDark).forLetterOnButton()
    val current = stringResource(R.string.tier_detail_move_sheet_current_tier)
    val ring = MaterialTheme.colorScheme.primary
    // The tier's own words have no room on the button, but a screen reader still says them.
    val spoken = listOfNotNull(tier.label, tier.caption?.takeIf(String::isNotBlank), current.takeIf { isCurrent }).joinToString(", ")
    Box(
        modifier
            .standingRing(isCurrent, ring)
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(BUTTON_CORNER))
            .background(colors.band)
            .clickable(enabled = !isCurrent, onClick = onClick)
            .semantics {
                role = Role.Button
                selected = isCurrent
                contentDescription = spoken
            }
            .testTag(TierDetailTestTags.moveSheetTierOption(tier.id))
            .padding(horizontal = BUTTON_PADDING),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = tier.label, style = style.saying(tier.label), color = colors.onBand, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private class CardAction(val tag: String, val title: String, val color: Color, val onClick: () -> Unit, val icon: @Composable () -> Unit)

/** What else can be done with the card, the one that takes it away last. */
@Composable
private fun cardActions(
    item: TierItem,
    backToPool: Tier?,
    onMoveToTier: (tierId: Long, toPosition: Int) -> Unit,
    onRemove: () -> Unit,
    onAdjustPicture: (() -> Unit)?,
    onRename: (() -> Unit)?,
): List<CardAction> {
    val plain = MaterialTheme.colorScheme.onSurface
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val isDark = TierYourLifeMedia.current.isDark
    val toPool = stringResource(R.string.tier_detail_move_sheet_pool_title)
    val rename = stringResource(R.string.tier_detail_move_sheet_rename_title)
    val adjust = stringResource(R.string.tier_detail_move_sheet_adjust_title)
    val remove = stringResource(R.string.tier_detail_move_sheet_remove_title)
    return buildList {
        backToPool?.let { pool ->
            add(CardAction(TierDetailTestTags.MOVE_SHEET_POOL, toPool, plain, { onMoveToTier(pool.id, pool.items.size) }) { SouthIcon(ICON, quiet) })
        }
        onRename?.let { add(CardAction(TierDetailTestTags.MOVE_SHEET_RENAME, rename, plain, it) { PencilIcon(ICON, quiet) }) }
        onAdjustPicture?.takeIf { item.imageUrl != null }?.let {
            add(CardAction(TierDetailTestTags.MOVE_SHEET_ADJUST, adjust, plain, it) { TuneIcon(ICON, quiet) })
        }
        add(
            CardAction(TierDetailTestTags.MOVE_SHEET_REMOVE, remove, if (isDark) RemoveTitleDark else RemoveTitleLight, onRemove) {
                DeleteOutlineIcon(ICON, if (isDark) RemoveIconDark else RemoveIconLight)
            },
        )
    }
}

@Composable
private fun CardActions(actions: List<CardAction>, columns: Int) {
    Column {
        HorizontalDivider(Modifier.padding(horizontal = SIDE, vertical = 4.dp))
        actions.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(horizontal = if (columns > 1) SIDE / 2 else 0.dp), verticalAlignment = Alignment.CenterVertically) {
                row.forEach { ActionRow(it, side = if (columns > 1) SIDE / 2 else SIDE, Modifier.weight(1f)) }
                if (row.size < columns) Spacer(Modifier.weight((columns - row.size).toFloat()))
            }
        }
    }
}

@Composable
private fun ActionRow(action: CardAction, side: Dp, modifier: Modifier) {
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = action.onClick)
            .testTag(action.tag)
            .padding(horizontal = side, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        action.icon()
        Text(text = action.title, style = MaterialTheme.typography.bodyLarge, color = action.color)
    }
}

/** The parts one under another, sharing the height by [detailsRoom]. */
@Composable
private fun DetailsColumn(
    picture: Dp?,
    pictureOf: @Composable () -> Unit,
    head: @Composable () -> Unit,
    tiers: @Composable () -> Unit,
    actions: @Composable () -> Unit,
) {
    Layout(
        contents = listOf(
            { if (picture != null) pictureOf() },
            { head() },
            { Box(Modifier.verticalScroll(rememberScrollState())) { tiers() } },
            { Box(Modifier.verticalScroll(rememberScrollState())) { actions() } },
        ),
    ) { (pictures, heads, tierParts, actionParts), constraints ->
        val width = constraints.maxWidth
        fun List<Measurable>.natural() = sumOf { it.maxIntrinsicHeight(width) }
        fun List<Measurable>.sized(height: Int) = map { it.measure(Constraints(width, width, 0, height)) }
        val headPart = heads.map { it.measure(Constraints(width, width)) }
        val room = detailsRoom(
            available = if (constraints.hasBoundedHeight) constraints.maxHeight else Int.MAX_VALUE,
            head = headPart.sumOf { it.height },
            tiers = tierParts.natural(),
            actions = actionParts.natural(),
            picture = if (picture == null) 0..0 else minOf(PICTURE_AT_LEAST, picture).roundToPx()..picture.roundToPx(),
            actionsAtLeast = ACTIONS_AT_LEAST.roundToPx(),
        )
        val placed = pictures.map { it.measure(Constraints.fixed(width, room.picture)) } + headPart + tierParts.sized(room.tiers) + actionParts.sized(room.actions)
        layout(width, placed.sumOf { it.height }.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            var y = 0
            placed.forEach {
                it.place(0, y)
                y += it.height
            }
        }
    }
}

internal data class DetailsRoom(val picture: Int, val tiers: Int, val actions: Int)

/** Who gives way when [available] is short: the picture down to its least, then the actions, the tiers last. */
internal fun detailsRoom(available: Int, head: Int, tiers: Int, actions: Int, picture: IntRange, actionsAtLeast: Int): DetailsRoom {
    if (available == Int.MAX_VALUE) return DetailsRoom(picture.last, tiers, actions)
    val free = (available - head).coerceAtLeast(0)
    val shown = (free - tiers - actions).coerceIn(picture.first, picture.last).coerceAtMost(free)
    val rest = free - shown
    val tiersShown = tiers.coerceAtMost((rest - minOf(actions, actionsAtLeast)).coerceAtLeast(0))
    return DetailsRoom(shown, tiersShown, actions.coerceAtMost(rest - tiersShown))
}

/** A ring a little off the button, drawn outside it, so the button keeps the size of its neighbours. */
private fun Modifier.standingRing(shown: Boolean, color: Color): Modifier = if (!shown) {
    this
} else {
    drawBehind {
        val line = RING_LINE.toPx()
        val out = RING_OUT.toPx() - line / 2
        drawRoundRect(
            color = color,
            topLeft = Offset(-out, -out),
            size = Size(size.width + out * 2, size.height + out * 2),
            cornerRadius = CornerRadius(BUTTON_CORNER.toPx() + out),
            style = Stroke(line),
        )
    }
}

private val DETAILS_WIDTH = 480.dp
private val WIDTH_BESIDE_PICTURE = 720.dp
private val SIDE = 20.dp
private val PICTURE_ON_A_PHONE = 250.dp
private val PICTURE_ON_A_TABLET = 360.dp
private val PICTURE_AT_LEAST = 96.dp
private val PICTURE_BESIDE = 280.dp
private const val BESIDE_SHARE = 0.4f
private val ACTIONS_AT_LEAST = 64.dp
private val BUTTON_GAP = 8.dp
private val BUTTON_PADDING = 10.dp
private val RING_OUT = 5.dp
private val RING_LINE = 2.5.dp
private val BUTTON_CORNER = 12.dp
private val ICON = 22.dp
private val MARK_GROUND = Color(0xCC1B1C20)

@Preview(showBackground = true)
@Composable
private fun MoveItemSheetLightPreview() = TierYourLifeTheme(false) { PreviewedSheet() }

@Preview(showBackground = true)
@Composable
private fun MoveItemSheetDarkPreview() = TierYourLifeTheme(true) { PreviewedSheet() }

@Composable
private fun PreviewedSheet() {
    val rankedTiers = previewTierList.tiers.filterNot { it.isPool }
    MoveItemSheetContent(
        item = rankedTiers.first().items.first(),
        currentTierId = rankedTiers.first().id,
        rankedTiers = rankedTiers,
        pool = previewTierList.tiers.first { it.isPool },
        onMoveToTier = { _, _ -> },
        onRemove = {},
    )
}
