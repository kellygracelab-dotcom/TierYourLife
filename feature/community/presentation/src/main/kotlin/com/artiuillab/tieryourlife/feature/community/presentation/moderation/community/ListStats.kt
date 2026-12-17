package com.artiuillab.tieryourlife.feature.community.presentation.moderation.community

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.color.TierYourLifeMedia
import com.artiuillab.tieryourlife.core.theme.ui.ChevronDownIcon
import com.artiuillab.tieryourlife.feature.community.domain.model.ListStatsRow
import com.artiuillab.tieryourlife.feature.community.domain.model.PlaceChange
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsMark
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsPeriod
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsSort
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsWho
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.components.ListMarkChip
import com.artiuillab.tieryourlife.feature.community.presentation.components.mark
import com.artiuillab.tieryourlife.feature.community.presentation.components.shownTitle
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.Message
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.components.stateItem
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

internal class ListStatsCalls(
    val onPeriod: (StatsPeriod) -> Unit,
    val onWho: (StatsWho) -> Unit,
    val onSort: (StatsSort) -> Unit,
    val onMore: () -> Unit,
    val onOpen: (ListStatsRow) -> Unit,
    val onRetry: () -> Unit,
    val onSection: (String?) -> Unit = {},
    val onMark: (StatsMark?) -> Unit = {},
)

/** List stats on a phone (BRIEF v2, after-6, middle): the table as a list, sorted by a chip. */
@Composable
internal fun ListStats(state: ListStatsState, calls: ListStatsCalls, menu: ListMenuCalls, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    val nearEnd by remember { derivedStateOf { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index?.let { it >= listState.layoutInfo.totalItemsCount - 4 } == true } }
    LaunchedEffect(nearEnd, state.nextOffset) { if (nearEnd) calls.onMore() }
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize().testTag(CommunityAdminTags.LIST_STATS),
        contentPadding = PaddingValues(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 24.dp),
    ) {
        item(key = "periods") { Column { Periods(state.query.period, calls.onPeriod) } }
        when (state.phase) {
            Phase.Loading -> stateItem { CircularProgressIndicator() }
            Phase.Failed -> stateItem {
                Message(
                    title = stringResource(R.string.admin_community_load_failed),
                    body = stringResource(R.string.home_community_failed_body),
                    action = stringResource(ThemeR.string.action_try_again),
                    onAction = calls.onRetry,
                )
            }
            Phase.Ready -> {
                item(key = "summary") { SummaryCards(state.summary, state.previous) }
                item(key = "filters") { Filters(state, calls) }
                item(key = "narrow") { Narrowing(state, calls) }
                if (state.rows.isEmpty()) {
                    item(key = "none") {
                        Text(
                            text = stringResource(R.string.admin_stats_no_lists),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                }
                items(state.rows, key = { it.row.id }) { row ->
                    StatsRow(row, state.query.sort, onOpen = { calls.onOpen(row) }, menu = menu)
                    HorizontalDivider()
                }
                if (state.loadingMore) {
                    item(key = "more") {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    }
                }
            }
        }
    }
}

/** 7 days · 30 days · 90 days · All time · Pick dates; 30 days unless chosen. */
@Composable
private fun Periods(period: StatsPeriod, onPeriod: (StatsPeriod) -> Unit) {
    val choices = listOf(
        StatsPeriod.Week to R.string.admin_stats_7_days,
        StatsPeriod.Month to R.string.admin_stats_30_days,
        StatsPeriod.Quarter to R.string.admin_stats_90_days,
        StatsPeriod.AllTime to R.string.admin_stats_all_time,
    )
    var picking by remember { mutableStateOf(false) }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(end = 12.dp)) {
        items(choices, key = { it.second }) { (choice, label) ->
            FilterChip(
                selected = period == choice,
                onClick = { onPeriod(choice) },
                label = { Text(stringResource(label)) },
                modifier = Modifier.heightIn(min = 48.dp).testTag(CommunityAdminTags.period(label)),
            )
        }
        item(key = "pick") {
            FilterChip(
                selected = period is StatsPeriod.Between,
                onClick = { picking = true },
                label = { Text((period as? StatsPeriod.Between)?.let { betweenText(it) } ?: stringResource(R.string.admin_stats_pick_dates)) },
                modifier = Modifier.heightIn(min = 48.dp).testTag(CommunityAdminTags.period(R.string.admin_stats_pick_dates)),
            )
        }
    }
    versusRes(period)?.let { Versus(it) }
    if (picking) {
        PickDates(
            onPick = {
                picking = false
                onPeriod(it)
            },
            onDismiss = { picking = false },
        )
    }
}

