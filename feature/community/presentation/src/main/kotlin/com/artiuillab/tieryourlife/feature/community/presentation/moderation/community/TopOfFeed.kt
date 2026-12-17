package com.artiuillab.tieryourlife.feature.community.presentation.moderation.community

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.ui.MoreIcon
import com.artiuillab.tieryourlife.core.theme.ui.PlusIcon
import com.artiuillab.tieryourlife.core.theme.ui.RestoreIcon
import com.artiuillab.tieryourlife.feature.community.domain.model.FeaturedEntry
import com.artiuillab.tieryourlife.feature.community.domain.model.ListMarks
import com.artiuillab.tieryourlife.feature.community.domain.model.MarksChange
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.StaffListRow
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.components.shownName
import com.artiuillab.tieryourlife.feature.community.presentation.components.shownTitle
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.Message
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.components.stateItem
import kotlinx.coroutines.delay
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

/** What Top of feed does beyond the list menu. */
internal class TopOfFeedCalls(
    val menu: ListMenuCalls,
    val adding: AddingCalls,
    val onUnfeature: (FeaturedEntry) -> Unit,
    val onFeatureUntil: (FeaturedEntry, Long?) -> Unit,
    val onStats: () -> Unit,
    val onRetry: () -> Unit,
)

/** Top of feed (BRIEF v2, section 2; phone: after-6, left): its blocks in the feed's order. */
@Composable
internal fun TopOfFeed(state: TopOfFeedState, calls: TopOfFeedCalls, modifier: Modifier = Modifier) {
    // Null until Add is tapped: then what is typed in the search under Featured.
    var adding by rememberSaveable { mutableStateOf<String?>(null) }
    adding?.let { query ->
        LaunchedEffect(query) {
            if (query.isNotEmpty()) delay(SEARCH_DELAY_MILLIS)
            calls.adding.onFind(query)
        }
    }
    LazyColumn(
        modifier = modifier.fillMaxSize().testTag(CommunityAdminTags.TOP_OF_FEED),
        contentPadding = PaddingValues(start = 16.dp, end = 4.dp, bottom = PREVIEW_BUTTON_ROOM),
    ) {
        when (state) {
            TopOfFeedState.Loading -> stateItem { CircularProgressIndicator() }
            TopOfFeedState.Failed -> stateItem {
                Message(
                    title = stringResource(R.string.admin_community_load_failed),
                    body = stringResource(R.string.home_community_failed_body),
                    action = stringResource(ThemeR.string.action_try_again),
                    onAction = calls.onRetry,
                )
            }
            is TopOfFeedState.Ready -> {
                (state.featured as? FeaturedPart.Ready)?.let { part ->
                    featuredBlock(part, state.nowMillis, calls, adding, onAdding = { adding = it })
                }
                newBlock(state, calls.menu)
                keptOutBlock(state.keptOut, calls.menu)
                popularBlock(state.popular, calls)
            }
        }
    }
}

private fun LazyListScope.featuredBlock(
    part: FeaturedPart.Ready,
    nowMillis: Long,
    calls: TopOfFeedCalls,
    adding: String?,
    onAdding: (String?) -> Unit,
) {
    val entries = part.lists.entries.filter { it.inForce(nowMillis) }
    item(key = "featured-heading") {
        BlockHeading(
            title = stringResource(R.string.admin_top_featured),
            note = stringResource(R.string.admin_top_featured_count, entries.size, part.lists.max),
            end = {
                if (adding != null) {
                    TextButton(onClick = { onAdding(null) }) { Text(stringResource(ThemeR.string.action_cancel)) }
                } else if (entries.size < part.lists.max) {
                    TextButton(onClick = { onAdding("") }, modifier = Modifier.testTag(CommunityAdminTags.ADD)) {
                        PlusIcon(18.dp, MaterialTheme.colorScheme.primary)
                        Text(stringResource(R.string.admin_top_add), modifier = Modifier.padding(start = 4.dp))
                    }
                }
            },
        )
    }
    if (adding != null) {
        addingBlock(adding, calls.adding, onQuery = onAdding, onPicked = { onAdding(null) })
    }
    items(entries, key = { "featured-${it.id}" }) { entry ->
        AdminListRow(
            title = entry.list?.shownTitle() ?: entry.id,
            line = untilLine(entry),
            list = entry.list,
            trailing = { FeaturedMenu(entry, calls, nowMillis) },
            onClick = { calls.menu.onOpen(entry.id) },
            modifier = Modifier.testTag(CommunityAdminTags.featured(entry.id)),
        )
        HorizontalDivider()
    }
    items(part.lists.max - entries.size) { FreePlace() }
}

@Composable
private fun untilLine(entry: FeaturedEntry): String {
    val until = entry.untilMillis?.let { stringResource(R.string.admin_top_until, shortDate(it)) } ?: stringResource(R.string.admin_top_no_end)
    return if (entry.shown) until else stringResource(R.string.admin_top_not_shown, until)
}

@Composable
private fun shortDate(millis: Long): String =
    DateUtils.formatDateTime(LocalContext.current, millis, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_NO_YEAR)

/** A place on top nobody has: dashed, as on the website. */
@Composable
private fun FreePlace() {
    val outline = MaterialTheme.colorScheme.outline
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = 12.dp, top = 8.dp, bottom = 8.dp)
            .height(56.dp)
            .drawBehind {
                drawRoundRect(
                    color = outline,
                    cornerRadius = CornerRadius(12.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))),
                )
            }
            .testTag(CommunityAdminTags.FREE_PLACE),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.admin_top_free_place), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** ⋮ on a list on top: Change date, Remove, Open the list. */
