package com.artiuillab.tieryourlife.feature.play.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.core.theme.layout.steadySafeDrawing
import com.artiuillab.tieryourlife.feature.play.domain.QUICK_SKIPPED
import com.artiuillab.tieryourlife.feature.tier.board.common.forSmallText
import com.artiuillab.tieryourlife.feature.tier.board.common.tierRowColors

internal class SortActions(val sort: (tier: Int) -> Unit, val undo: () -> Unit, val quit: () -> Unit)

/** Quick sort (design brief of 22.12, picture 4): one card, and a button for each tier it can go to. */
@Composable
internal fun SortScreen(sort: SortState, actions: SortActions) {
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag(PlayTestTags.SORT),
        color = MaterialTheme.colorScheme.surface,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (WindowShape.isShort(maxHeight) && maxWidth >= WindowShape.MediumFrom) SideSort(sort, actions) else UprightSort(sort, actions)
        }
    }
}

@Composable
private fun UprightSort(sort: SortState, actions: SortActions) {
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        PlayHeader(
            title = stringResource(R.string.play_card_of, sort.number, sort.total),
            line = sortLine(sort),
            onQuit = actions.quit,
            trailing = { UndoButton(sort.canUndo, actions.undo) },
        )
        GameProgress(
            sort.progress,
            Modifier
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(UPRIGHT_PROGRESS / 2)),
            height = UPRIGHT_PROGRESS,
        )
        SortCard(
            sort,
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 12.dp),
        )
        SortFooter(
            sort,
            actions,
            Modifier
                .align(Alignment.CenterHorizontally)
                .navigationBarsPadding()
                .padding(16.dp),
        )
    }
}

/** Held sideways the card takes the height, and the tiers stand beside it. */
@Composable
private fun SideSort(sort: SortState, actions: SortActions) {
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.steadySafeDrawing.only(WindowInsetsSides.Vertical)),
    ) {
        GameProgress(sort.progress)
        Row(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            SideStrip(sort.canUndo, actions.undo, actions.quit)
            SortCard(
                sort,
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 12.dp),
            )
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(end = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = stringResource(R.string.play_card_of, sort.number, sort.total),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(text = sortLine(sort), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SortFooter(sort, actions, Modifier.padding(top = 16.dp))
            }
        }
    }
}

@Composable
private fun sortLine(sort: SortState): String =
    stringResource(R.string.play_quick_into, sort.tiers.first().group.label, sort.tiers.last().group.label)

private const val CARD_SHARE = 0.6f
private val CARD_WIDEST = 300.dp
private val NAME_ROOM = 60.dp

/** As big as the room allows once the name has its lines under it. */
@Composable
private fun SortCard(sort: SortState, modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val width = minOf(maxWidth * CARD_SHARE, CARD_WIDEST, (maxHeight - NAME_ROOM) * CARD_RATIO)
        val metrics = remember(width) { DuelMetrics.single(width) }
        PicturesAhead(sort.ahead, metrics)
        CardFace(sort.card, metrics, Modifier.testTag(PlayTestTags.SORT_CARD))
    }
}

@Composable
private fun SortFooter(sort: SortState, actions: SortActions, modifier: Modifier) {
    val haptic = LocalHapticFeedback.current
    val answer: (Int) -> Unit = { tier ->
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        actions.sort(tier)
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.widthIn(max = BUTTON_WIDEST * sort.tiers.size), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            sort.tiers.forEachIndexed { at, tier -> TierButton(tier, Modifier.weight(1f)) { answer(at) } }
        }
        Box(Modifier.padding(top = 12.dp)) { SkipButton { answer(QUICK_SKIPPED) } }
        Text(
            text = stringResource(R.string.play_quick_skip_hint),
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private val BUTTON_WIDEST = 104.dp
private val BUTTON_HEIGHT: Dp = 56.dp

/** A tier's letter on its colour, and under it how many cards it has been given. */
@Composable
private fun TierButton(tier: SortTier, modifier: Modifier, onClick: () -> Unit) {
    val colors = tierRowColors(tier.group.colorLight, tier.group.colorDark).forSmallText()
    val spoken = listOfNotNull(tier.group.label, tier.group.caption?.takeIf { it.isNotBlank() }, tier.count.toString()).joinToString(" · ")
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(BUTTON_HEIGHT)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.band)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = spoken }
                .testTag(PlayTestTags.sortInto(tier.group.tierId)),
            contentAlignment = Alignment.Center,
        ) {
            TierName(tier.group.label, MaterialTheme.typography.titleLarge, colors.onBand, Modifier.padding(horizontal = 4.dp))
        }
        Text(
            text = tier.count.toString(),
            modifier = Modifier.padding(top = 6.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
