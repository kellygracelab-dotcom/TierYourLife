package com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components

import android.content.Context
import android.net.ConnectivityManager
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.getSystemService
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.layout.atMost
import com.artiuillab.tieryourlife.core.theme.layout.currentWindowShape
import com.artiuillab.tieryourlife.core.theme.ui.PlusIcon
import com.artiuillab.tieryourlife.feature.tier.board.common.currentLanguageTag
import com.artiuillab.tieryourlife.feature.tier.domain.model.ListCategory
import com.artiuillab.tieryourlife.feature.tier.presentation.R
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.TierListsTestTags
import java.util.Locale

/** Each starter names its section too, so the new board's catalogue searches the right place (Codex AD22). */
private val SUGGESTIONS = listOf(
    R.string.home_suggestion_films to ListCategory.FilmTv,
    R.string.home_suggestion_games to ListCategory.Games,
    R.string.home_suggestion_restaurants to ListCategory.Food,
    R.string.home_suggestion_albums to ListCategory.Music,
    R.string.home_suggestion_books to ListCategory.Books,
)

private val SIDE = 16.dp

/** From this wide a window the column stands in its middle, no wider than it reads well. */
private val WIDE_FROM = 480.dp

/** Between the screen's end and the floating button under it. */
private val ABOVE_BUTTON = 8.dp

/**
 * Your lists with none yet, the first thing a newcomer sees (Danylo, 24.12). Everything on it is in the app, so it
 * is whole on the first frame and nothing arrives later to push the rest: a list to try, then the ways to start one.
 */
@Composable
internal fun HomeEmptyState(
    onCreateNamedList: (title: String, category: String) -> Unit,
    modifier: Modifier = Modifier,
    onCreateList: () -> Unit = {},
    onTryReadyList: (listId: String, title: String, cards: Int) -> Unit = { _, _, _ -> },
    onMoreLists: () -> Unit = {},
    /** False under Continue, where a list to go on with is already offered. */
    offersReadyList: Boolean = true,
    // Asked once: what the screen offers does not change under the finger when the network does.
    offline: Boolean = rememberOffline(),
) {
    val hasRail = currentWindowShape.hasRail
    // A phone's column reaches both margins, level with the floating button.
    val wide = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } >= WIDE_FROM
    FittingContent(
        modifier = modifier.navigationBarsPadding(),
        centred = wide,
        // Promoted into the rail where there is one.
        button = if (hasRail) null else ({ NewListButton(onCreateList) }),
    ) { fit ->
        val roomy = fit != Fit.Compact
        Column(
            Modifier
                .padding(horizontal = SIDE)
                .padding(top = 16.dp, bottom = if (hasRail) 16.dp else 12.dp)
                .then(if (wide) Modifier.atMost(ContentWidth.Message) else Modifier.fillMaxWidth()),
        ) {
            Text(
                text = stringResource(R.string.home_empty_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (roomy) {
                Text(
                    text = stringResource(R.string.home_empty_body),
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodyMedium.copy(lineBreak = LineBreak.Heading),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (offersReadyList && !offline) {
                ReadyListCard(
                    roomy = roomy,
                    onTry = { title -> onTryReadyList(ReadyList.ID, title, ReadyList.CARDS) },
                    onMore = onMoreLists,
                    modifier = Modifier.padding(top = 20.dp),
                )
            } else if (offersReadyList && roomy) {
                ExampleCard(Modifier.padding(top = 20.dp))
            }
            Spacer(Modifier.height(20.dp))
            SectionTitle(stringResource(R.string.home_start_with).uppercase(Locale.forLanguageTag(currentLanguageTag())))
            Starters(inRows = fit == Fit.Whole, onCreateNamedList)
        }
    }
}

/** What the screen gives up to fit, in this order (designer, 24.12): the starters' rows, then the example board. */
private enum class Fit { Whole, StartersInOneRow, Compact }

/**
 * [content] in the first [Fit] that has room, found by measuring: what is only measured is neither shown nor heard by
 * TalkBack. Where even the last has none, it scrolls. The [button] floats where it does over somebody's lists, but on a
 * strip of its own: the content ends above it, so it covers nothing, scrolled or not (Danylo, 24.12).
 */
@Composable
private fun FittingContent(modifier: Modifier, centred: Boolean, button: (@Composable () -> Unit)?, content: @Composable (Fit) -> Unit) {
    SubcomposeLayout(modifier.fillMaxSize()) { constraints ->
        val anyHeight = Constraints(maxWidth = constraints.maxWidth)
        val margin = SIDE.roundToPx()
        val floating = button?.let { subcompose(Slot.Button, it).first().measure(anyHeight) }
        val strip = floating?.let { margin + it.height + ABOVE_BUTTON.roundToPx() } ?: 0
        val room = (constraints.maxHeight - strip).coerceAtLeast(0)
        val fit = Fit.entries.firstOrNull { fit ->
            subcompose(fit) { Box(Modifier.clearAndSetSemantics {}) { content(fit) } }.first().measure(anyHeight).height <= room
        }
        val shown = subcompose(Slot.Shown) { Scrolling(centred, room.toDp()) { content(fit ?: Fit.Compact) } }
            .first().measure(Constraints.fixed(constraints.maxWidth, room))
        // Says that there is more under the edge of the strip.
        val line = if (fit == null && floating != null) {
            subcompose(Slot.Line) { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) }.first().measure(anyHeight)
        } else {
            null
        }
        layout(constraints.maxWidth, constraints.maxHeight) {
            shown.place(0, 0)
            line?.place(0, room)
            floating?.placeRelative(constraints.maxWidth - margin - floating.width, constraints.maxHeight - margin - floating.height)
        }
    }
}

private enum class Slot { Button, Shown, Line }

@Composable
private fun Scrolling(centred: Boolean, height: Dp, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag(TierListsTestTags.EMPTY_STATE),
        horizontalAlignment = if (centred) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Column(
            Modifier.heightIn(min = height),
            verticalArrangement = if (centred) Arrangement.Center else Arrangement.Top,
        ) { content() }
    }
}

/** The small capitals over a part of this screen. */
@Composable
internal fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        letterSpacing = 0.8.sp,
    )
}

