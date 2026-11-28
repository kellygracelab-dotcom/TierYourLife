package com.artiuillab.tieryourlife.feature.tier.board.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.size.Scale

/** A pool card, as the pool column and the pool sheet draw it. */
internal val POOL_CARD = DpSize(52.dp, 76.dp)

/**
 * The first cards' pictures, asked for at the size their tiles will ask while
 * the list itself is still on its way, so they come from memory when it lands
 * rather than starting then. Nothing on screen changes.
 */
@Composable
internal fun PicturesAhead(urls: List<String>, tile: DpSize) {
    val context = LocalContext.current
    val density = LocalDensity.current
    LaunchedEffect(urls, tile, density) {
        if (urls.isEmpty()) return@LaunchedEffect
        val width = with(density) { tile.width.roundToPx() }
        val height = with(density) { tile.height.roundToPx() }
        val loader = SingletonImageLoader.get(context)
        urls.distinct().forEach { url ->
            // ContentScale.Crop, as ItemTile draws them.
            loader.enqueue(ImageRequest.Builder(context).data(url).size(width, height).scale(Scale.FILL).build())
        }
    }
}
