package com.artiuillab.tieryourlife.feature.community.presentation.moderation.community

import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.ui.ChevronDownIcon
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsMark
import com.artiuillab.tieryourlife.feature.community.domain.model.StatsPeriod
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.tier.board.common.label
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

/** The server counts at most this many days between two dates. */
internal const val MOST_DAYS = 731L

/** Section and label, and how many lists match on the right (BRIEF v2, section 4: Filters). */
@Composable
internal fun Narrowing(state: ListStatsState, calls: ListStatsCalls) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(end = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val section = state.sections.firstOrNull { it.id == state.query.section }
        Choice(
            text = section?.label() ?: stringResource(R.string.admin_stats_all_sections),
            selected = section != null,
            tag = CommunityAdminTags.SECTION_FILTER,
            options = listOf<Pair<String?, String>>(null to stringResource(R.string.admin_stats_all_sections)) +
                state.sections.map { it.id to it.label() },
            onChoose = calls.onSection,
        )
        Choice(
            text = state.query.mark?.let { stringResource(it.label) } ?: stringResource(R.string.admin_stats_any_mark),
            selected = state.query.mark != null,
            tag = CommunityAdminTags.MARK_FILTER,
            options = listOf<Pair<StatsMark?, String>>(null to stringResource(R.string.admin_stats_any_mark)) +
                StatsMark.entries.map { it to stringResource(it.label) },
            onChoose = calls.onMark,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = pluralStringResource(R.plurals.admin_stats_lists_count, state.total, state.total),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun <T> Choice(text: String, selected: Boolean, tag: String, options: List<Pair<T, String>>, onChoose: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = selected,
            onClick = { open = true },
            label = { Text(text, maxLines = 1) },
            trailingIcon = { ChevronDownIcon(18.dp, MaterialTheme.colorScheme.onSurfaceVariant) },
            modifier = Modifier.heightIn(min = 48.dp).testTag(tag),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (value, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        open = false
                        onChoose(value)
                    },
                )
            }
        }
    }
}

internal val StatsMark.label: Int
    get() = when (this) {
        StatsMark.StaffPick -> R.string.admin_stats_mark_staff_pick
        StatsMark.OffNew -> R.string.admin_stats_mark_off_new
        StatsMark.OffHome -> R.string.admin_stats_mark_off_home
        StatsMark.Shelf -> R.string.admin_stats_mark_shelf
        StatsMark.New -> R.string.admin_stats_mark_new
        StatsMark.Featured -> R.string.admin_stats_mark_featured
    }

/** Pick dates: two days up to today, as the server takes them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PickDates(onPick: (StatsPeriod) -> Unit, onDismiss: () -> Unit) {
    val today = remember { System.currentTimeMillis() }
    val state = rememberDateRangePickerState(
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= today
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            val start = state.selectedStartDateMillis
            TextButton(onClick = { start?.let { onPick(periodBetween(it, state.selectedEndDateMillis ?: it)) } }, enabled = start != null) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(ThemeR.string.action_cancel)) } },
    ) {
        DateRangePicker(state = state, modifier = Modifier.weight(1f))
    }
}

/** The days a picker chose, as `YYYY-MM-DD` in UTC, the start moved up when the two are further apart than the server counts. */
internal fun periodBetween(startMillis: Long, endMillis: Long): StatsPeriod.Between {
    val to = utcDay(maxOf(startMillis, endMillis))
    val from = maxOf(utcDay(minOf(startMillis, endMillis)), to.minusDays(MOST_DAYS - 1))
    return StatsPeriod.Between(from.toString(), to.toString())
}

private fun utcDay(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

/** «1 – 10 Dec», in the reader's language. */
@Composable
internal fun betweenText(period: StatsPeriod.Between): String {
    val context = LocalContext.current
    val from = LocalDate.parse(period.from).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val to = LocalDate.parse(period.to).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    return DateUtils.formatDateRange(
        context,
        from,
        to + 1,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_UTC,
    )
}

/** What the cards' changes are against, under the periods, as on the website (BRIEF v2 §57, QA A5). */
@StringRes
internal fun versusRes(period: StatsPeriod): Int? = when (period) {
    StatsPeriod.Week -> R.string.admin_stats_versus_7
    StatsPeriod.Month -> R.string.admin_stats_versus_30
    StatsPeriod.Quarter -> R.string.admin_stats_versus_90
    is StatsPeriod.Between -> R.string.admin_stats_versus_dates
    else -> null
}

@Composable
internal fun Versus(@StringRes text: Int) {
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp).testTag(CommunityAdminTags.VERSUS),
    )
}
