package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.feature.community.presentation.R

/** The reader's version on screen over a placing of somebody's: theirs is a tap away, to look at. */
internal val CommunityListUiState.Success.mineOverTheirs: Boolean
    get() = twoHalves && arranged && showing == Showing.Mine

/** "Your version · not saved" stands in the line above the tiers; the sentence below need not say it again. */
internal val CommunityListUiState.Success.statusAboveTiers: Boolean
    get() = mineOverTheirs && unsaved

/** The displayed ranking and its comparison action keep the same slots through a drop. */
@Composable
internal fun YourVersionLine(state: CommunityListUiState.Success, onSeeTheirs: () -> Unit, modifier: Modifier = Modifier) {
    if (!state.twoHalves || state.own) return
    val trial = state.mineOverTheirs && state.unsaved
    val unsavedLabel = stringResource(R.string.community_version_unsaved)
    val sourceLabel = when {
        state.chosenRanking?.mine == true -> stringResource(R.string.community_your_version)
        state.chosenRanking != null -> stringResource(
            R.string.community_theirs_ranking,
            com.artiuillab.tieryourlife.feature.community.presentation.components.shownName(state.chosenRanking.authorName),
        )
        else -> stringResource(R.string.community_theirs_ranking_unnamed)
    }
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
