package com.artiuillab.tieryourlife.feature.tier.board.components.compare

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.artiuillab.tieryourlife.core.theme.color.TierYourLifeMedia
import com.artiuillab.tieryourlife.core.theme.ui.CheckIcon
import com.artiuillab.tieryourlife.core.theme.ui.ClearIcon
import com.artiuillab.tieryourlife.core.theme.ui.saying
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.common.forSmallText
import com.artiuillab.tieryourlife.feature.tier.board.common.tierRowColors
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.ItemTile
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardMark
import com.artiuillab.tieryourlife.feature.tier.domain.model.ComparedCard
import com.artiuillab.tieryourlife.feature.tier.domain.model.ListComparison
import com.artiuillab.tieryourlife.feature.tier.domain.model.ListField
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierComparison

/** What the Update window shows (Designer 14.12, item 2 and 3). */
data class CompareWindow(
    val comparison: ListComparison,
    val publishedTitle: String,
    val yourTitle: String,
    /** The board did not know which version it was edited from: «Check before you update». */
    val unknownBase: Boolean = false,
    /** Replace found the published list changed again; the comparison is the fresh one. */
    val changedAgain: Boolean = false,
    /** The published side is an Update still waiting for review. */
    val waitingForReview: Boolean = false,
    /** Replace is on its way. */
    val replacing: Boolean = false,
)

object CompareTestTags {
    const val WINDOW = "compare_window"
    const val PUBLISHED = "compare_side_published"
    const val YOURS = "compare_side_yours"
    const val WHOLE_LIST = "compare_whole_list"
    const val REPLACE = "compare_replace"
    const val KEEP_EDITING = "compare_keep_editing"
    const val CLOSE = "compare_close"
    const val CHANGED_AGAIN = "compare_changed_again"
    fun tier(side: Side, index: Int) = "compare_tier_${side.name.lowercase()}_$index"
    fun showAll(side: Side, index: Int) = "compare_show_all_${side.name.lowercase()}_$index"
}

enum class Side { Published, Yours }

/**
 * One window for a real difference: on a phone «Published» and «Yours» by a
 * switch, Published first; with room, side by side. Closing it decides and
 * keeps nothing; only Replace sends.
 */
@Composable
fun UpdateCompareWindow(window: CompareWindow, onReplace: () -> Unit, onKeepEditing: () -> Unit) {
    Dialog(onDismissRequest = onKeepEditing, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // A dialog is a window of its own: the app's tags-as-ids stop at its edge (QA 15.12, N3).
        Surface(
            Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }.testTag(CompareTestTags.WINDOW),
            color = MaterialTheme.colorScheme.surface,
        ) {
            CompareContent(window, onReplace, onKeepEditing)
        }
    }
}

