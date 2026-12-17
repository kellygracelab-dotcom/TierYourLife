package com.artiuillab.tieryourlife.feature.community.presentation.moderation.community

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.artiuillab.tieryourlife.core.theme.ui.ClearIcon
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.components.shownTitle
import com.artiuillab.tieryourlife.feature.community.presentation.explore.FeedCard

/** «Add a list»: what was found, and pinning one of it to the top. */
internal class AddingCalls(
    val found: Found,
    val onFind: (String) -> Unit,
    val onPin: (MarkTarget) -> Unit,
)

/** Add a list: a search under Featured by name or link, as the website's; a tap pins the list for a week. */
internal fun LazyListScope.addingBlock(query: String, adding: AddingCalls, onQuery: (String) -> Unit, onPicked: () -> Unit) {
    item(key = "add-field") {
        OutlinedTextField(
            value = query,
            onValueChange = onQuery,
            label = { Text(stringResource(R.string.admin_top_add_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(end = 12.dp, bottom = 4.dp).testTag(CommunityAdminTags.ADD_FIELD),
        )
    }
    when (val found = adding.found) {
        Found.Idle -> Unit
        Found.Busy -> item(key = "add-busy") {
            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        Found.Failed -> item(key = "add-failed") {
            Text(stringResource(R.string.admin_action_failed), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp))
        }
        is Found.Lists -> if (found.lists.isEmpty()) {
            item(key = "add-nothing") {
                Text(stringResource(R.string.admin_top_add_nothing), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
            }
        } else {
            items(found.lists.take(ADD_RESULTS), key = { "add-${it.id}" }) { list ->
                AdminListRow(
                    title = list.shownTitle(),
                    line = byline(list),
                    list = list,
                    onClick = {
                        onPicked()
                        adding.onPin(list.target())
                    },
                    modifier = Modifier.testTag(CommunityAdminTags.addResult(list.id)),
                )
            }
        }
    }
}

/**
 * The first screen as people get it: Featured, New, then Popular, as tiles
 * in two columns (BRIEF v2: the phone's full-screen preview).
 */
@Composable
internal fun AsPeopleSeeIt(state: TopOfFeedState.Ready, onClose: () -> Unit) {
    val featured = (state.featured as? FeaturedPart.Ready)?.lists?.entries.orEmpty()
        .filter { it.shown && it.inForce(state.nowMillis) }
        .mapNotNull { entry -> entry.list?.copy(featured = true) }
    val featuredIds = featured.mapTo(HashSet()) { it.id }
    val fresh = state.fresh.filterNot { it.id in featuredIds }
    val popular = state.popular.filterNot { it.id in featuredIds }.take(POPULAR_IN_PREVIEW)
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().testTag(CommunityAdminTags.PREVIEW), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) { ClearIcon(24.dp, MaterialTheme.colorScheme.onSurface) }
                    Text(stringResource(R.string.admin_top_as_people_see_it), style = MaterialTheme.typography.titleLarge)
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    tiles(featured, fresh = false)
                    tiles(fresh, fresh = true)
                    tiles(popular, fresh = false)
                    if (featured.isEmpty() && fresh.isEmpty() && popular.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(stringResource(R.string.admin_top_new_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

private fun LazyGridScope.tiles(lists: List<PublishedListSummary>, fresh: Boolean) {
    items(lists, key = { "${if (fresh) "new" else "list"}-${it.id}" }) { list ->
        FeedCard(summary = list, onClick = {}, onLongClick = {}, fresh = fresh)
    }
}

internal const val SEARCH_DELAY_MILLIS = 300L
private const val ADD_RESULTS = 6
private const val POPULAR_IN_PREVIEW = 6
