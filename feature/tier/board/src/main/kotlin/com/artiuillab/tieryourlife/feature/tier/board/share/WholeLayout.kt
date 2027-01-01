package com.artiuillab.tieryourlife.feature.tier.board.share

import kotlin.math.ceil

/**
 * Where the whole list lies on its picture (the Designer's layout.js of 01.01.2027): the largest covers that fit
 * 1080×1350; once a cover is down to [SMALLEST_WISHED], the picture grows down instead, to [TALLEST] at most, and
 * only past that do the covers shrink again. As tall as what is on it, never with an empty foot.
 */
internal data class WholeLayout(val perLine: Int, val cardWidth: Float, val rowsTop: Float, val height: Int) {

    val cardHeight: Float get() = cardWidth * CARD_SHAPE

    /** The baseline of the line under the title. */
    val byLine: Float get() = rowsTop - ABOVE_ROWS - BY_DROP

    fun rowHeight(cards: Int): Float = rowHeight(cards, perLine, cardHeight)

    companion object {
        const val WIDTH = 1080
        const val SIDE = 44f
        const val TOP = 52f
        const val TITLE_SIZE = 54f
        const val TITLE_LINE = 1.1f
        const val ROW_GAP = 8f
        const val PADDING = 8f
        const val GAP = 5f
        const val BAND = 72f
        const val FOOT = 60f
        const val FOOT_BOTTOM = 44f

        /** Up to this many the whole list is the only picture; from the next one there is a short one too. */
        const val ONLY_WHOLE = 40

        /** Past this many covers would be under 36 pixels, so only the short picture is left. */
        const val MOST_CARDS = 600

        private const val CARD_SHAPE = 16f / 11f
        private const val BY_GAP = 12f
        private const val BY_DROP = 3f
        private const val ABOVE_ROWS = 32f
        private const val ABOVE_FOOT = 32f
        private const val EMPTY_ROW = 56f
        private const val WIDEST_CARD = 150f
        private const val SMALLEST_WISHED = 56f
        private const val FOUR_BY_FIVE = 1350f
        private const val TALLEST = 2160f
        private const val SHORTEST = 1080
        private val PER_LINE = 3..40

        /** For tiers of [sizes] cards under a title of [titleLines] lines. */
        fun of(sizes: List<Int>, titleLines: Int): WholeLayout {
            val top = TOP + TITLE_SIZE * (1 + TITLE_LINE * (titleLines - 1)) + BY_GAP + PicturePen.BY_SIZE + ABOVE_ROWS
            val tries = PER_LINE.map { perLine ->
                val room = WIDTH - 2 * SIDE - BAND - 2 * PADDING
                val width = ((room - (perLine - 1) * GAP) / perLine).coerceAtMost(WIDEST_CARD)
                val rows = sizes.sumOf { rowHeight(it, perLine, width * CARD_SHAPE).toDouble() }.toFloat() + (sizes.size - 1).coerceAtLeast(0) * ROW_GAP
                Try(perLine, width, top + rows + ABOVE_FOOT + FOOT + FOOT_BOTTOM)
            }
            val best = tries.firstOrNull { it.height <= FOUR_BY_FIVE && it.cardWidth >= SMALLEST_WISHED }
                ?: tries.lastOrNull { it.cardWidth >= SMALLEST_WISHED }?.takeIf { it.height <= TALLEST }
                ?: tries.firstOrNull { it.height <= TALLEST }
                ?: tries.last()
            return WholeLayout(best.perLine, best.cardWidth, top, ceil(best.height).toInt().coerceAtLeast(SHORTEST))
        }

        private fun rowHeight(cards: Int, perLine: Int, cardHeight: Float): Float {
            if (cards == 0) return EMPTY_ROW
            val lines = (cards + perLine - 1) / perLine
            return 2 * PADDING + lines * cardHeight + (lines - 1) * GAP
        }
    }

    private class Try(val perLine: Int, val cardWidth: Float, val height: Float)
}
