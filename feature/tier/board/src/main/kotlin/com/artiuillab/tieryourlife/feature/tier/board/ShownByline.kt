package com.artiuillab.tieryourlife.feature.tier.board

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

/** Whose list it is, null for one without an author, and who placed it. */
data class ShownByline(val author: String?, val placedBy: String)

/**
 * Who placed it is always said whole; a long author's name gives way (Designer, 26.12). Both stand on one line, or on
 * two where there are two; with no room left for a name that says anything, it is not there.
 */
@Composable
internal fun BylineText(line: ShownByline, style: TextStyle, twoLines: Boolean, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val whole = listOfNotNull(line.author, line.placedBy).joinToString(SEPARATOR)
    Layout(
        contents = listOf(
            { if (line.author != null) Text(line.author, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            { if (line.author != null) Text(SEPARATOR, style = style, color = color, maxLines = 1) },
            { Text(line.placedBy, style = style, color = color, maxLines = if (twoLines) 2 else 1, overflow = TextOverflow.Ellipsis) },
        ),
        modifier = modifier.clearAndSetSemantics { text = AnnotatedString(whole) },
    ) { (authors, separators, placers), constraints ->
        val room = Constraints(maxWidth = constraints.maxWidth)
        val placer = placers.first().measure(room)
        val author = authors.firstOrNull()
        val separator = separators.firstOrNull()?.measure(room)
        if (author == null || separator == null) return@Layout layout(placer.width, placer.height) { placer.placeRelative(0, 0) }
        val beside = if (constraints.hasBoundedWidth) constraints.maxWidth - separator.width - placer.width else Constraints.Infinity
        val wanted = author.maxIntrinsicWidth(Constraints.Infinity)
        when {
            twoLines && wanted > beside -> {
                val name = author.measure(room)
                layout(maxOf(name.width, placer.width), name.height + placer.height) {
                    name.placeRelative(0, 0)
                    placer.placeRelative(0, name.height)
                }
            }
            wanted > beside && beside < LEAST_NAME.roundToPx() -> layout(placer.width, placer.height) { placer.placeRelative(0, 0) }
            else -> {
                val name = author.measure(Constraints(maxWidth = beside))
                layout(name.width + separator.width + placer.width, maxOf(name.height, placer.height)) {
                    name.placeRelative(0, 0)
                    separator.placeRelative(name.width, 0)
                    placer.placeRelative(name.width + separator.width, 0)
                }
            }
        }
    }
}

/** The same line before its words are known. */
@Composable
internal fun BylineGhost(style: TextStyle, modifier: Modifier = Modifier) {
    Box(modifier.widthIn(max = GHOST_AT_MOST).fillMaxWidth(GHOST_WIDTH).clearAndSetSemantics {}) {
        Text(" ", style = style)
        Box(
            Modifier
                .matchParentSize()
                .padding(vertical = 3.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )
    }
}

private const val SEPARATOR = " · "
private const val GHOST_WIDTH = 0.55f
private val GHOST_AT_MOST = 360.dp

/** "by Ann" and a little more. */
private val LEAST_NAME = 64.dp