@Composable
fun CompareContent(window: CompareWindow, onReplace: () -> Unit, onKeepEditing: () -> Unit) {
    var side by rememberSaveable { mutableStateOf(Side.Published) }
    var whole by rememberSaveable { mutableStateOf(false) }
    val opened = remember { mutableStateOf(setOf<String>()) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val room = maxWidth
        val besides = room >= SIDE_BY_SIDE
        Column(Modifier.fillMaxSize()) {
            Header(window, onKeepEditing)
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!besides) {
                    SideSwitch(side, window.waitingForReview, onSide = { side = it }, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                } else {
                    Spacer(Modifier.weight(1f))
                }
                FilterChip(
                    selected = !whole,
                    onClick = { whole = !whole },
                    label = { Text(stringResource(R.string.update_view_differences)) },
                    leadingIcon = if (whole) {
                        null
                    } else {
                        { CheckIcon(18.dp, MaterialTheme.colorScheme.onSecondaryContainer) }
                    },
                    modifier = Modifier.testTag(CompareTestTags.WHOLE_LIST),
                )
            }
            Spacer(Modifier.height(8.dp))
            val columnWidth = if (besides) (room - 48.dp) / 2 else room - 32.dp
            val toggle: (String) -> Unit = { key -> opened.value = opened.value + key }
            if (besides) {
                Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                    Paired { shown -> SideLabel(shown, window) }
                    PairedList(window, whole, opened.value, toggle, columnWidth, Modifier.weight(1f))
                }
            } else {
                SideList(window, side, whole, opened.value, toggle, columnWidth, Modifier.weight(1f).padding(horizontal = 16.dp))
            }
            Footer(window, onReplace, onKeepEditing, besides)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Header(window: CompareWindow, onClose: () -> Unit) {
    Column(Modifier.padding(start = 4.dp, end = 16.dp, top = 8.dp)) {
        Row {
            val close = stringResource(R.string.update_close)
            IconButton(onClick = onClose, modifier = Modifier.testTag(CompareTestTags.CLOSE).semantics { contentDescription = close }) {
                ClearIcon(24.dp, MaterialTheme.colorScheme.onSurface)
            }
            Text(
                stringResource(if (window.unknownBase) R.string.update_unknown_title else R.string.update_conflict_title),
                modifier = Modifier.padding(top = 10.dp),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 26.sp),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Column(Modifier.padding(start = 12.dp)) {
            Text(
                stringResource(if (window.unknownBase) R.string.update_unknown_body else R.string.update_conflict_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Summary(window.comparison)
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Summary(comparison: ListComparison) {
    val marks = markColors()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (comparison.added > 0) Pill("+ " + stringResource(R.string.update_sum_added, comparison.added), marks.added)
        if (comparison.removed > 0) Pill("− " + stringResource(R.string.update_sum_removed, comparison.removed), marks.removed)
        if (comparison.moved > 0) Pill("⇅ " + stringResource(R.string.update_sum_moved, comparison.moved), marks.moved)
        comparison.fields.forEach { field -> Pill(stringResource(field.label()), marks.field) }
    }
}

private fun ListField.label() = when (this) {
    ListField.Title -> R.string.update_sum_title
    ListField.Cover -> R.string.update_sum_cover
    ListField.Topic -> R.string.update_sum_topic
    ListField.Tiers -> R.string.update_sum_tiers
}

@Composable
private fun Pill(text: String, tone: Tone) {
    Text(
        text,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(tone.fill)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelLarge,
        color = tone.text,
    )
}

@Composable
private fun SideSwitch(side: Side, waiting: Boolean, onSide: (Side) -> Unit, modifier: Modifier) {
    SingleChoiceSegmentedButtonRow(modifier) {
        Side.entries.forEachIndexed { index, each ->
            SegmentedButton(
                selected = side == each,
                onClick = { onSide(each) },
                shape = SegmentedButtonDefaults.itemShape(index, Side.entries.size),
                icon = {},
                modifier = Modifier.testTag(if (each == Side.Published) CompareTestTags.PUBLISHED else CompareTestTags.YOURS),
            ) { Text(stringResource(each.label(waiting)), maxLines = 1) }
        }
    }
}

private fun Side.label(waiting: Boolean) = when {
    this == Side.Yours -> R.string.update_col_yours
    waiting -> R.string.update_col_under_review
    else -> R.string.update_col_published
}

@Composable
private fun SideLabel(side: Side, window: CompareWindow) {
    Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(side.label(window.waitingForReview)), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun SideList(
    window: CompareWindow,
    side: Side,
    whole: Boolean,
    opened: Set<String>,
    onOpen: (String) -> Unit,
    width: Dp,
    modifier: Modifier,
) {
    val columns = columnsIn(width)
    LazyColumn(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "title") { TitleLine(window, side) }
        window.comparison.tiers.forEachIndexed { index, tier ->
            tierRows(tier, index, side, whole, opened, onOpen, columns)
        }
    }
}

@Composable
private fun TitleLine(window: CompareWindow, side: Side) {
    val changed = ListField.Title in window.comparison.fields
    Column {
        Text(
            if (side == Side.Published) window.publishedTitle else window.yourTitle,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (changed) markColors().moved.fill else Color.Transparent)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * Designer 14.12: in Differences a tier with none is left out, so the first
 * difference is at the top; an empty tier is never shown. One with them shows
 * its cards, marked. A long one, unless asked, shows two rows of its
 * differences and says how many more. Rows are lazy items, so 2,000 cards scroll.
 */
private fun LazyListScope.tierRows(
    tier: TierComparison,
    index: Int,
    side: Side,
    whole: Boolean,
    opened: Set<String>,
    onOpen: (String) -> Unit,
    columns: Int,
) {
    if (!tier.shown(whole)) return
    val plan = planOf(tier, index, side, whole, opened, columns)
    if (plan.rows.isEmpty()) return
    plan.rows.indices.forEach { row -> item(key = "${plan.key}-$row") { SideRow(tier, index, side, plan, row) } }
    if (plan.more > 0) item(key = "${plan.key}-more") { MoreButton(plan, side, index, onOpen) }
}

/**
 * Side by side (Designer 14.12), each tier a line across both columns, as
 * tall as its taller side: a tier one side has empty still stands there, its
 * band and an empty row, so both sides read level.
 */
@Composable
private fun PairedList(window: CompareWindow, whole: Boolean, opened: Set<String>, onOpen: (String) -> Unit, width: Dp, modifier: Modifier) {
    val columns = columnsIn(width)
    LazyColumn(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "title") { Paired { side -> TitleLine(window, side) } }
        window.comparison.tiers.forEachIndexed { index, tier ->
            if (!tier.shown(whole)) return@forEachIndexed
            val plans = Side.entries.associateWith { planOf(tier, index, it, whole, opened, columns) }
            val lines = maxOf(1, plans.values.maxOf { it.rows.size })
            repeat(lines) { row ->
                item(key = "$index-$row") { Paired { side -> SideRow(tier, index, side, plans.getValue(side), row) } }
            }
            if (plans.values.any { it.more > 0 }) {
                item(key = "$index-more") {
                    Paired { side -> plans.getValue(side).takeIf { it.more > 0 }?.let { MoreButton(it, side, index, onOpen) } }
                }
            }
        }
    }
}

@Composable
private fun Paired(content: @Composable (Side) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Side.entries.forEach { side -> Box(Modifier.weight(1f)) { content(side) } }
    }
}

/** Shown on either side: in Differences only with some, and never with no cards on both. */
private fun TierComparison.shown(whole: Boolean) = (published.isNotEmpty() || yours.isNotEmpty()) && (whole || differs)

private class SidePlan(val key: String, val rows: List<List<ComparedCard>>, val more: Int)

private fun planOf(tier: TierComparison, index: Int, side: Side, whole: Boolean, opened: Set<String>, columns: Int): SidePlan {
    val cards = if (side == Side.Published) tier.published else tier.yours
    val key = "${side.name}-$index"
    val cut = !whole && key !in opened && cards.size > columns * TWO_ROWS
    val marked = if (cut) cards.filter { it.mark != null } else cards
    val shown = if (cut) marked.take(columns * TWO_ROWS) else cards
    return SidePlan(key, shown.chunked(columns), if (cut) marked.size - shown.size else 0)
}

/** A card takes its width, the room its badge stands out by, and a gap. */
private fun columnsIn(width: Dp) = maxOf(1, ((width - BAND_WIDTH) / (CARD_WIDTH + BADGE_ROOM + GAP)).toInt())

@Composable
private fun SideRow(tier: TierComparison, index: Int, side: Side, plan: SidePlan, row: Int) {
    val chunk = plan.rows.getOrNull(row)
    if (chunk == null && row > 0) return
    Row(
        Modifier.then(if (row == 0) Modifier.testTag(CompareTestTags.tier(side, index)) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(GAP),
    ) {
        if (row == 0) Band(tier) else Spacer(Modifier.width(BAND_WIDTH))
        if (chunk == null) EmptyRow() else chunk.forEach { MarkedCard(it) }
    }
}

/** Where a side has none of a tier's cards: a thin row, so the other side's cards have a place to be read against. */
@Composable
private fun EmptyRow() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(CARD_HEIGHT)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
    )
}

@Composable
private fun MoreButton(plan: SidePlan, side: Side, index: Int, onOpen: (String) -> Unit) {
    TextButton(onClick = { onOpen(plan.key) }, modifier = Modifier.testTag(CompareTestTags.showAll(side, index))) {
        Text(
            stringResource(R.string.update_more_changes, plan.more) + " · " + stringResource(R.string.update_show_all),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

/** The cards not yet placed: a tier name of the app's own, as on the board. */
@Composable
private fun named(tier: String?): String = tier ?: stringResource(R.string.update_cards_left)

@Composable
private fun PoolBand() {
    Box(
        Modifier.size(BAND_WIDTH, CARD_HEIGHT).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(R.string.update_cards_left),
            modifier = Modifier.padding(4.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Band(tier: TierComparison) {
    if (tier.isPool) return PoolBand()
    val colors = tierRowColors(tier.colorLight, tier.colorDark).forSmallText()
    Box(
        Modifier.size(BAND_WIDTH, CARD_HEIGHT).clip(RoundedCornerShape(8.dp)).background(colors.band),
        contentAlignment = Alignment.Center,
    ) {
        Text(tier.label, color = colors.onBand, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium.saying(tier.label), maxLines = 1, overflow = TextOverflow.Clip)
    }
}

@Composable
private fun MarkedCard(card: ComparedCard) {
    val marks = markColors()
    val tone = when (card.mark) {
        CardMark.Added -> marks.added
        CardMark.Removed -> marks.removed
        is CardMark.MovedFrom, is CardMark.MovedTo, CardMark.Reordered -> marks.moved
        null -> null
    }
    val said = card.mark?.let { said(it) }
    Box(Modifier.semantics { if (said != null) contentDescription = "${card.item.title}, $said" }) {
        Box(
            Modifier
                .padding(top = 6.dp, end = BADGE_ROOM)
                .clip(RoundedCornerShape(8.dp))
                .then(if (tone != null) Modifier.border(BorderStroke(2.dp, tone.edge), RoundedCornerShape(8.dp)) else Modifier),
        ) {
            ItemTile(card.item, width = CARD_WIDTH, height = CARD_HEIGHT, named = true)
        }
        if (tone != null) Badge(card.mark!!, tone, Modifier.align(Alignment.TopEnd))
    }
}

@Composable
private fun Badge(mark: CardMark, tone: Tone, modifier: Modifier) {
    val text = when (mark) {
        CardMark.Added -> "+"
        CardMark.Removed -> "−"
        CardMark.Reordered -> "⇅"
        is CardMark.MovedFrom -> stringResource(R.string.update_badge_from, named(mark.tier))
        is CardMark.MovedTo -> towards(named(mark.tier))
    }
    val round = mark == CardMark.Added || mark == CardMark.Removed || mark == CardMark.Reordered
    Box(
        modifier
            .heightIn(min = 16.dp)
            .clip(if (round) CircleShape else RoundedCornerShape(8.dp))
            .background(tone.edge)
            .padding(horizontal = if (round) 4.dp else 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = tone.onEdge, fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun towards(tier: String): String = if (LocalLayoutDirection.current == LayoutDirection.Rtl) "← $tier" else "→ $tier"

@Composable
private fun said(mark: CardMark): String = when (mark) {
    CardMark.Added -> stringResource(R.string.update_a11y_added)
    CardMark.Removed -> stringResource(R.string.update_a11y_removed)
    CardMark.Reordered -> stringResource(R.string.update_a11y_moved_within)
    is CardMark.MovedFrom -> stringResource(R.string.update_a11y_moved_from, named(mark.tier))
    is CardMark.MovedTo -> stringResource(R.string.update_a11y_moved_to, named(mark.tier))
}

@Composable
private fun Footer(window: CompareWindow, onReplace: () -> Unit, onKeepEditing: () -> Unit, besides: Boolean) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (window.changedAgain) {
            Text(
                stringResource(R.string.update_changed_again),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(markColors().moved.fill)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag(CompareTestTags.CHANGED_AGAIN),
                style = MaterialTheme.typography.bodyMedium,
                color = markColors().moved.text,
            )
        }
        Text(stringResource(R.string.update_replace_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val replace: @Composable (Modifier) -> Unit = { m ->
            Button(onClick = onReplace, enabled = !window.replacing, modifier = m.heightIn(min = 48.dp).testTag(CompareTestTags.REPLACE)) {
                Text(stringResource(R.string.update_act_replace))
            }
        }
        val keep: @Composable (Modifier) -> Unit = { m ->
            OutlinedButton(onClick = onKeepEditing, modifier = m.heightIn(min = 48.dp).testTag(CompareTestTags.KEEP_EDITING)) {
                Text(stringResource(R.string.update_act_keep))
            }
        }
        if (besides) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                keep(Modifier)
                replace(Modifier)
            }
        } else {
            replace(Modifier.fillMaxWidth())
            keep(Modifier.fillMaxWidth())
        }
    }
}

private data class Tone(val fill: Color, val text: Color, val edge: Color, val onEdge: Color)

private data class MarkColors(val added: Tone, val removed: Tone, val moved: Tone, val field: Tone)

/** Green, red and gold of the tiers' own palette; words on them at 4.5:1 or better in either theme. */
@Composable
private fun markColors(): MarkColors {
    val dark = TierYourLifeMedia.current.isDark
    val scheme = MaterialTheme.colorScheme
    return if (dark) {
        MarkColors(
            added = Tone(Color(0x3386C9A0), Color(0xFF9FD8B4), Color(0xFF86C9A0), Color(0xFF0F2A1B)),
            removed = Tone(Color(0x33F1948C), Color(0xFFFFB4AB), Color(0xFFF1948C), Color(0xFF3B0907)),
            moved = Tone(Color(0x33E7CB6B), Color(0xFFEED68A), Color(0xFFE7CB6B), Color(0xFF2E2400)),
            field = Tone(scheme.surfaceContainerHighest, scheme.onSurface, scheme.outline, scheme.surface),
        )
    } else {
        MarkColors(
            added = Tone(Color(0xFFDCEFE3), Color(0xFF1F5A37), Color(0xFF3E8E5E), Color.White),
            removed = Tone(Color(0xFFF8DCD9), Color(0xFF8C1D18), Color(0xFFB03A32), Color.White),
            moved = Tone(Color(0xFFF6E7B8), Color(0xFF5C4300), Color(0xFFB88A00), Color(0xFF1F1B16)),
            field = Tone(scheme.surfaceContainerHighest, scheme.onSurface, scheme.outline, scheme.surface),
        )
    }
}

private val SIDE_BY_SIDE = 600.dp
private val CARD_WIDTH = 56.dp
private val CARD_HEIGHT = 64.dp
private val BAND_WIDTH = 48.dp
private val GAP = 6.dp
private val BADGE_ROOM = 4.dp
private const val TWO_ROWS = 2
