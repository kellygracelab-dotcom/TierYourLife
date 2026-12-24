package com.artiuillab.tieryourlife.core.theme.tips

import androidx.compose.ui.geometry.Rect
import kotlin.math.abs

/**
 * Where a resting bubble covers the least of the [cards], the first of equals: at [rest], then
 * lower by up to [lap], then [beside] what the tip is about, then at any height above, nearest
 * first. Never higher than [top] nor over the [ring]. [breath] is left between it and a card.
 */
internal fun leastCovering(rest: Rect, lap: Float, beside: Rect, ring: Rect, cards: List<Rect>, top: Float, breath: Float): Rect {
    val lowest = rest.top + lap
    val edges = cards.filter { it.left < rest.right && it.right > rest.left }
        .flatMap { listOf(it.bottom + breath, it.top - breath - rest.height) }
        .sortedBy { abs(it - rest.top) }
    val (lower, higher) = (edges + lowest).partition { it > rest.top }
    val resting = { tops: List<Float> ->
        tops.filter { it in top..lowest }.map { rest.translate(0f, it - rest.top) }.filterNot { it.overlaps(ring) }
    }
    return (resting(listOf(rest.top) + lower) + beside + resting(higher)).minBy { it.covered(cards) }
}

private fun Rect.covered(cards: List<Rect>): Float = cards.filter { it.overlaps(this) }.map { it.intersect(this) }.sumOf { (it.width * it.height).toDouble() }.toFloat()