/** Rows of chips where there is room for them, else one row that scrolls sideways under the edge of the window. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Starters(inRows: Boolean, onCreateNamedList: (title: String, category: String) -> Unit) {
    val gap = Arrangement.spacedBy(8.dp)
    if (inRows) {
        // No gap between rows: each chip already takes 48 dp for a finger, 32 of them drawn.
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = gap) { StarterChips(onCreateNamedList) }
    } else {
        Row(
            Modifier
                .edgeToEdge()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = SIDE),
            horizontalArrangement = gap,
        ) { StarterChips(onCreateNamedList) }
    }
}

@Composable
private fun StarterChips(onCreateNamedList: (title: String, category: String) -> Unit) {
    SUGGESTIONS.forEachIndexed { index, (suggestion, section) ->
        val label = stringResource(suggestion)
        AssistChip(
            onClick = { onCreateNamedList(label, section.id) },
            label = { Text(label) },
            leadingIcon = { PlusIcon(18.dp, MaterialTheme.colorScheme.onSurfaceVariant) },
            modifier = Modifier.testTag(TierListsTestTags.suggestion(index)),
            border = AssistChipDefaults.assistChipBorder(enabled = true),
        )
    }
}

/** The floating button of one's lists, with its word: a bare plus has nothing to take its meaning from until the first list exists. */
@Composable
private fun NewListButton(onClick: () -> Unit) {
    val description = stringResource(R.string.cd_new_list)
    ExtendedFloatingActionButton(
        onClick = onClick,
        modifier = Modifier
            .semantics { contentDescription = description }
            .testTag(TierListsTestTags.FAB),
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(16.dp),
        icon = { PlusIcon(24.dp, MaterialTheme.colorScheme.onPrimaryContainer) },
        text = { Text(stringResource(R.string.home_new_list)) },
    )
}

/** Out to both edges of the window from inside the screen's side margins. */
private fun Modifier.edgeToEdge(): Modifier = layout { measurable, constraints ->
    val side = SIDE.roundToPx()
    val width = constraints.maxWidth + 2 * side
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-side, 0) }
}

@Composable
private fun rememberOffline(): Boolean {
    val context = LocalContext.current
    return remember { context.hasNoNetwork() }
}

private fun Context.hasNoNetwork(): Boolean = getSystemService<ConnectivityManager>()?.let { it.activeNetwork == null } ?: false

@Preview(showBackground = true, heightDp = 700)
@Composable
private fun HomeEmptyStateLightPreview() = TierYourLifeTheme(false) {
    HomeEmptyState(onCreateNamedList = { _, _ -> }, offline = false)
}

@Preview(showBackground = true, heightDp = 700)
@Composable
private fun HomeEmptyStateDarkPreview() = TierYourLifeTheme(true) {
    HomeEmptyState(onCreateNamedList = { _, _ -> }, offline = false)
}
