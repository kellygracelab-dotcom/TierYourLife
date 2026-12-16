package com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.layout.atMost
import com.artiuillab.tieryourlife.core.theme.ui.PlusIcon
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.tier.domain.model.ListCategory
import com.artiuillab.tieryourlife.feature.tier.presentation.R
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.TierListsTestTags
import kotlin.math.max
import kotlin.math.min

private val BOARD_WIDTH = 232.dp
private val ROW_HEIGHT = 26.dp
private const val TILES_PER_ROW = 4

private val TIER_LIGHT = listOf(
    Color(0xFFB03A32),
    Color(0xFFC06A25),
    Color(0xFFB88A00),
    Color(0xFF3F7F55),
    Color(0xFF3C6E99),
)

private val TIER_DARK = listOf(
    Color(0xFFF1948C),
    Color(0xFFE9A867),
    Color(0xFFD8C05A),
    Color(0xFF7FC393),
    Color(0xFF86B8DE),
)

private val TIER_LABELS = listOf("S", "A", "B", "C", "D")

/** Each starter names its section too, so the new board's catalogue searches the right place (Codex AD22). */
private val SUGGESTIONS = listOf(
    R.string.home_suggestion_films to ListCategory.FilmTv,
    R.string.home_suggestion_games to ListCategory.Games,
    R.string.home_suggestion_restaurants to ListCategory.Food,
    R.string.home_suggestion_albums to ListCategory.Music,
    R.string.home_suggestion_books to ListCategory.Books,
)

@Composable
internal fun HomeEmptyState(
    onCreateNamedList: (title: String, category: String) -> Unit,
    modifier: Modifier = Modifier,
    readyList: PublishedListSummary? = null,
    onTryReadyList: (listId: String) -> Unit = {},
    /** False where no ready list is ever shown (under Continue): the starters centre as they always did. */
    readyListMayCome: Boolean = true,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        // Centred while it fits, scrollable once a large font or a short screen
        // makes it taller than the window.
        val windowHeight = maxHeight
        CentredThenBelow(
            minHeight = windowHeight - FAB_ROOM,
            gap = 28.dp,
            keep = if (readyListMayCome) READY_LIST_ROOM else 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp)
                .padding(bottom = FAB_ROOM)
                .testTag(TierListsTestTags.EMPTY_STATE),
            art = {
                // A picture only: its letters say nothing to TalkBack, placed or not.
                Column(Modifier.clearAndSetSemantics {}, horizontalAlignment = Alignment.CenterHorizontally) {
                    MiniBoard()
                    Spacer(Modifier.height(28.dp))
                }
            },
            main = { Starters(onCreateNamedList) },
            // Under the starters and outside their centring: it arrives after they are on
            // screen, and must neither move them nor push them under New list (Codex AD22).
            below = readyList?.let { ready ->
                {
                    Column(Modifier.atMost(ContentWidth.Message)) {
                        ReadyListCard(ready, onTry = { onTryReadyList(ready.id) })
                    }
                }
            },
        )
    }
}

/** Room left under the content for the New list button. */
private val FAB_ROOM = 96.dp

/** What a ready list takes under the starters, its label and card: kept free whether it comes or not. */
private val READY_LIST_ROOM = 172.dp

/**
 * [main] centred in [minHeight], raised as far as it takes to keep [keep] for
 * [below] under it whether that has come yet or not: what arrives late adds
 * height under the starters and never shifts them. Where even [main] alone
 * does not fit, it starts at the top and the rest scrolls.
 *
 * [art] stands over [main] where both fit above New list. Designer 13.12 (61):
 * on a 320×640 phone they did not, and the hint ran under the button; there the
 * art is left out. Never composed twice: only its placing depends on the room.
 */
@Composable
private fun CentredThenBelow(
    minHeight: Dp,
    gap: Dp,
    keep: Dp,
    modifier: Modifier,
    art: @Composable () -> Unit,
    main: @Composable () -> Unit,
    below: (@Composable () -> Unit)?,
) {
    Layout(
        content = {
            Box { art() }
            Box { main() }
            if (below != null) Box { below() }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val picture = measurables[0].measure(loose)
        val words = measurables[1].measure(loose)
        val under = measurables.getOrNull(2)?.measure(loose)
        val room = minHeight.roundToPx()
        val withArt = picture.height + words.height <= room
        val topHeight = words.height + if (withArt) picture.height else 0
        val gapPx = gap.roundToPx()
        val kept = if (under == null && keep == 0.dp) 0 else gapPx + max(keep.roundToPx(), under?.height ?: 0)
        val topY = max(0, min((room - topHeight) / 2, room - topHeight - kept))
        val underY = topY + topHeight + gapPx
        val width = constraints.maxWidth
        val height = max(room, if (under != null) underY + under.height else topY + topHeight)
        layout(width, height) {
            if (withArt) picture.place((width - picture.width) / 2, topY)
            words.place((width - words.width) / 2, topY + topHeight - words.height)
            under?.place((width - under.width) / 2, underY)
        }
    }
}

/** Copy and chips, under the board where it fits: one block. Given the window they stop being one: the chips spread into a line across it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Starters(onCreateNamedList: (title: String, category: String) -> Unit) {
    Column(
        modifier = Modifier.atMost(ContentWidth.Message),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.home_empty_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.home_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(28.dp))
        Text(
            text = stringResource(R.string.home_start_with),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 0.8.sp,
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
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
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.home_start_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun MiniBoard() {
    val colors = if (MaterialTheme.colorScheme.surface.isDark()) TIER_DARK else TIER_LIGHT
    Column(
        modifier = Modifier
            .width(BOARD_WIDTH)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TIER_LABELS.forEachIndexed { index, label ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ROW_HEIGHT),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier
                        .size(width = 26.dp, height = ROW_HEIGHT)
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors[index]),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                    )
                }
                repeat(TILES_PER_ROW) {
                    Spacer(
                        Modifier
                            .size(width = 34.dp, height = ROW_HEIGHT)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    )
                }
            }
        }
    }
}

private fun Color.isDark(): Boolean = (red * LUMA_RED + green * LUMA_GREEN + blue * LUMA_BLUE) < HALF

// Rec. 601 luma.
private const val LUMA_RED = 0.299f
private const val LUMA_GREEN = 0.587f
private const val LUMA_BLUE = 0.114f
private const val HALF = 0.5f

@Preview(showBackground = true, heightDp = 700)
@Composable
private fun HomeEmptyStateLightPreview() = TierYourLifeTheme(false) {
    HomeEmptyState(onCreateNamedList = { _, _ -> })
}

@Preview(showBackground = true, heightDp = 700)
@Composable
private fun HomeEmptyStateDarkPreview() = TierYourLifeTheme(true) {
    HomeEmptyState(onCreateNamedList = { _, _ -> })
}
