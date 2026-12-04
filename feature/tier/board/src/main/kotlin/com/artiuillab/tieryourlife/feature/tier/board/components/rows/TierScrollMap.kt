package com.artiuillab.tieryourlife.feature.tier.board.components.rows

/** Pixel offsets for the full tier rows, including posters outside the current viewport. */
internal class TierScrollMap(
    private val lines: List<Int>,
    heights: List<Int>,
    private val padding: Int,
    private val pitch: Int,
    gap: Int,
) {
    private val starts = IntArray(heights.size)
    val height: Int

    init {
        var top = 0
        for ((index, rowHeight) in heights.withIndex()) {
            starts[index] = top
            top += rowHeight + gap
        }
        height = if (heights.isEmpty()) 0 else top - gap
    }

    fun offset(index: Int, within: Int): Int = (starts.getOrNull(index) ?: height) + within

    fun tierAt(pixel: Int): Int {
        val found = starts.binarySearch(pixel)
        return if (found >= 0) found else (-found - 2).coerceAtLeast(0)
    }

    fun within(index: Int, pixel: Int): Int = pixel - starts[index]

    fun lineAt(index: Int, pixel: Int): Int = (1 + (within(index, pixel) - padding).coerceAtLeast(0) / pitch).coerceAtMost(lines[index])

    fun linesIn(index: Int): Int = lines[index]
}
