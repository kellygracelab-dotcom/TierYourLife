package com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.layout.atMost
import com.artiuillab.tieryourlife.core.theme.type.TierYourLifeType
import com.artiuillab.tieryourlife.feature.tier.domain.model.CatalogueItem
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.CatalogueSearchTestTags
import com.artiuillab.tieryourlife.feature.tier.presentation.catalogue.MoreHeld

private const val LOAD_MORE_ROWS_AHEAD = 5

@Composable
internal fun ResultsList(
    items: List<CatalogueItem>,
    selectedIds: Set<String>,
    selectedTint: Color,
    onToggle: (CatalogueItem) -> Unit,
    loadingMore: Boolean = false,
    onNearEnd: () -> Unit = {},
    moreHeld: MoreHeld? = null,
    onRetryMore: () -> Unit = {},
) {
    val listState = rememberLazyListState()

    LaunchedEffect(listState, items.size) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .collect { lastVisible ->
                if (lastVisible >= items.size - LOAD_MORE_ROWS_AHEAD) onNearEnd()
            }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.testTag(CatalogueSearchTestTags.ITEM_SEARCH_RESULTS_LIST),
    ) {
        items(items, key = { it.id }) { item ->
            val isSelected = item.id in selectedIds
            val background = if (isSelected) selectedTint else Color.Transparent
            // The tint and the tap belong to the whole strip, so they stay full
            // width -- it is the poster, the title and the tick that have to keep
            // within one glance of each other.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(background)
                    .selectable(selected = isSelected, onClick = { onToggle(item) })
                    .testTag(CatalogueSearchTestTags.itemSearchResult(item.id)),
                contentAlignment = Alignment.TopCenter,
            ) {
                Row(
                    modifier = Modifier
                        .atMost(ContentWidth.Reading)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Thumbnail(item.thumbUrl, item.imageUrl, item.title)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 16.dp, end = 16.dp),
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        listOfNotNull(kindName(item.kind), item.subtitle).joinToString(" · ").takeIf { it.isNotEmpty() }?.let { line ->
                            Text(
                                text = line,
                                style = TierYourLifeType.current.supportingLabel,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        item.shortCredit()?.let { PictureCredit(it) }
                    }
                    SelectionCheckbox(isSelected = isSelected)
                }
            }
        }

        if (loadingMore) {
            item(key = CatalogueSearchTestTags.ITEM_SEARCH_LOADING_MORE) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(CatalogueSearchTestTags.ITEM_SEARCH_LOADING_MORE)
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
            }
        }
        moreHeld?.let { held -> item(key = CatalogueSearchTestTags.ITEM_SEARCH_MORE_HELD) { MoreHeldLine(held, onRetryMore) } }
    }
}

/**
 * A poster, or the space one would have taken.
 *
 * Whole subjects have no free picture anywhere -- a game's cover, a book's
 * jacket, an album's sleeve -- and those results are worth showing anyway. An
 * empty frame keeps the titles in one column instead of letting every
 * illustrated row start further right than the ones without.
 */
@Composable
private fun Thumbnail(thumbUrl: String?, imageUrl: String?, title: String) {
    val shape = RoundedCornerShape(6.dp)
    val modifier = Modifier
        .size(width = THUMBNAIL_WIDTH, height = THUMBNAIL_HEIGHT)
        .clip(shape)
    // The small copy at the thumbnail's size: the original was up to 7 MB for a 44-dp poster.
    val picture = pictureFor(thumbUrl, imageUrl, with(LocalDensity.current) { THUMBNAIL_WIDTH.roundToPx() })
    if (picture == null) {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
    } else {
        SearchPicture(model = picture, original = imageUrl ?: picture, contentDescription = title, modifier = modifier)
    }
}

private val THUMBNAIL_WIDTH = 44.dp
private val THUMBNAIL_HEIGHT = 64.dp
