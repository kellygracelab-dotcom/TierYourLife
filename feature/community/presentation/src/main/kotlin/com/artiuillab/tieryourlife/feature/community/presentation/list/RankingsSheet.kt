package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.AdaptiveSheet
import com.artiuillab.tieryourlife.core.theme.ui.AppMark
import com.artiuillab.tieryourlife.core.theme.ui.CheckIcon
import com.artiuillab.tieryourlife.core.theme.ui.ThumbUpIcon
import com.artiuillab.tieryourlife.feature.community.domain.model.Ranking
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.components.AuthorFace
import com.artiuillab.tieryourlife.feature.community.presentation.components.CommunityTestTags
import com.artiuillab.tieryourlife.feature.community.presentation.components.shownName
import com.artiuillab.tieryourlife.feature.community.presentation.feed.components.Day
import com.artiuillab.tieryourlife.feature.community.presentation.feed.components.dayOf
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

private const val LOAD_MORE_ROWS_AHEAD = 3

/**
 * The people who placed this list's cards their own way: the author first,
 * then the most liked, newer first among equals, this reader in their place.
 * A thumb up on anyone else's; how many liked it is never shown. Choosing one
 * fills the left half of the switch with their placing. The check is on the
 * placing the board shows: the author's, a chosen one, or on Mine the reader's
 * own row when it is among them. An author who placed nothing has no row: their
 * half is empty (Designer, 20.11), and with nobody else's either, the sheet says so.
 */
@Composable
internal fun RankingsSheet(
    state: CommunityListUiState.Success,
    onDismiss: () -> Unit,
    onChoose: (Ranking?) -> Unit,
    onLoadMore: () -> Unit,
    onWithdraw: () -> Unit,
    onShowMine: () -> Unit = {},
    onLike: (Ranking) -> Unit = {},
    /** Reads the rankings again after a read that failed. */
    onRetry: () -> Unit = {},
    /** Somebody else's placing reported on a long press; null where nothing can be reported. */
    onReport: ((Ranking) -> Unit)? = null,
    /** What the page has to say while the sheet covers it, a guest's Like answered first of all. */
    snackbars: SnackbarHostState? = null,
) {
    AdaptiveSheet(onDismiss = onDismiss, modifier = Modifier.testTag(CommunityListTestTags.RANKINGS_SHEET)) {
        RankingsHeading(nobodyYet = state.nobodyRankedYet)

        val listState = rememberLazyListState()
        val shown = state.rankings.size
        LaunchedEffect(listState, shown, state.moreRankings) {
            if (!state.moreRankings) return@LaunchedEffect
            snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
                .collect { lastVisible -> if (lastVisible >= shown - LOAD_MORE_ROWS_AHEAD) onLoadMore() }
        }
        LazyColumn(state = listState, modifier = Modifier.weight(1f, fill = false)) {
            if (!state.own && (state.canShowRanking || state.rankingShown)) item(key = "my-public-ranking") {
                PublicRankingActions(state, onShowMine, onWithdraw)
            }
            if (state.knowsTheirs) {
                item(key = "author") {
                    AuthorRankingRow(state, onChoose = { onChoose(null) })
                    // The readers' rankings below, as many as the count says.
                    if (state.rankings.isNotEmpty()) HorizontalDivider(Modifier.padding(horizontal = 20.dp))
                }
            }
            items(state.rankings, key = { it.uid }) { ranking ->
                ReaderRankingRow(state, ranking, onChoose = { onChoose(ranking) }, onLike = { onLike(ranking) }, onReport = onReport)
            }
            if (state.rankingsReadFailed) item(key = "read-failed") { ReadFailed(onRetry) }
            if (state.rankingsLoading) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
        }
        snackbars?.let { SnackbarHost(it) }
    }
}

@Composable
private fun ReaderRankingRow(
    state: CommunityListUiState.Success,
    ranking: Ranking,
    onChoose: () -> Unit,
    onLike: () -> Unit,
    onReport: ((Ranking) -> Unit)?,
) {
    RankingRow(
        name = if (ranking.mine) stringResource(R.string.community_ranking_you) else shownName(ranking.authorName),
        photoUrl = ranking.authorPhotoUrl,
        note = whenPlaced(ranking.updatedAtMillis),
        selected = onBoard(state, ranking),
        onClick = onChoose,
        onLongClick = onReport?.takeUnless { ranking.mine }?.let { report -> { report(ranking) } },
        modifier = Modifier.testTag(CommunityListTestTags.ranking(ranking.uid)),
        trailing = if (ranking.mine) {
            null
        } else {
            { LikeButton(liked = ranking.likedByMe, onToggle = onLike, tag = CommunityListTestTags.like(ranking.uid)) }
        },
    )
}

