package com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListSummary

internal val TILE_GAP = 12.dp
internal val TILE_TEXT_MARGIN = 12.dp
internal const val TILE_TITLE_LINES = 3

/** The lines a row's names need: its tiles stand as tall as the tallest of them, and no taller. */
internal class TileLines(private val measurer: TextMeasurer, private val style: TextStyle, private val density: Density) {

    private val known = HashMap<Pair<String, Int>, Int>()

    /** For the tile at [index] of [lists], in a grid [width] wide. */
    fun inRowOf(index: Int, lists: List<TierListSummary>, width: Dp): Int {
        val columns = columnsIn(width)
        val text = with(density) { ((width - TILE_GAP * (columns - 1)) / columns - TILE_TEXT_MARGIN * 2).roundToPx().coerceAtLeast(1) }
        val first = index - index % columns
        return (first until minOf(first + columns, lists.size)).maxOf { linesOf(lists[it].title, text) }
    }

    private fun linesOf(title: String, width: Int): Int = known.getOrPut(title to width) {
        measurer.measure(title, style, TextOverflow.Ellipsis, maxLines = TILE_TITLE_LINES, constraints = Constraints(maxWidth = width)).lineCount
    }
}

/** As many as GridCells.Adaptive fits of [TILE_MIN_WIDTH]. */
internal fun columnsIn(width: Dp): Int = ((width + TILE_GAP) / (TILE_MIN_WIDTH + TILE_GAP)).toInt().coerceAtLeast(1)

@Composable
internal fun rememberTileLines(): TileLines {
    val measurer = rememberTextMeasurer()
    val style = tileTitleStyle()
    val density = LocalDensity.current
    return remember(measurer, style, density) { TileLines(measurer, style, density) }
}

@Composable
internal fun tileTitleStyle(): TextStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
