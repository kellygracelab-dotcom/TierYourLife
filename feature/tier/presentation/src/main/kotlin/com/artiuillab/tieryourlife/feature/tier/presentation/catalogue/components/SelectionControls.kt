package com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.ui.CheckIcon
import com.artiuillab.tieryourlife.feature.tier.presentation.R
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.CatalogueSearchTestTags

@Composable
internal fun SelectionCheckbox(isSelected: Boolean) {
    val outline = MaterialTheme.colorScheme.outline
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(RoundedCornerShape(4.dp))
            .then(
                if (isSelected) {
                    Modifier.background(primary)
                } else {
                    Modifier.border(2.dp, outline, RoundedCornerShape(4.dp))
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (isSelected) {
            CheckIcon(18.dp, onPrimary)
        }
    }
}

/**
 * The bar says what its button will do: put in what is picked, or the typed name as a card without a picture
 * (UX review 23.12, item 5), or, with neither, close the window after the cards that went in (item 14).
 */
@Composable
internal fun AddBar(
    name: String?,
    selected: Int,
    added: List<String>,
    fill: Color,
    onAddSelected: () -> Unit,
    onAddName: (String) -> Unit,
    onDone: () -> Unit,
) {
    when {
        selected > 0 -> BottomBar(
            title = pluralStringResource(R.plurals.item_search_selected_count, selected, selected),
            button = pluralStringResource(R.plurals.item_search_add_button, selected, selected),
            fill = fill,
            onClick = onAddSelected,
        )
        name != null -> BottomBar(
            title = stringResource(R.string.item_search_name_quoted, name),
            line = stringResource(R.string.item_search_name_only),
            // Read whole: it says the card will have no picture.
            lineRows = 2,
            button = stringResource(R.string.item_search_add_name),
            fill = fill,
            onClick = { onAddName(name) },
        )
        added.isNotEmpty() -> BottomBar(
            title = pluralStringResource(R.plurals.add_sheet_added, added.size, added.size),
            line = added.filter { it.isNotBlank() }.joinToString().takeIf { it.isNotEmpty() },
            button = stringResource(R.string.cover_picker_done),
            fill = fill,
            onClick = onDone,
        )
        else -> BottomBar(
            title = stringResource(R.string.item_search_selected_none),
            button = stringResource(R.string.item_search_add_disabled),
            fill = fill,
            onClick = null,
        )
    }
}

@Composable
private fun BottomBar(title: String, button: String, fill: Color, onClick: (() -> Unit)?, line: String? = null, lineRows: Int = 1) {
    Column(modifier = Modifier.testTag(CatalogueSearchTestTags.ITEM_SEARCH_BOTTOM_BAR)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(fill)
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }) {
                Text(
                    text = title,
                    style = if (line == null) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleSmall,
                    color = if (line == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag(CatalogueSearchTestTags.ITEM_SEARCH_SELECTED_COUNT),
                )
                if (line != null) {
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = lineRows,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Button(
                onClick = { onClick?.invoke() },
                enabled = onClick != null,
                modifier = Modifier.testTag(CatalogueSearchTestTags.ITEM_SEARCH_CONFIRM),
            ) { Text(button) }
        }
    }
}
