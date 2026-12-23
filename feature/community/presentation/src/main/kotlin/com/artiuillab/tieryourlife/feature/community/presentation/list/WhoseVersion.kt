package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.layout.atMost
import com.artiuillab.tieryourlife.feature.community.presentation.R

/** The reader's version on screen over a placing of somebody's: theirs is a tap away, to look at. */
internal val CommunityListUiState.Success.mineOverTheirs: Boolean
    get() = twoHalves && arranged && showing == Showing.Mine

/** "Your version · not saved" stands in the line above the tiers; the sentence below need not say it again. */
internal val CommunityListUiState.Success.statusAboveTiers: Boolean
    get() = mineOverTheirs && unsaved

/** The displayed ranking and its comparison action keep the same slots through a drop. */
@Composable
internal fun YourVersionLine(
    state: CommunityListUiState.Success,
    onSeeTheirs: () -> Unit,
    modifier: Modifier = Modifier,
    onShowMine: () -> Unit = {},
) {
    if (!state.twoHalves || state.own) return
    if (state.arranged) return VersionTabs(state, onSeeTheirs, onShowMine, modifier)
    val trial = state.mineOverTheirs && state.unsaved
    val unsavedLabel = stringResource(R.string.community_version_unsaved)
    val sourceLabel = theirsTab(state)
    val caption = when {
        trial -> unsavedLabel
        state.showing == Showing.Mine -> stringResource(R.string.community_your_version)
        else -> sourceLabel
    }
    val style = MaterialTheme.typography.bodySmall
    val measurer = rememberTextMeasurer()
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = caption,
            modifier = Modifier.weight(1f).layout { measurable, constraints ->
                val text = measurable.measure(constraints)
                val other = if (trial) sourceLabel else unsavedLabel
                val otherHeight = measurer.measure(other, style, maxLines = 2, constraints = constraints).size.height
                val height = maxOf(text.height, otherHeight)
                layout(text.width, height) { text.placeRelative(0, (height - text.height) / 2) }
            }.then(if (trial) Modifier.testTag(CommunityListTestTags.STATUS) else Modifier),
            style = style,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            minLines = 1,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        // Measure the comparison label in both states so wrapping cannot shift a drop target.
        // A 48 dp target in both, for the same reason (Designer, reader brief 09.12).
        val comparison = if (state.chosenRanking != null) seeTheirs(state) else stringResource(R.string.community_see_theirs_unnamed)
        Text(
            text = comparison,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .then(
                    if (state.mineOverTheirs) {
                        Modifier.clickable(onClick = onSeeTheirs).testTag(CommunityListTestTags.SEE_THEIRS)
                    } else {
                        Modifier.clearAndSetSemantics {}.drawWithContent {}
                    },
                )
                .wrapContentHeight(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Once the reader has a version, whose placing is on screen is a pair of tabs, theirs and the reader's, which says
 * whether theirs is saved (Codex review 22.12, point 2; Designer). As tall as the line it replaced, 48 dp, so the
 * header does not grow, and the indicator as wide as its label, as under Your lists and Community.
 */
@Composable
private fun VersionTabs(state: CommunityListUiState.Success, onSeeTheirs: () -> Unit, onShowMine: () -> Unit, modifier: Modifier) {
    // The divider inside the 48 dp, not under it: the header keeps its height to the pixel. It crosses the
    // window; the tabs keep to a reading width, as Your lists and Community do on a wide window.
    Box(modifier.fillMaxWidth().height(48.dp)) {
        HorizontalDivider(Modifier.align(Alignment.BottomStart), color = MaterialTheme.colorScheme.outlineVariant)
        TabPair(state, onSeeTheirs, onShowMine, Modifier.align(Alignment.Center).atMost(ContentWidth.Reading), spread = true)
    }
}

/** The same pair in a tablet's one-line header, each tab as wide as its words; before the reader has a version, only whose ranking it is. */
@Composable
internal fun BarVersionTabs(state: CommunityListUiState.Success, onSeeTheirs: () -> Unit, onShowMine: () -> Unit) =
    TabPair(state, onSeeTheirs, onShowMine, Modifier.fillMaxHeight(), spread = false)

@Composable
private fun TabPair(state: CommunityListUiState.Success, onSeeTheirs: () -> Unit, onShowMine: () -> Unit, modifier: Modifier, spread: Boolean) {
    val mineShown = state.showing == Showing.Mine
    val tabs = remember { mutableStateListOf(0.dp, 0.dp) }
    val words = remember { mutableStateListOf(0.dp, 0.dp) }
    Box(modifier.selectableGroup()) {
        Row(Modifier.fillMaxHeight().then(if (spread) Modifier.fillMaxWidth() else Modifier)) {
            repeat(2) { index ->
                VersionTab(
                    state = state,
                    mine = index == 1,
                    onClick = if (index == 0) onSeeTheirs else onShowMine,
                    onTabWidth = { tabs[index] = it },
                    onWordsWidth = { words[index] = it },
                    modifier = if (spread) Modifier.weight(1f) else Modifier,
                    reserving = !spread,
                )
            }
        }
        val chosen = if (mineShown) 1 else 0
        val width = words[chosen]
        if (width > 0.dp && state.arranged) {
            val start by animateDpAsState((if (mineShown) tabs[0] else 0.dp) + (tabs[chosen] - width) / 2, label = "versionTabStart")
            val wide by animateDpAsState(width, label = "versionTabWidth")
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .offset { IntOffset(start.roundToPx(), 0) }
                    .width(wide)
                    .height(3.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)),
            )
        }
    }
}

/** With [reserving] the tab keeps the room of what it will say after the first move, so a drop does not move the header. */
@Composable
private fun VersionTab(
    state: CommunityListUiState.Success,
    mine: Boolean,
    onClick: () -> Unit,
    onTabWidth: (Dp) -> Unit,
    onWordsWidth: (Dp) -> Unit,
    modifier: Modifier,
    reserving: Boolean,
) {
    val density = LocalDensity.current
    val selected = state.arranged && mine == (state.showing == Showing.Mine)
    val label = if (mine) stringResource(if (state.unsaved) R.string.community_tab_yours_unsaved else R.string.community_tab_yours) else theirsTab(state)
    val tag = tabTag(state, mine)
    val hidden = mine && !state.arranged
    Box(
        modifier
            .fillMaxHeight()
            .onSizeChanged { onTabWidth(with(density) { it.width.toDp() }) }
            .then(
                when {
                    hidden -> Modifier.clearAndSetSemantics {}.drawWithContent {}
                    state.arranged -> Modifier.selectable(selected = selected, role = Role.Tab, onClick = onClick)
                    else -> Modifier
                },
            )
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
            .padding(horizontal = if (reserving) 12.dp else 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (reserving && mine) RoomForUnsaved()
        Text(
            text = label,
            modifier = Modifier.onSizeChanged { onWordsWidth(with(density) { it.width.toDp() }) },
            style = MaterialTheme.typography.titleSmall,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun tabTag(state: CommunityListUiState.Success, mine: Boolean): String? = when {
    !mine && state.mineOverTheirs -> CommunityListTestTags.SEE_THEIRS
    mine && state.statusAboveTiers -> CommunityListTestTags.STATUS
    else -> null
}

@Composable
private fun RoomForUnsaved() = Text(
    text = stringResource(R.string.community_tab_yours_unsaved),
    modifier = Modifier.clearAndSetSemantics {}.drawWithContent {},
    style = MaterialTheme.typography.titleSmall,
    maxLines = 1,
)

@Composable
private fun theirsTab(state: CommunityListUiState.Success): String = when {
    state.chosenRanking?.mine == true -> stringResource(R.string.community_your_version)
    state.chosenRanking != null -> stringResource(
        R.string.community_theirs_ranking,
        com.artiuillab.tieryourlife.feature.community.presentation.components.shownName(state.chosenRanking.authorName),
    )
    else -> stringResource(R.string.community_theirs_ranking_unnamed)
}

/** The same link in a bar, where the line under the title has no room of its own. */
@Composable
internal fun SeeTheirsButton(state: CommunityListUiState.Success, onSeeTheirs: () -> Unit, height: Dp) {
    TextButton(
        onClick = onSeeTheirs,
        contentPadding = PaddingValues(horizontal = 8.dp),
        modifier = Modifier
            .height(height)
            .testTag(CommunityListTestTags.SEE_THEIRS),
    ) {
        Text(seeTheirs(state), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** "Olena’s ranking": whose placing is on screen while the reader only looks at it. */
@Composable
internal fun TheirsRankingLabel(state: CommunityListUiState.Success, modifier: Modifier = Modifier) {
    val name = state.theirsName
    Text(
        text = if (name != null) stringResource(R.string.community_theirs_ranking, name) else stringResource(R.string.community_theirs_ranking_unnamed),
        modifier = modifier.testTag(CommunityListTestTags.THEIRS_RANKING),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** From their placing back to the reader's own version, which waited where it was. */
@Composable
internal fun BackToYoursButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilledTonalButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp),
        modifier = modifier.testTag(CommunityListTestTags.BACK_TO_YOURS),
    ) {
        Text(stringResource(R.string.community_back_to_yours), maxLines = 1)
    }
}

@Composable
private fun seeTheirs(state: CommunityListUiState.Success): String {
    val name = state.theirsName
    return if (name != null) stringResource(R.string.community_see_theirs, name) else stringResource(R.string.community_see_theirs_unnamed)
}
