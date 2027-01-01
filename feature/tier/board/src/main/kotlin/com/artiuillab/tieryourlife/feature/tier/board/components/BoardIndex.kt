package com.artiuillab.tieryourlife.feature.tier.board.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.ColumnAlignedTopBar
import com.artiuillab.tieryourlife.core.theme.layout.statusBarRoom
import com.artiuillab.tieryourlife.core.theme.layout.systemBarsContentPadding
import com.artiuillab.tieryourlife.core.theme.ui.saying
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListSummary
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

val BOARD_INDEX_WIDTH: Dp = 360.dp

/**
 * Every board beside the open one, as text: boards somebody knows by name are
 * found faster by a line of type. The feed gets no such column -- there the
 * picture is the identifier. No chevron: selection is already shown.
 */
@Composable
fun BoardIndex(
    lists: List<TierListSummary>,
    selectedId: Long,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxHeight().width(BOARD_INDEX_WIDTH).testTag(TierDetailTestTags.BOARD_INDEX),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Box {
            Column(Modifier.statusBarRoom()) {
                // Its own bar on its own pane: the board beside it has another.
                ColumnAlignedTopBar(title = stringResource(ThemeR.string.tier_lists_title), compact = false)
                Text(
                    text = pluralStringResource(ThemeR.plurals.tier_lists_count, lists.size, lists.size),
                    modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // Its own scroll: choosing a board must not throw away where
                // somebody scrolled to.
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().selectableGroup(),
                    contentPadding = systemBarsContentPadding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(lists, key = { it.id }) { list ->
                        IndexRow(
                            list = list,
                            selected = list.id == selectedId,
                            onSelect = { onSelect(list.id) },
                        )
                    }
                }
            }
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant),
            )
        }
    }
}

@Composable
private fun IndexRow(list: TierListSummary, selected: Boolean, onSelect: () -> Unit) {
    val ranked = list.rankedCount
    val inPool = list.poolCount

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .selectable(selected = selected, role = Role.Tab, onClick = onSelect)
            .testTag(TierDetailTestTags.indexRow(list.id)),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
    ) {
        Column(
            modifier = if (selected) {
                Modifier
                    .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                    .padding(14.dp)
            } else {
                Modifier.padding(14.dp)
            },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = list.title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge.saying(list.title),
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }
            Text(
                text = stringResource(
                    R.string.tier_lists_card_ranked_and_in_pool,
                    pluralStringResource(ThemeR.plurals.tier_lists_ranked_count, ranked, ranked),
                    pluralStringResource(R.plurals.tier_lists_in_pool_count, inPool, inPool),
                ),
                modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            TierRibbon(list.tiers)
        }
    }
}
