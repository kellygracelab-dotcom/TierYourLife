package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.feature.community.domain.model.FollowState
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.components.ListMarkChip
import com.artiuillab.tieryourlife.feature.community.presentation.components.shownName
import com.artiuillab.tieryourlife.feature.tier.board.common.sectionLabel
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.WideReaderHeader
import com.artiuillab.tieryourlife.feature.tier.board.R as BoardR

/** Someone else's list on a tablet or an open fold (UX review 23.12, item 19); one's own keeps its bar. */
internal fun wideHeader(
    loaded: CommunityListUiState.Success,
    onOpenAuthor: () -> Unit,
    onToggleFollow: () -> Unit,
    onOpenRankings: () -> Unit,
    onOpenList: (String) -> Unit,
    onShow: (Showing) -> Unit,
): WideReaderHeader? {
    if (loaded.own) return null
    return WideReaderHeader(
        subline = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                loaded.mark?.let { ListMarkChip(it, loaded.listId) }
                WideSubline(
                    author = loaded.namedAuthor,
                    follow = loaded.follow,
                    onToggleFollow = onToggleFollow,
                    section = loaded.section?.let { sectionLabel(it) },
                    cards = cardsText(loaded.list.tiers.sumOf { it.items.size }),
                    rankings = rankingsLinkText(loaded.rankingCount),
                    onOpenAuthor = onOpenAuthor,
                    onOpenRankings = onOpenRankings,
                )
            }
        },
        tabs = if (loaded.twoHalves) {
            { BarVersionTabs(loaded, onSeeTheirs = { onShow(Showing.Theirs) }, onShowMine = { onShow(Showing.Mine) }) }
        } else {
            null
        },
        below = { WhereItCameFrom(loaded, onOpenList) },
    )
}

@Composable
internal fun cardsText(cards: Int): String = pluralStringResource(BoardR.plurals.board_cards_count, cards, cards)

/**
 * "by Olena M. · Follow · Film & TV · 22 cards · 24 rankings", each part that leads somewhere a tap of its own.
 * Where the window is too narrow for it, the numbers take a line under the author.
 */
@Composable
internal fun WideSubline(
    author: String?,
    follow: FollowState?,
    onToggleFollow: (() -> Unit)?,
    section: String?,
    cards: String,
    rankings: String?,
    onOpenAuthor: () -> Unit = {},
    onOpenRankings: () -> Unit = {},
) {
    InOneLineOrTwo(
        first = author?.let { { AuthorAndFollow(it, follow, onToggleFollow, onOpenAuthor) } },
        second = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // The section's name is what gives way; the numbers are read whole.
                if (section != null) {
                    Piece(AnnotatedString(section), onClick = null, Modifier.weight(1f, fill = false))
                    Dot()
                }
                Piece(AnnotatedString(cards), onClick = null)
                if (rankings != null) {
                    Dot()
                    Piece(AnnotatedString(rankings), onOpenRankings, Modifier.testTag(CommunityListTestTags.BAR_RANKINGS), link = true)
                }
            }
        },
    )
}

@Composable
private fun AuthorAndFollow(author: String, follow: FollowState?, onToggleFollow: (() -> Unit)?, onOpenAuthor: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        // A long name gives way to the rest of the line.
        Piece(byline(shownName(author)), onOpenAuthor, Modifier.weight(1f, fill = false))
        // Nothing until the server has answered, as under the title on a phone.
        if (follow != null && onToggleFollow != null) {
            val label = stringResource(if (follow.following) R.string.action_unfollow else R.string.action_follow)
            Dot()
            Piece(AnnotatedString(label), onToggleFollow, Modifier.testTag(CommunityListTestTags.FOLLOW), link = true)
        }
    }
}

/** [first] and [second] with a dot between them, or [second] under [first] where both do not fit whole. */
@Composable
private fun InOneLineOrTwo(first: (@Composable () -> Unit)?, second: @Composable () -> Unit) = Layout(
    contents = listOf(first ?: {}, { Dot() }, second),
) { (firsts, dots, seconds), constraints ->
    val limits = Constraints(maxWidth = constraints.maxWidth)
    val after = seconds.first()
    val before = firsts.firstOrNull() ?: return@Layout after.measure(limits).let { layout(it.width, it.height) { it.placeRelative(0, 0) } }
    val dot = dots.first().measure(Constraints())
    val together = before.maxIntrinsicWidth(Constraints.Infinity) + dot.width + after.maxIntrinsicWidth(Constraints.Infinity)
    val one = before.measure(limits)
    val two = after.measure(limits)
    if (together <= constraints.maxWidth) {
        layout(one.width + dot.width + two.width, maxOf(one.height, two.height)) {
            one.placeRelative(0, 0)
            dot.placeRelative(one.width, 0)
            two.placeRelative(one.width + dot.width, 0)
        }
    } else {
        layout(maxOf(one.width, two.width), one.height + two.height) {
            one.placeRelative(0, 0)
            two.placeRelative(0, one.height)
        }
    }
}

@Composable
private fun byline(author: String): AnnotatedString {
    val byline = stringResource(R.string.community_by_author, author)
    return buildAnnotatedString {
        append(byline)
        val start = byline.lastIndexOf(author)
        if (start >= 0) addStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface), start, start + author.length)
    }
}

@Composable
private fun Piece(text: AnnotatedString, onClick: (() -> Unit)?, modifier: Modifier = Modifier, link: Boolean = false) = Text(
    text = text,
    modifier = if (onClick != null) modifier.clickable(role = Role.Button, onClick = onClick) else modifier,
    style = MaterialTheme.typography.bodySmall,
    color = if (link) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
)

@Composable
private fun Dot() = Text(
    text = " · ",
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines = 1,
)
