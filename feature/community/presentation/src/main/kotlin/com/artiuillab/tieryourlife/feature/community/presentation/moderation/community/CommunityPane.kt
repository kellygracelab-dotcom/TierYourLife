package com.artiuillab.tieryourlife.feature.community.presentation.moderation.community

import android.content.Context
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artiuillab.tieryourlife.core.theme.ui.VisibilityIcon
import com.artiuillab.tieryourlife.feature.community.presentation.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withTimeoutOrNull

/** The tabs of the Community pane, in the website's order. */
enum class CommunityTab(val title: Int) {
    TopOfFeed(R.string.admin_tab_top_of_feed),
    Pictures(R.string.admin_tab_pictures),
    ListStats(R.string.admin_tab_list_stats),
}

/**
 * Admin's Community pane (BRIEF v2, section 1): what the home page puts first,
 * and how each list does. Its models are made only once the pane is opened.
 */
@Composable
internal fun CommunityPane(owner: Boolean, refresh: Int, onOpenList: (String) -> Unit) {
    val top: TopOfFeedViewModel = hiltViewModel()
    val stats: ListStatsViewModel = hiltViewModel()
    val pictures: PicturesViewModel = hiltViewModel()
    val topState by top.state.collectAsStateWithLifecycle()
    val found by top.found.collectAsStateWithLifecycle()
    val statsState by stats.state.collectAsStateWithLifecycle()
    val picturesState by pictures.state.collectAsStateWithLifecycle()
    val window by pictures.window.window.collectAsStateWithLifecycle()
    LaunchedEffect(refresh) {
        if (refresh > 0) {
            top.load()
            stats.reload()
            if (picturesState !is PicturesState.Loading) pictures.load()
        }
    }
    val menu = ListMenuCalls(onMark = top.marking::mark, onPin = if (owner) top.marking::pin else null, onOpen = onOpenList)
    val statsMenu = ListMenuCalls(
        onMark = stats.marking::mark,
        onPin = if (owner) stats.marking::pin else null,
        onOpen = onOpenList,
    )
    var tab by rememberSaveable { mutableStateOf(CommunityTab.TopOfFeed) }
    // Pictures is read the first time it is opened, and again each time after.
    LaunchedEffect(tab) {
        if (tab == CommunityTab.Pictures) pictures.load()
    }
    CommunityPaneContent(
        tab = tab,
        // A mark set on one tab shows on the other once it is opened again.
        onTab = {
            tab = it
            when (it) {
                CommunityTab.TopOfFeed -> top.load()
                CommunityTab.ListStats -> stats.reload()
                CommunityTab.Pictures -> Unit
            }
        },
        top = topState,
        stats = statsState,
        topCalls = TopOfFeedCalls(
            menu = menu,
            onUnfeature = { top.unfeature(it.id, it.list?.title ?: it.id) },
            onFeatureUntil = { entry, until -> top.featureUntil(entry.id, entry.list?.title ?: entry.id, until) },
            onStats = { tab = CommunityTab.ListStats },
            onRetry = top::load,
            adding = AddingCalls(found = found, onFind = top::find, onPin = top.marking::pin),
        ),
        statsCalls = ListStatsCalls(
            onPeriod = stats::period,
            onWho = stats::who,
            onSection = stats::section,
            onMark = stats::mark,
            onSort = stats::sort,
            onMore = stats::more,
            onOpen = stats::open,
            onRetry = stats::reload,
        ),
        statsMenu = statsMenu,
        onCloseStatsPage = stats::close,
        news = remember(top, stats, pictures) { merge(top.news, stats.news, pictures.news) },
        pictures = {
            Pictures(picturesState, owner, PicturesCalls(onChoose = pictures::choose, onEdit = pictures.window::open, onRetry = pictures::load))
        },
    )
    window?.let { open ->
        PictureWindowDialog(
            open,
            PictureWindowCalls(
                onTake = pictures.window::take,
                onMove = pictures.window::move,
                onUseOld = pictures.window::useOld,
                onFind = pictures.window::find,
                onSearch = pictures.window::searchNow,
                onSave = pictures.window::save,
                onClose = pictures.window::close,
            ),
        )
    }
}

