package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artiuillab.tieryourlife.core.theme.layout.statusBarRoom
import com.artiuillab.tieryourlife.core.theme.ui.BackIcon
import com.artiuillab.tieryourlife.core.theme.ui.MoreIcon
import com.artiuillab.tieryourlife.core.theme.ui.saying
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

/** What someone else's list says in the bar of a tablet or an open fold, besides its title and the actions. */
class WideReaderHeader(
    /** Under the title: the author, how many cards, the Rankings. */
    val subline: @Composable () -> Unit,
    /** Whose ranking is on screen; null where there is only one. Fills the height it is given. */
    val tabs: (@Composable () -> Unit)? = null,
    /** Under the bar: the list this one was changed from, or its source. */
    val below: (@Composable () -> Unit)? = null,
)

/**
 * All of a reader's header in one line, so the board starts right under it (UX review 23.12, item 19): the title over
 * its author, the tabs, Share, Save, Play and the overflow. Where the words do not fit, the tabs take a line of their own.
 */
@Composable
internal fun ReaderWideBar(
    title: String,
    header: WideReaderHeader,
    actions: ReaderHeaderActions?,
    play: PlayButton?,
    onBack: () -> Unit,
    onMoreClick: () -> Unit,
    /** In the overflow button's place, which may be nothing. */
    overflow: (@Composable () -> Unit)? = null,
) {
    val backDescription = stringResource(ThemeR.string.tier_detail_content_description_back)
    val moreDescription = stringResource(ThemeR.string.tier_detail_content_description_more)
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).statusBarRoom()) {
        BoxWithConstraints {
            val worded = maxWidth / LocalDensity.current.fontScale >= SHARE_WORDED_FROM
            Layout(
                contents = listOf(
                    {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.padding(start = 4.dp).size(48.dp).semantics { contentDescription = backDescription },
                        ) { BackIcon() }
                    },
                    {
                        Column(Modifier.padding(horizontal = 4.dp)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 26.sp).saying(title),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            header.subline()
                        }
                    },
                    { header.tabs?.invoke() },
                    {
                        Row(Modifier.padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            actions?.share(worded)
                            // With the margins the buttons have of their own: 12 dp after the word, 8 dp before Play.
                            if (worded) Spacer(Modifier.width(8.dp))
                            actions?.copy()
                            Spacer(Modifier.width(4.dp))
                            if (play != null) PlayAction(play, worded = true)
                            if (overflow != null) {
                                overflow()
                            } else {
                                IconButton(
                                    onClick = onMoreClick,
                                    modifier = Modifier.size(48.dp).semantics { contentDescription = moreDescription }.testTag(TierDetailTestTags.MORE),
                                ) { MoreIcon() }
                            }
                        }
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            ) { (backs, names, tabs, ends), constraints ->
                val width = constraints.maxWidth
                val line = LINE_HEIGHT.roundToPx()
                val gap = GAP.roundToPx()
                val back = backs.first().measure(Constraints(maxHeight = line))
                val end = ends.first().measure(Constraints(maxWidth = (width - back.width).coerceAtLeast(0)))
                val room = (width - back.width - end.width - gap).coerceAtLeast(0)
                val name = names.first()
                val nameWanted = name.maxIntrinsicWidth(line).coerceAtMost(NAME_BESIDE_TABS.roundToPx())
                val pair = tabs.firstOrNull()
                val pairWanted = pair?.maxIntrinsicWidth(line) ?: 0
                val beside = pair != null && nameWanted + gap + pairWanted <= room
                val namePlaced = name.measure(Constraints(maxWidth = if (beside) room - gap - pairWanted else room))
                // Taller only when large type needs it.
                val tall = maxOf(line, namePlaced.height + gap, end.height)
                val pairPlaced = pair?.measure(
                    if (beside) Constraints.fixed(pairWanted, tall) else Constraints(maxWidth = width).copy(minHeight = TABS_LINE.roundToPx(), maxHeight = TABS_LINE.roundToPx()),
                )
                layout(width, if (pairPlaced == null || beside) tall else tall + pairPlaced.height) {
                    back.placeRelative(0, (tall - back.height) / 2)
                    namePlaced.placeRelative(back.width, (tall - namePlaced.height) / 2)
                    end.placeRelative(width - end.width, (tall - end.height) / 2)
                    if (beside) {
                        val first = back.width + namePlaced.width + gap
                        // In the middle of the window where there is room, so the pair does not move with the title.
                        val last = (width - end.width - gap - pairWanted).coerceAtLeast(first)
                        pairPlaced?.placeRelative(((width - pairWanted) / 2).coerceIn(first, last), 0)
                    } else {
                        pairPlaced?.placeRelative(0, tall)
                    }
                }
            }
        }
        if (header.tabs != null) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

private val LINE_HEIGHT = 72.dp
private val TABS_LINE = 48.dp
private val GAP = 12.dp

/** A long title gives way to the tabs only past this much of it. */
private val NAME_BESIDE_TABS = 280.dp

/** Narrower, an open fold's or in large type, Share is its icon: the title needs the room more. */
private val SHARE_WORDED_FROM = 760.dp