/** The five numbers as a strip of cards, each with how it moved against the period before. */
@Composable
private fun SummaryCards(now: StatsSummary, before: StatsSummary?) {
    val cards = listOf(
        SummaryCard(R.string.admin_stats_published, now.publishedByPeople, before?.publishedByPeople, stringResource(R.string.admin_stats_went_to_new, now.passedIntoNew)),
        SummaryCard(R.string.admin_stats_authors, now.authors, before?.authors, null),
        SummaryCard(R.string.admin_stats_opened, now.openedPeople, before?.openedPeople, stringResource(R.string.admin_stats_opened_house, now.openedHouse)),
        SummaryCard(R.string.admin_stats_taken, now.listsTaken, before?.listsTaken, stringResource(R.string.admin_stats_of_lists, now.lists)),
        SummaryCard(R.string.admin_stats_from_new, now.openedFromNew, before?.openedFromNew, stringResource(R.string.admin_stats_from_featured, now.openedFromFeatured)),
    )
    LazyRow(
        modifier = Modifier.padding(vertical = 12.dp).testTag(CommunityAdminTags.SUMMARY),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(end = 12.dp),
    ) {
        items(cards, key = { it.label }) { card -> FigureCard(stringResource(card.label), card.value.toString(), card.change(), card.note) }
    }
}

private data class SummaryCard(val label: Int, val value: Int, val before: Int?, val note: String?) {
    fun change(): Int? = before?.let { value - it }
}

/** A number with its label, ▲/▼ under it, and a line beneath when it has one. */
@Composable
internal fun FigureCard(label: String, value: String, change: Int?, note: String?, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .width(FIGURE_CARD_WIDTH)
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, minLines = 2, maxLines = 2)
        Text(value, style = MaterialTheme.typography.headlineMedium)
        if (change != null && change != 0) Change(change)
        if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** ▲ green up, ▼ red down. */
@Composable
internal fun Change(by: Int, modifier: Modifier = Modifier) {
    val up = by > 0
    Text(
        text = if (up) "▲ $by" else "▼ ${-by}",
        style = MaterialTheme.typography.labelLarge,
        color = if (up) UP else MaterialTheme.colorScheme.error,
        modifier = modifier,
    )
}

/** All / People / House, and «Sort: Opened ▾». */
@Composable
private fun Filters(state: ListStatsState, calls: ListStatsCalls) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(end = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val whos = listOf(StatsWho.All to R.string.admin_stats_all, StatsWho.People to R.string.admin_stats_people, StatsWho.House to R.string.admin_house)
        SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
            whos.forEachIndexed { index, (who, label) ->
                SegmentedButton(
                    selected = state.query.who == who,
                    onClick = { calls.onWho(who) },
                    shape = SegmentedButtonDefaults.itemShape(index, whos.size),
                    label = { Text(stringResource(label), maxLines = 1) },
                )
            }
        }
        SortChip(state.query.sort, calls.onSort)
    }
}

@Composable
private fun SortChip(sort: StatsSort, onSort: (StatsSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = false,
            onClick = { open = true },
            label = { Text(stringResource(R.string.admin_stats_sort, stringResource(sort.label))) },
            trailingIcon = { ChevronDownIcon(18.dp, MaterialTheme.colorScheme.onSurfaceVariant) },
            modifier = Modifier.heightIn(min = 48.dp).testTag(CommunityAdminTags.SORT),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            StatsSort.entries.forEach { choice ->
                DropdownMenuItem(
                    text = { Text(stringResource(choice.label)) },
                    onClick = {
                        open = false
                        onSort(choice)
                    },
                    modifier = Modifier.testTag(CommunityAdminTags.sort(choice)),
                )
            }
        }
    }
}

