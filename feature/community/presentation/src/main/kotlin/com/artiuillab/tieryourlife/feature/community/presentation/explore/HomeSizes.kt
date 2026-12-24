package com.artiuillab.tieryourlife.feature.community.presentation.explore

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min

/** The section tiles in rows of [columns], [gap] apart. */
internal data class TileGrid(val columns: Int, val gap: Dp, val height: Dp)

/** Null where the tiles are one scrolling row of [RowTile]. */
internal fun tileGrid(layout: HomeLayout): TileGrid? = when (layout) {
    HomeLayout.CompactHeight -> null
    HomeLayout.Portrait -> TileGrid(columns = 2, gap = 10.dp, height = 96.dp)
    HomeLayout.Medium -> TileGrid(columns = 3, gap = 10.dp, height = 120.dp)
    HomeLayout.Cover -> TileGrid(columns = 3, gap = 6.dp, height = 70.dp)
    HomeLayout.Wide -> TileGrid(columns = 5, gap = 12.dp, height = 112.dp)
}

internal val RowTile = DpSize(width = 160.dp, height = 88.dp)

internal fun gridSide(layout: HomeLayout) = if (layout == HomeLayout.Wide) 24.dp else 16.dp

internal fun feedSpacing(layout: HomeLayout) = if (layout == HomeLayout.Wide) 16.dp else 12.dp

/**
 * A section tile as Community draws it in [content] of width. What is loaded
 * ahead asks for exactly this: a few pixels more take the web's next copy,
 * and the tile then loads its own again.
 */
internal fun tileSize(layout: HomeLayout, content: Dp): DpSize {
    val grid = tileGrid(layout) ?: return RowTile
    return DpSize(cellWidth(layout, content, grid.columns, grid.gap), grid.height)
}

/** A card's picture, likewise. */
internal fun cardArtSize(layout: HomeLayout, content: Dp): DpSize {
    val width = cellWidth(layout, content, layout.feedColumns, feedSpacing(layout))
    return DpSize(width, width / LIST_ART_ASPECT)
}

private fun cellWidth(layout: HomeLayout, content: Dp, columns: Int, gap: Dp): Dp {
    val grid = if (layout == HomeLayout.Wide) min(content, WideContentMax) else content
    return (grid - gridSide(layout) * 2 - gap * (columns - 1)) / columns
}
