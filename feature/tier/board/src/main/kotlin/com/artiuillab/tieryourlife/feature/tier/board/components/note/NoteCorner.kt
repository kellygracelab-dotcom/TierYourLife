package com.artiuillab.tieryourlife.feature.tier.board.components.note

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.color.TierYourLifeMedia
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem

/** How a card with the person's own words is marked; [folded] as the switch in List settings has it. */
internal class NoteMarks(
    val folded: Boolean,
    /** On somebody else's board, the cards its author lets others read about; null on one's own, whose cards hold their words. */
    val cards: Set<Long>? = null,
) {
    fun on(item: TierItem): Boolean = if (cards == null) item.note != null else item.id in cards

    /** Whether a tap leads to a page of the card's own. */
    fun hasPage(item: TierItem): Boolean = cards == null || item.id in cards
}

/** Null where words are never shown, as in a reader's own version: a screen reader says nothing of them there either. */
internal val LocalNoteMarks = compositionLocalOf<NoteMarks?> { null }

/** The side of the folded corner of a card [width] wide. */
internal fun noteCornerOf(width: Dp): Dp = when {
    width < 40.dp -> 0.dp
    width < 44.dp -> 12.dp
    width < 52.dp -> 14.dp
    width < 64.dp -> 16.dp
    width < 96.dp -> 18.dp
    else -> 24.dp
}

/** The corner [item] has folded here, or none. */
@Composable
internal fun noteCornerFor(item: TierItem, width: Dp): Dp =
    if (LocalNoteMarks.current?.let { it.folded && it.on(item) } == true) noteCornerOf(width) else 0.dp

/**
 * The card's top corner at the line's end folded over by [corner]: cut out, so that what is under the card shows, and
 * the sheet lying on it in the theme's own colour. [border] goes along the fold on a card that has one.
 */
@Composable
internal fun Modifier.folded(corner: Dp, width: Dp, border: Color = Color.Unspecified): Modifier {
    if (LocalNoteMarks.current == null) return this
    val shown by animateFloatAsState(if (corner > 0.dp) 1f else 0f, tween(FOLD_MILLIS), label = "folded corner")
    if (shown == 0f) return this
    val sheet = MaterialTheme.colorScheme.primary
    val dark = TierYourLifeMedia.current.isDark
    val side = noteCornerOf(width)
    return drawWithCache {
        val c = side.toPx() * shown
        val line = 1.dp.toPx()
        val cut = Path().apply {
            moveTo(size.width - c, 0f)
            lineTo(size.width, c)
            lineTo(size.width, 0f)
            close()
        }
        val fold = foldedSheet(size, c, SHEET_CORNER.toPx().coerceAtMost(c / 2))
        val rightToLeft = layoutDirection == LayoutDirection.Rtl
        onDrawWithContent {
            val mirror = if (rightToLeft) -1f else 1f
            val content = this
            scale(mirror, 1f) {
                clipPath(cut, ClipOp.Difference) { scale(mirror, 1f) { content.drawContent() } }
                clipPath(cut, ClipOp.Difference) {
                    // A blur of one, drawn as two steps of it.
                    val shade = if (dark) 0.25f else 0.14f
                    translate(-line / 2, line / 2) { drawPath(fold, Color.Black, alpha = shade) }
                    translate(-line * 1.5f, line * 1.5f) { drawPath(fold, Color.Black, alpha = shade) }
                }
                drawPath(fold, sheet)
                val crease = if (dark) Color.Black.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.55f)
                val inward = line / 2
                drawLine(crease, Offset(size.width - c - inward, inward), Offset(size.width - inward, c + inward), line)
                if (border.isSpecified) drawLine(border, Offset(size.width - c, 0f), Offset(size.width, c), line)
            }
        }
    }
}

/** The half of the corner's square that lies on the card, its inner corner rounded by [round]. */
private fun foldedSheet(size: Size, c: Float, round: Float) = Path().apply {
    moveTo(size.width - c, 0f)
    lineTo(size.width, c)
    lineTo(size.width - c + round, c)
    quadraticTo(size.width - c, c, size.width - c, c - round)
    close()
}

private const val FOLD_MILLIS = 150
private val SHEET_CORNER = 4.dp