@Composable
internal fun CommunityPaneContent(
    tab: CommunityTab,
    onTab: (CommunityTab) -> Unit,
    top: TopOfFeedState,
    stats: ListStatsState,
    topCalls: TopOfFeedCalls,
    statsCalls: ListStatsCalls,
    statsMenu: ListMenuCalls,
    onCloseStatsPage: () -> Unit,
    news: Flow<AdminNews> = emptyFlow(),
    pictures: @Composable () -> Unit = {},
) {
    val snackbar = remember { SnackbarHostState() }
    NewsSnackbar(news, snackbar)
    var preview by rememberSaveable { mutableStateOf(false) }
    val statsPage = tab == CommunityTab.ListStats && stats.opened != null
    BackHandler(enabled = statsPage, onBack = onCloseStatsPage)
    Box(Modifier.fillMaxSize().testTag(CommunityAdminTags.PANE)) {
        if (statsPage) {
            ListStatsPage(stats, statsMenu, onBack = onCloseStatsPage, onRetry = { stats.opened?.let(statsCalls.onOpen) })
        } else {
            Column(Modifier.fillMaxSize()) {
                PrimaryTabRow(selectedTabIndex = tab.ordinal) {
                    CommunityTab.entries.forEach { each ->
                        Tab(
                            selected = tab == each,
                            onClick = { onTab(each) },
                            text = { Text(stringResource(each.title), maxLines = 1) },
                            modifier = Modifier.testTag(CommunityAdminTags.tab(each)),
                        )
                    }
                }
                when (tab) {
                    CommunityTab.TopOfFeed -> TopOfFeed(top, topCalls)
                    CommunityTab.Pictures -> pictures()
                    CommunityTab.ListStats -> ListStats(stats, statsCalls, statsMenu)
                }
            }
            if (tab == CommunityTab.TopOfFeed && top is TopOfFeedState.Ready) {
                ExtendedFloatingActionButton(
                    onClick = { preview = true },
                    icon = { VisibilityIcon(20.dp, MaterialTheme.colorScheme.onPrimaryContainer, off = false) },
                    text = { Text(stringResource(R.string.admin_top_as_people_see_it)) },
                    modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(16.dp).testTag(CommunityAdminTags.PREVIEW_BUTTON),
                )
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
    if (preview && top is TopOfFeedState.Ready) {
        AsPeopleSeeIt(top, onClose = { preview = false })
    }
}

/** Each action said once; with Undo for five seconds when it can be put back. */
@Composable
private fun NewsSnackbar(news: Flow<AdminNews>, snackbar: SnackbarHostState) {
    val resources = LocalResources.current
    val context = LocalContext.current
    val undoLabel = stringResource(R.string.moderation_undo)
    LaunchedEffect(news) {
        news.collect { said ->
            val text = said.date?.let { resources.getString(said.text, said.arg, newsDate(context, it)) }
                ?: said.arg?.let { resources.getString(said.text, it) }
                ?: resources.getString(said.text)
            val undo = said.undo
            if (undo == null) {
                snackbar.showSnackbar(text, duration = SnackbarDuration.Short)
            } else {
                val result = withTimeoutOrNull(UNDO_MILLIS) {
                    snackbar.showSnackbar(text, actionLabel = undoLabel, duration = SnackbarDuration.Indefinite)
                }
                if (result == SnackbarResult.ActionPerformed) undo()
            }
        }
    }
}

/** The brief's five seconds for Undo. */
internal const val UNDO_MILLIS = 5_000L

private fun newsDate(context: Context, millis: Long): String =
    DateUtils.formatDateTime(context, millis, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_NO_YEAR)