internal val StatsSort.label: Int
    get() = when (this) {
        StatsSort.Opened -> R.string.admin_stats_col_opened
        StatsSort.Took -> R.string.admin_stats_col_took
        StatsSort.Rankings -> R.string.admin_stats_col_rankings
        StatsSort.Share -> R.string.admin_stats_col_share
        StatsSort.Score -> R.string.admin_stats_col_score
        StatsSort.Change -> R.string.admin_stats_col_change
    }

/** A row of the table, as a phone shows it: figures in a line under the name, the place's move at the end. */
@Composable
private fun StatsRow(row: ListStatsRow, sort: StatsSort, onOpen: () -> Unit, menu: ListMenuCalls) {
    val list = row.row.list
    val title = list?.shownTitle() ?: stringResource(R.string.admin_stats_withdrawn)
    AdminListRow(
        title = title,
        line = figuresLine(row, sort),
        list = list,
        chip = { RowChip(row) },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlaceMove(row.figures.placeChange)
                if (list != null) ListMenuButton(MarkTarget(row.row.id, title, row.row.marks), menu)
            }
        },
        onClick = onOpen,
        modifier = Modifier.testTag(CommunityAdminTags.statsRow(row.row.id)),
    )
}

/** Featured, Staff pick or New, as the tile has it; or that it is off the home page, which only staff see. */
@Composable
private fun RowChip(row: ListStatsRow) {
    val list = row.row.list ?: return
    if (row.row.marks.offHome) {
        OffHomeChip()
        return
    }
    list.copy(featured = row.featured, staffPick = row.row.marks.staffPick).mark(fresh = row.inNew)?.let { ListMarkChip(it, list.id) }
}

/** The yellow outlined chip only staff see: a list kept off the home page. */
@Composable
internal fun OffHomeChip() {
    val caution = TierYourLifeMedia.current.caution
    Text(
        text = stringResource(R.string.admin_stats_off_home),
        style = MaterialTheme.typography.labelMedium,
        color = caution,
        maxLines = 1,
        modifier = Modifier
            .border(1.dp, caution, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun figuresLine(row: ListStatsRow, sort: StatsSort): String {
    val figures = row.figures
    val who = row.row.list?.let { byline(it) } ?: ""
    val place = row.row.marks.popularPlace?.let { stringResource(R.string.admin_stats_place, it) } ?: stringResource(R.string.admin_stats_not_ranked)
    val parts = listOfNotNull(
        who.takeIf { it.isNotBlank() },
        stringResource(R.string.admin_stats_opened_n, figures.opened),
        stringResource(R.string.admin_stats_took_n, figures.took),
        stringResource(R.string.admin_stats_rankings_n, figures.rankings).takeIf { sort == StatsSort.Rankings },
        shareText(figures.share).takeIf { sort == StatsSort.Share },
        row.row.marks.popularScore?.let { stringResource(R.string.admin_stats_score_n, it) }.takeIf { sort == StatsSort.Score },
        place,
    )
    return parts.joinToString(" · ")
}

/** Took / opened as a percentage; a dash under 20 openings, where it would say nothing. */
internal fun shareText(share: Double?): String = share?.let { "${Math.round(it * PERCENT)}%" } ?: "—"

@Composable
private fun PlaceMove(change: PlaceChange) {
    when (change) {
        is PlaceChange.Moved -> if (change.by != 0) Change(change.by) else Text("0", color = MaterialTheme.colorScheme.outline)
        PlaceChange.New -> Text(stringResource(R.string.admin_stats_new_place), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PlaceChange.Unknown -> Unit
    }
}

private const val PERCENT = 100
internal val FIGURE_CARD_WIDTH = 168.dp

/** The brief's green for a rise; red is the theme's error. */
internal val UP = Color(0xFF3FA66B)
