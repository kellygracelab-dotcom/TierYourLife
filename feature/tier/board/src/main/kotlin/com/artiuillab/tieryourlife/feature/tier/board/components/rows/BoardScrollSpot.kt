package com.artiuillab.tieryourlife.feature.tier.board.components.rows

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.common.forSmallText
import com.artiuillab.tieryourlife.feature.tier.board.common.tierRowColors
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier

/** Where the board's fast scroll is: the tier and which of its rows, said in the bar while the grip is out. */
@Immutable
data class BoardScrollSpot(val tier: Tier, val line: Int, val lines: Int)

/**
 * The fast scroll writes here and the bar reads it: the place moved into the bar, where it covers no
 * poster, and the title comes back once the grip is gone (Codex review 22.12, point 1; Designer).
 */
val LocalBoardScrollSpot = staticCompositionLocalOf<MutableState<BoardScrollSpot?>?> { null }

/** The fast scroll's place where the title was while the grip moves, and not while the title is being renamed. */
@Composable
internal fun ScrollSpotOr(editing: Boolean, style: TextStyle, modifier: Modifier = Modifier, title: @Composable () -> Unit) {
    val spot = LocalBoardScrollSpot.current?.value?.takeUnless { editing }
    if (spot != null) BoardScrollSpotTitle(spot, style, modifier) else title()
}

/** The tier's letter on its colour, held to small text's contrast as everywhere off the board, and the row. */
@Composable
internal fun BoardScrollSpotTitle(spot: BoardScrollSpot, style: TextStyle, modifier: Modifier = Modifier) {
    val colors = tierRowColors(spot.tier.colorLight, spot.tier.colorDark).forSmallText()
    Row(
        modifier = modifier.heightIn(min = 48.dp).testTag(TierDetailTestTags.SCROLL_SPOT),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The row count is measured first and always shows whole; the plate takes what is left,
        // and a long name in it breaks between words and gets smaller, as on the band itself.
        BoxWithConstraints(
            Modifier
                .weight(1f, fill = false)
                .heightIn(min = PLATE, max = PLATE_TALL)
                .widthIn(min = PLATE, max = PLATE_MAX)
                .background(colors.band, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            val measurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val room = with(density) { (maxWidth - PLATE_PADDING * 2).roundToPx() }
            // Where even the smallest size splits a word, the plate keeps the name's first letter.
            val shown = remember(spot.tier.label, room, density) {
                val widest = spot.tier.label.split(' ').maxOfOrNull {
                    measurer.measure(it, TextStyle(fontSize = SMALLEST_SP.sp, fontWeight = FontWeight.Bold)).size.width
                } ?: 0
                if (widest <= room) spot.tier.label else spot.tier.label.take(1)
            }
            BandText(
                label = shown,
                caption = null,
                labelStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                captionStyle = MaterialTheme.typography.labelSmall,
                color = colors.onBand,
                width = maxWidth,
                padding = PLATE_PADDING,
                height = PLATE_TALL,
            )
        }
        Text(
            text = stringResource(R.string.board_scroll_row_short, spot.line, spot.lines),
            style = style,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
        )
    }
}

private val PLATE = 32.dp

/** A long tier name, as "Must watch", keeps the row's words their room. */
private val PLATE_MAX = 96.dp

// Two lines of a small name, inside the 48 dp bar.
private val PLATE_TALL = 40.dp
private val PLATE_PADDING = 4.dp
private const val SMALLEST_SP = 10
