package com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.layout.atMost
import com.artiuillab.tieryourlife.core.theme.ui.ClearIcon
import com.artiuillab.tieryourlife.core.theme.ui.DeleteOutlineIcon
import com.artiuillab.tieryourlife.core.theme.ui.HomeIconButton
import com.artiuillab.tieryourlife.core.theme.ui.StarIcon
import com.artiuillab.tieryourlife.feature.tier.presentation.R
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.TierListsTestTags
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

@Composable
internal fun HomeHeader(totalListCount: Int, rankedCount: Int, publicCount: Int = 0) {
    // The first line of the boards' own column, so it starts where they start.
    if (totalListCount > 0) {
        Text(
            text = homeSummary(totalListCount, rankedCount, publicCount),
            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp).testTag(TierListsTestTags.SUMMARY),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The counts the header says, also said in the bar where the window has no room for a line of their own. */
@Composable
internal fun homeSummary(totalListCount: Int, rankedCount: Int, publicCount: Int = 0): String {
    val lists = pluralStringResource(ThemeR.plurals.tier_lists_count, totalListCount, totalListCount)
    // "Private" only while it is true of every one; once some are out, how many.
    return if (publicCount > 0) {
        stringResource(R.string.tier_lists_summary_public, lists, pluralStringResource(R.plurals.tier_lists_public_count, publicCount, publicCount))
    } else {
        stringResource(
            R.string.tier_lists_summary,
            lists,
            pluralStringResource(ThemeR.plurals.tier_lists_ranked_count, rankedCount, rankedCount),
            stringResource(R.string.tier_lists_private),
        )
    }
}

@Composable
internal fun SelectionTopBar(
    count: Int,
    /** Every ticked list a favourite already: the star then takes them all out. */
    allFavourites: Boolean,
    onFavourite: () -> Unit,
    onClose: () -> Unit,
    onDelete: () -> Unit,
    /** One list ticked: its name can be typed over where it stands. */
    onRename: (() -> Unit)? = null,
) {
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
        contentAlignment = Alignment.TopCenter,
    ) {
        Row(
            modifier = Modifier
                .atMost(ContentWidth.Board)
                .height(56.dp)
                .padding(horizontal = 4.dp)
                .testTag(TierListsTestTags.SELECTION_BAR),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HomeIconButton(
                stringResource(R.string.cd_close_selection),
                onClose,
                TierListsTestTags.SELECTION_CLOSE,
            ) { ClearIcon(24.dp, onSurfaceVariant) }
            Text(
                text = pluralStringResource(R.plurals.selection_count, count, count),
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (onRename != null) {
                TextButton(onClick = onRename, modifier = Modifier.testTag(TierListsTestTags.SELECTION_RENAME)) {
                    Text(stringResource(R.string.lists_rename), maxLines = 1)
                }
            }
            HomeIconButton(
                stringResource(if (allFavourites) R.string.lists_favourite_remove else R.string.lists_favourite_add),
                onFavourite,
                TierListsTestTags.SELECTION_FAVOURITE,
            ) { StarIcon(on = allFavourites, colorOverride = onSurfaceVariant.takeUnless { allFavourites }) }
            val deleteDescription = stringResource(
                R.string.cd_delete_selected,
                pluralStringResource(ThemeR.plurals.tier_lists_count, count, count),
            )
            HomeIconButton(deleteDescription, onDelete, TierListsTestTags.SELECTION_DELETE) {
                DeleteOutlineIcon(24.dp, onSurfaceVariant)
            }
        }
    }
}
