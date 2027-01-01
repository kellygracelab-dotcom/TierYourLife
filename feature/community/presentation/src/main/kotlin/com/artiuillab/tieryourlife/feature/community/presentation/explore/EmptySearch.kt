package com.artiuillab.tieryourlife.feature.community.presentation.explore

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.core.theme.ui.PlusIcon
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.Locale
import javax.inject.Inject

/** «Make “Sneakers”» under a search that found nothing: a list of one's own under that name. */
@HiltViewModel
class MakeSearchedListViewModel @Inject constructor(private val repository: TierRepository) : ViewModel() {
    private var making: Job? = null

    /** Two quick taps make one list. */
    fun make(title: String, onMade: (Long) -> Unit) {
        if (making?.isActive == true) return
        making = viewModelScope.launch {
            runSuspendCatching { repository.createTierList(title, emptyList()) }
                .onSuccess(onMade)
                .onFailure { Timber.w(it, "Making the searched list failed") }
        }
    }
}

/** What was typed as a list's name: no spaces around it, and a capital first. */
internal fun searchedTitle(query: String, locale: Locale): String =
    query.trim().take(LIST_TITLE_MAX_LENGTH).trimEnd().replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }

/** Nothing found in a search everywhere (UX review 23.12, item 11): make it, be told when it is made, or look at what is popular. */
internal fun LazyGridScope.emptySearchItems(query: String, browse: SearchBrowse, cards: CardActions) {
    item(key = "nothing", span = { GridItemSpan(maxLineSpan) }) { MakeSearchedList(query, browse.onMake) }
    if (browse.lists.isEmpty()) return
    item(key = "popular-heading", span = { GridItemSpan(maxLineSpan) }) {
        SearchHeading(stringResource(R.string.search_popular_now), Modifier.padding(top = 16.dp))
    }
    items(browse.lists, key = { "popular-" + it.id }) { summary ->
        FeedCard(summary = summary, onClick = { cards.onOpen(summary) }, onLongClick = { cards.onLongPress(summary) })
    }
    igdbFoot()
}

@Composable
private fun MakeSearchedList(query: String, onMake: (String) -> Unit) {
    val title = searchedTitle(query, LocalConfiguration.current.locales[0])
    Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Text(
            stringResource(R.string.search_no_lists_yet, query.trim()),
            modifier = Modifier.testTag(ExploreTestTags.SEARCH_NOTHING),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.search_be_first),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { onMake(title) },
            modifier = Modifier
                .widthIn(max = EMPTY_SEARCH_BUTTON)
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag(ExploreTestTags.MAKE_SEARCHED),
        ) {
            PlusIcon(18.dp, LocalContentColor.current)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.search_make_list, title), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        LocalNotifyMe.current?.let { NotifyMeBlock(query, it) }
    }
}

internal val EMPTY_SEARCH_BUTTON = 420.dp

/** As many popular lists as an empty search shows under itself. */
internal const val POPULAR_UNDER_SEARCH = 6

/** As long as a list's name may be where it is typed. */
private const val LIST_TITLE_MAX_LENGTH = 80