@Composable
private fun FeaturedMenu(entry: FeaturedEntry, calls: TopOfFeedCalls, now: Long) {
    var open by remember { mutableStateOf(false) }
    var dates by remember { mutableStateOf(false) }
    Box {
        val named = stringResource(R.string.admin_menu_for, entry.list?.shownTitle() ?: entry.id)
        IconButton(onClick = { open = true }, modifier = Modifier.testTag(CommunityAdminTags.menu(entry.id)).semantics { contentDescription = named }) {
            MoreIcon()
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.admin_top_change_date)) }, onClick = {
                open = false
                dates = true
            })
            DropdownMenuItem(
                text = { Text(stringResource(R.string.admin_top_remove)) },
                onClick = {
                    open = false
                    calls.onUnfeature(entry)
                },
                modifier = Modifier.testTag(CommunityAdminTags.UNFEATURE),
            )
            DropdownMenuItem(text = { Text(stringResource(R.string.admin_menu_open)) }, onClick = {
                open = false
                calls.menu.onOpen(entry.id)
            })
        }
        DropdownMenu(expanded = dates, onDismissRequest = { dates = false }) {
            TERMS.forEach { (label, days) ->
                DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = {
                    dates = false
                    calls.onFeatureUntil(entry, days?.let { now + it * DAY_MILLIS })
                })
            }
        }
    }
}

/** The website's terms: a day, a week (the default), a month, or no end. */
private val TERMS = listOf(
    R.string.admin_term_day to 1L,
    R.string.admin_term_week to PIN_DAYS.toLong(),
    R.string.admin_term_month to 30L,
    R.string.admin_term_no_end to null,
)

private fun LazyListScope.newBlock(state: TopOfFeedState.Ready, menu: ListMenuCalls) {
    item(key = "new-heading") {
        BlockHeading(title = stringResource(R.string.feed_badge_new), note = stringResource(R.string.admin_top_new_note))
        Text(
            stringResource(R.string.admin_top_new_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    items(state.fresh, key = { "new-${it.id}" }) { list ->
        val ago = DateUtils.getRelativeTimeSpanString(list.updatedAtMillis, state.nowMillis, DateUtils.DAY_IN_MILLIS).toString()
        AdminListRow(
            title = list.shownTitle(),
            line = "${byline(list)} · $ago",
            list = list,
            trailing = { ListMenuButton(list.target(), menu) },
            onClick = { menu.onOpen(list.id) },
            modifier = Modifier.testTag(CommunityAdminTags.fresh(list.id)),
        )
        HorizontalDivider()
    }
    if (state.fresh.size < FRESH_ROW) {
        item(key = "new-empty") {
            Text(
                stringResource(R.string.admin_top_new_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 12.dp),
            )
        }
    }
}

/** «Kept out of New»: each with ↺, which puts it back in New or on the home page. */
private fun LazyListScope.keptOutBlock(kept: List<StaffListRow>, menu: ListMenuCalls) {
    if (kept.isEmpty()) return
    item(key = "kept-out") {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp, end = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.admin_top_kept_out), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            kept.forEach { row ->
                val title = row.list?.shownTitle() ?: row.title
                val putBack = stringResource(R.string.admin_top_put_back, title)
                AssistChip(
                    onClick = {
                        val change = if (row.marks.offHome) MarksChange(offHome = false) else MarksChange(offNew = false)
                        menu.onMark(MarkTarget(row.id, title, row.marks), change)
                    },
                    label = { Text(if (row.marks.offHome) stringResource(R.string.admin_top_off_home_chip, title) else title) },
                    trailingIcon = { RestoreIcon(18.dp, MaterialTheme.colorScheme.onSurfaceVariant) },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.heightIn(min = 48.dp).testTag(CommunityAdminTags.keptOut(row.id)).semantics { contentDescription = putBack },
                )
            }
        }
    }
}

private fun LazyListScope.popularBlock(popular: List<PublishedListSummary>, calls: TopOfFeedCalls) {
    item(key = "popular-heading") {
        BlockHeading(
            title = stringResource(R.string.admin_top_popular),
            end = { TextButton(onClick = calls.onStats) { Text(stringResource(R.string.admin_top_stats_link)) } },
        )
    }
    items(popular.take(POPULAR_SHOWN), key = { "popular-${it.id}" }) { list ->
        AdminListRow(
            title = list.shownTitle(),
            line = byline(list),
            list = list,
            trailing = { ListMenuButton(list.target(), calls.menu) },
            onClick = { calls.menu.onOpen(list.id) },
        )
        HorizontalDivider()
    }
}

/** The author, or House for the app's own. */
@Composable
internal fun byline(list: PublishedListSummary): String =
    if (list.editorial) stringResource(R.string.admin_house) else shownName(list.authorName)

/** A list read by people carries no marks: it is in the feed, so neither out of New nor off the home page. */
internal fun PublishedListSummary.target() = MarkTarget(id, title, ListMarks(staffPick = staffPick, house = editorial))

private const val POPULAR_SHOWN = 6

/** Room under the last row for «As people see it». */
private val PREVIEW_BUTTON_ROOM = 96.dp
