package com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.ui.ChevronDownIcon
import com.artiuillab.tieryourlife.core.theme.ui.ClearIcon
import com.artiuillab.tieryourlife.core.theme.ui.FilterIcon
import com.artiuillab.tieryourlife.core.theme.ui.HomeIconButton
import com.artiuillab.tieryourlife.core.theme.ui.PicturesIcon
import com.artiuillab.tieryourlife.core.theme.ui.RowsIcon
import com.artiuillab.tieryourlife.feature.tier.board.common.sectionLabel
import com.artiuillab.tieryourlife.feature.tier.domain.lists.BoardFilters
import com.artiuillab.tieryourlife.feature.tier.domain.lists.BoardSort
import com.artiuillab.tieryourlife.feature.tier.domain.lists.PublishedFilter
import com.artiuillab.tieryourlife.feature.tier.presentation.R
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.TierListsTestTags
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

private val ROW_HEIGHT = 52.dp

/** Wide enough to show the strip continues, narrow enough not to eat a chip. */
private val FADE_WIDTH = 24.dp

/**
 * The sort is out here and the filters behind a button: a sort is undone at
 * a glance and its value is worth reading; a filter changes what is on
 * screen, which the screen already shows, and the ones that are on come back
 * as chips. Only the chips may scroll out of reach.
 */
@Composable
internal fun BoardControlsRow(
    sort: BoardSort,
    filters: BoardFilters,
    asPictures: Boolean,
    onSelectSort: (BoardSort) -> Unit,
    onOpenFilters: () -> Unit,
    onClearCategory: () -> Unit,
    onClearPublished: () -> Unit,
    onToggleView: () -> Unit,
    modifier: Modifier = Modifier,
    /** The counts at the row's start, where the bar does not say them; the filters that are on then go under it. */
    summary: String? = null,
    horizontalPadding: Dp = 16.dp,
) {
    Column(modifier.fillMaxWidth().padding(horizontal = horizontalPadding).testTag(TierListsTestTags.BOARD_CONTROLS)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = ROW_HEIGHT),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (summary != null) {
                Text(
                    text = summary,
                    modifier = Modifier.weight(1f).padding(end = 8.dp).testTag(TierListsTestTags.SUMMARY),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                SortButton(sort, onSelectSort)
            } else {
                Box(Modifier.weight(1f)) { ControlChips(sort, filters, onSelectSort, onClearCategory, onClearPublished) }
            }
            ViewButtons(filters, asPictures, onOpenFilters, onToggleView)
        }
        if (summary != null && filters.any) {
            Box(Modifier.height(ROW_HEIGHT)) { ControlChips(null, filters, onSelectSort, onClearCategory, onClearPublished) }
        }
    }
}

/** The sort, where nothing else leads the row, and the chips that undo the filters that are on. */
@Composable
private fun ControlChips(
    sort: BoardSort?,
    filters: BoardFilters,
    onSelectSort: (BoardSort) -> Unit,
    onClearCategory: () -> Unit,
    onClearPublished: () -> Unit,
) {
    Box(Modifier.fillMaxHeight()) {
        LazyRow(
            modifier = Modifier.fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (sort != null) item(key = "sort") { SortButton(sort, onSelectSort) }
            items(filters.applied(), key = { it.key }) { applied ->
                AppliedFilterChip(applied, onClearCategory, onClearPublished)
            }
        }
        // Only where something can actually be under it, so the row does
        // not look cut off when there is nothing beyond the edge.
        if (filters.any) {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(FADE_WIDTH)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, MaterialTheme.colorScheme.surface),
                        ),
                    ),
            )
        }
    }
}

@Composable
private fun ViewButtons(filters: BoardFilters, asPictures: Boolean, onOpenFilters: () -> Unit, onToggleView: () -> Unit) {
        HomeIconButton(
            contentDescription = stringResource(R.string.lists_filter),
            onClick = onOpenFilters,
            testTag = TierListsTestTags.BOARD_FILTER_BUTTON,
        ) {
            FilterIcon(on = filters.any)
        }
        HomeIconButton(
            contentDescription = stringResource(
                if (asPictures) {
                    ThemeR.string.tier_lists_content_description_as_rows
                } else {
                    ThemeR.string.tier_lists_content_description_as_pictures
                },
            ),
            onClick = onToggleView,
            testTag = TierListsTestTags.VIEW_TOGGLE,
        ) {
            if (asPictures) RowsIcon() else PicturesIcon()
        }
}

/** The sort's value as words with a chevron, no outline: it reads as part of the line it stands in. */
@Composable
private fun SortButton(sort: BoardSort, onSelectSort: (BoardSort) -> Unit) {
    var open by remember { mutableStateOf(false) }

    Box {
        TextButton(
            onClick = { open = true },
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
            contentPadding = PaddingValues(start = 12.dp, end = 8.dp),
            modifier = Modifier.heightIn(min = 48.dp).testTag(TierListsTestTags.BOARD_SORT),
        ) {
            Text(stringResource(sort.labelRes), style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Spacer(Modifier.width(4.dp))
            ChevronDownIcon()
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            BoardSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(stringResource(option.labelRes)) },
                    onClick = {
                        open = false
                        onSelectSort(option)
                    },
                    modifier = Modifier.testTag(TierListsTestTags.boardSortOption(option)),
                )
            }
        }
    }
}

@Composable
private fun AppliedFilterChip(
    applied: AppliedFilter,
    onClearCategory: () -> Unit,
    onClearPublished: () -> Unit,
) {
    FilterChip(
        selected = true,
        onClick = if (applied.key == CATEGORY_KEY) onClearCategory else onClearPublished,
        label = { Text(applied.label()) },
        trailingIcon = { ClearIcon(18.dp, MaterialTheme.colorScheme.onSecondaryContainer) },
        modifier = Modifier.testTag(TierListsTestTags.appliedFilter(applied.key)),
    )
}

private const val CATEGORY_KEY = "category"
private const val PUBLISHED_KEY = "published"

/** A chip that undoes one filter: a section by its id, or the visibility by its words. */
private data class AppliedFilter(val key: String, val sectionId: String? = null, val labelRes: Int = 0) {
    @Composable
    fun label(): String = sectionId?.let { sectionLabel(it) } ?: stringResource(labelRes)
}

/** The filters that are on, as the chips that undo them. */
private fun BoardFilters.applied(): List<AppliedFilter> = buildList {
    category?.let { add(AppliedFilter(CATEGORY_KEY, sectionId = it)) }
    published?.let {
        add(
            AppliedFilter(
                PUBLISHED_KEY,
                labelRes = if (it == PublishedFilter.Public) R.string.lists_filter_public else R.string.lists_filter_private,
            ),
        )
    }
}

val BoardSort.labelRes: Int
    get() = when (this) {
        BoardSort.Newest -> R.string.lists_sort_newest
        BoardSort.Oldest -> R.string.lists_sort_oldest
    }
