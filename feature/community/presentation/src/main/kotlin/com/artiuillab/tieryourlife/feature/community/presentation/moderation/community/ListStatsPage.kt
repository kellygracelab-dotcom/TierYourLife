package com.artiuillab.tieryourlife.feature.community.presentation.moderation.community

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.color.TierYourLifeMedia
import com.artiuillab.tieryourlife.core.theme.ui.BackIcon
import com.artiuillab.tieryourlife.feature.community.domain.model.ListDay
import com.artiuillab.tieryourlife.feature.community.domain.model.ListFigures
import com.artiuillab.tieryourlife.feature.community.domain.model.ListMarks
import com.artiuillab.tieryourlife.feature.community.domain.model.PlaceChange
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.components.shownTitle
import com.artiuillab.tieryourlife.feature.community.presentation.moderation.Message
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

/**
 * One list's page in List stats (BRIEF v2, after-4): four numbers for the
 * period, then ninety days as bars, with bands where it stood in New or on top.
 */
@Composable
internal fun ListStatsPage(state: ListStatsState, menu: ListMenuCalls, onBack: () -> Unit, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val opened = state.opened ?: return
    val detail = state.detail
    val row = detail?.row ?: opened.row
    val figures = detail?.figures ?: opened.figures
    val title = row.list?.shownTitle() ?: row.title
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).testTag(CommunityAdminTags.STATS_PAGE),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag(CommunityAdminTags.STATS_BACK)) { BackIcon() }
            Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (row.list != null) ListMenuButton(MarkTarget(row.id, title, row.marks), menu)
        }
        PageFigures(figures, row.marks)
        when {
            detail != null -> DaysChart(detail.days)
            state.detailFailed -> Message(
                title = stringResource(R.string.admin_community_load_failed),
                body = stringResource(R.string.home_community_failed_body),
                action = stringResource(ThemeR.string.action_try_again),
                onAction = onRetry,
            )
            else -> Box(Modifier.fillMaxWidth().height(CHART_HEIGHT), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        if (row.list != null) {
            OutlinedButton(onClick = { menu.onOpen(row.id) }, modifier = Modifier.padding(bottom = 24.dp)) {
                Text(stringResource(R.string.admin_menu_open))
            }
        }
    }
}

@Composable
private fun PageFigures(figures: ListFigures, marks: ListMarks) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FigureCard(stringResource(R.string.admin_stats_col_opened), figures.opened.toString(), figures.previousOpened?.let { figures.opened - it }, null)
        FigureCard(stringResource(R.string.admin_stats_col_took), figures.took.toString(), figures.previousTook?.let { figures.took - it }, null)
        FigureCard(stringResource(R.string.admin_stats_col_share), shareText(figures.share), null, null)
        FigureCard(stringResource(R.string.admin_stats_col_score), scoreText(marks), null, placeBefore(marks.popularPlace, figures.placeChange))
    }
}

@Composable
private fun scoreText(marks: ListMarks): String {
    val score = marks.popularScore?.toString() ?: "—"
    return marks.popularPlace?.let { "$score · #$it" } ?: score
}

/** «from #14»: where it stood at the end of the period before, when it moved. */
@Composable
private fun placeBefore(place: Int?, change: PlaceChange): String? {
    val moved = change as? PlaceChange.Moved ?: return null
    if (place == null || moved.by == 0) return null
    return stringResource(R.string.admin_stats_from_place, place + moved.by)
}

/** Opened in blue with Took it over it in green; light-blue bands for New, yellow for Featured. */
@Composable
private fun DaysChart(days: List<ListDay>) {
    val opened = MaterialTheme.colorScheme.primary
    val took = UP
    val newBand = opened.copy(alpha = BAND_ALPHA)
    val featuredBand = TierYourLifeMedia.current.caution.copy(alpha = BAND_ALPHA)
    val top = (days.maxOfOrNull { it.opened } ?: 0).coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(Modifier.fillMaxWidth().height(CHART_HEIGHT).testTag(CommunityAdminTags.CHART)) {
            if (days.isEmpty()) return@Canvas
            val slot = size.width / days.size
            val bar = (slot * BAR_SHARE).coerceAtLeast(1f)
            days.forEachIndexed { index, day ->
                val x = index * slot
                if (day.featured) drawRect(featuredBand, Offset(x, 0f), Size(slot, size.height))
                if (day.inNew) drawRect(newBand, Offset(x, 0f), Size(slot, size.height))
                val openedHeight = size.height * day.opened / top
                val tookHeight = size.height * day.took.coerceAtMost(day.opened) / top
                val left = x + (slot - bar) / 2
                drawRect(opened, Offset(left, size.height - openedHeight), Size(bar, openedHeight))
                drawRect(took, Offset(left, size.height - tookHeight), Size(bar, tookHeight))
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Legend(opened, stringResource(R.string.admin_stats_col_opened))
            Legend(took, stringResource(R.string.admin_stats_col_took))
            Legend(newBand, stringResource(R.string.admin_stats_in_new))
            Legend(featuredBand, stringResource(R.string.admin_top_featured))
        }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(10.dp).background(color, if (color.alpha < 1f) RoundedCornerShape(2.dp) else CircleShape))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val CHART_HEIGHT = 160.dp
private const val BAND_ALPHA = 0.18f
private const val BAR_SHARE = 0.7f
