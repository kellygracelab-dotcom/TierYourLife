package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.tips.Tip
import com.artiuillab.tieryourlife.core.theme.tips.tipAnchor
import com.artiuillab.tieryourlife.core.theme.ui.CheckCircleIcon
import com.artiuillab.tieryourlife.core.theme.ui.PlusIcon
import com.artiuillab.tieryourlife.core.theme.ui.ShareIcon
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags

/**
 * What a reader's tray says once nothing is left in it, in one line with the
 * plus (UX review 23.12, item 7). It stands in for the strip's own lines.
 */
@Immutable
class PlacedTray(
    /** In place of «All placed», where there is something better to say. */
    val line: (@Composable () -> Unit)? = null,
    /** Before the plus: a reader's Undo. */
    val end: (@Composable () -> Unit)? = null,
    /** Offered only while the header's own Share is away, so there are never two. */
    val onShare: (() -> Unit)? = null,
    /** Share says its word where the line has room for it. */
    val shareWorded: Boolean = false,
)

/** True while the header has no Share: folded away as the rows scroll, or its place taken by Publish. */
val LocalHeaderShareAway = compositionLocalOf { false }

@Composable
internal fun PlacedTrayLine(tray: PlacedTray?, onAddClick: () -> Unit) {
    BoxWithConstraints {
    val shareWorded = tray?.shareWorded == true && shareKeepsItsWord(maxWidth)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(start = LINE_START, end = LINE_END),
        horizontalArrangement = Arrangement.spacedBy(BETWEEN),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val line = tray?.line
        Box(Modifier.weight(1f)) {
            when {
                // A card picked by a tap waits for its tier; the line stays where it is meanwhile.
                LocalTierPlacing.current != null -> TrayTitle(poolTitle(0, countsCardsLeft = true))
                line != null -> line()
                else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CheckCircleIcon(PLACED_MARK, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.surfaceContainer)
                    TrayTitle(stringResource(R.string.tray_all_placed))
                }
            }
        }
        if (LocalHeaderShareAway.current) tray?.onShare?.let { TrayShare(shareWorded, it) }
        tray?.end?.invoke()
        TrayPlus(onAddClick)
    }
    }
}

/** Whether Share fits with its word beside «All placed» on one line and the plus. */
@Composable
private fun shareKeepsItsWord(width: Dp): Boolean {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    fun wide(text: String, style: TextStyle): Dp = with(density) { measurer.measure(text, style, maxLines = 1).size.width.toDp() }
    val line = PLACED_MARK + 8.dp + wide(stringResource(R.string.tray_all_placed), MaterialTheme.typography.titleSmall)
    val share = SHARE_START + 18.dp + 6.dp + wide(stringResource(R.string.share_button), MaterialTheme.typography.labelLarge) + SHARE_END
    return LINE_START + line + BETWEEN + share + BETWEEN + 48.dp + LINE_END <= width
}

@Composable
private fun TrayTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.testTag(TierDetailTestTags.POOL_COUNT),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun TrayShare(worded: Boolean, onClick: () -> Unit) {
    val description = stringResource(R.string.share_button)
    if (worded) {
        FilledTonalButton(
            onClick = onClick,
            contentPadding = PaddingValues(start = SHARE_START, end = SHARE_END),
            modifier = Modifier.testTag(TierDetailTestTags.TRAY_SHARE),
        ) {
            ShareIcon(18.dp, LocalContentColor.current)
            Spacer(Modifier.width(6.dp))
            Text(description, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
        return
    }
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = description }
            .testTag(TierDetailTestTags.TRAY_SHARE),
    ) { ShareIcon(22.dp, MaterialTheme.colorScheme.primary) }
}

/** Adding is no longer the next step: a plus, not the filled Add. */
@Composable
private fun TrayPlus(onClick: () -> Unit) {
    val description = stringResource(R.string.tier_detail_add)
    FilledTonalIconButton(
        onClick = onClick,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = Modifier
            .tipAnchor(Tip.Add)
            .semantics { contentDescription = description }
            .testTag(TierDetailTestTags.ADD_CHIP),
    ) { PlusIcon(20.dp, MaterialTheme.colorScheme.onPrimaryContainer) }
}

private val PLACED_MARK = 18.dp
private val LINE_START = 16.dp
private val LINE_END = 12.dp
private val BETWEEN = 4.dp
private val SHARE_START = 12.dp
private val SHARE_END = 16.dp