@Composable
private fun PublicRankingActions(state: CommunityListUiState.Success, onShowMine: () -> Unit, onWithdraw: () -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp)) {
        if (state.rankingShown) Text(stringResource(R.string.community_ranking_shown))
        Text(stringResource(R.string.reader_public_visibility), style = MaterialTheme.typography.bodySmall)
        // Update only once it changed since it was shown (Designer, reader brief 09.12).
        val label = when {
            !state.signedIn -> R.string.community_sign_in_to_show_ranking
            state.rankingShown -> R.string.community_update_in_rankings.takeIf { state.rankingBehind }
            else -> ThemeR.string.ranking_offer_show
        }
        if (state.canShowRanking && label != null) TextButton(
            onClick = onShowMine,
            enabled = !state.sendingRanking && !state.arriving,
            modifier = Modifier.testTag(CommunityTestTags.ACTION_SHOW_RANKING),
        ) {
            Text(stringResource(label))
        }
        if (state.signedIn && state.rankingShown) TextButton(
            onClick = onWithdraw,
            modifier = Modifier.testTag(CommunityTestTags.ACTION_REMOVE_RANKING),
        ) { Text(stringResource(R.string.community_remove_from_rankings)) }
    }
}

@Composable
private fun LikeButton(liked: Boolean, onToggle: () -> Unit, tag: String) {
    val label = stringResource(R.string.community_ranking_like)
    IconToggleButton(
        checked = liked,
        onCheckedChange = { onToggle() },
        modifier = Modifier.testTag(tag).semantics { contentDescription = label },
    ) {
        ThumbUpIcon(
            iconSize = 22.dp,
            color = if (liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            filled = liked,
        )
    }
}

/** The rankings did not load: said where they would be, read out as it comes, with a way to read them again. */
@Composable
private fun ReadFailed(onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .testTag(CommunityListTestTags.RANKINGS_READ_FAILED)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.community_rankings_read_failed),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onRetry, modifier = Modifier.testTag(CommunityListTestTags.RANKINGS_RETRY)) {
            Text(stringResource(R.string.explore_try_again))
        }
    }
}

/** The author's pinned arrangement is separate from the participant count. */
private val CommunityListUiState.Success.nobodyRankedYet: Boolean
    get() = rankingCount == 0 && rankings.isEmpty() && !rankingsLoading && !rankingsReadFailed

@Composable
private fun RankingsHeading(nobodyYet: Boolean) {
    Text(
        text = stringResource(R.string.community_rankings_title),
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        style = MaterialTheme.typography.titleMedium,
    )
    Text(
        text = stringResource(if (nobodyYet) R.string.reader_empty_rankings else R.string.community_rankings_body),
        modifier = Modifier
            .padding(start = 20.dp, end = 20.dp, bottom = if (nobodyYet) 24.dp else 8.dp)
            .then(if (nobodyYet) Modifier.testTag(CommunityListTestTags.RANKINGS_EMPTY) else Modifier),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun AuthorRankingRow(state: CommunityListUiState.Success, onChoose: () -> Unit) {
    RankingRow(
        name = authorRowName(state),
        photoUrl = state.authorPhotoUrl,
        note = stringResource(R.string.community_ranking_author),
        selected = onBoard(state, ranking = null),
        onClick = onChoose,
        modifier = Modifier.testTag(CommunityListTestTags.RANKING_AUTHOR),
        face = if (state.editorial) ({ AppMark(size = 36.dp) }) else null,
    )
}

/** The author's row by name: the app's own lists are the app's, never "Someone"; somebody's anonymous one stays so. */
@Composable
private fun authorRowName(state: CommunityListUiState.Success): String = when {
    state.editorial -> stringResource(ThemeR.string.app_name_display)
    else -> shownName(state.authorName)
}

/** Whether [ranking] (the author's when null) is the placing on the board now. */
private fun onBoard(state: CommunityListUiState.Success, ranking: Ranking?): Boolean = when {
    state.showing == Showing.Mine -> ranking?.mine == true
    ranking == null -> state.chosenRanking == null
    else -> state.chosenRanking?.uid == ranking.uid
}

@Composable
private fun RankingRow(
    name: String,
    photoUrl: String?,
    note: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    face: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics { this.selected = selected }
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                onLongClickLabel = if (onLongClick != null) stringResource(R.string.report_ranking) else null,
            )
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (face != null) face() else AuthorFace(photoUrl = photoUrl, name = name, size = 36.dp)
        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailing != null) trailing()
        if (selected) CheckIcon(iconSize = 22.dp, color = MaterialTheme.colorScheme.primary)
    }
}

/** When a placing was last sent, the way the feed says days. */
@Composable
private fun whenPlaced(millis: Long): String = when (val day = dayOf(millis, LocalDate.now(), ZoneId.systemDefault())) {
    Day.Today -> stringResource(R.string.community_day_today)
    Day.Yesterday -> stringResource(R.string.community_day_yesterday)
    is Day.On -> day.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
}
