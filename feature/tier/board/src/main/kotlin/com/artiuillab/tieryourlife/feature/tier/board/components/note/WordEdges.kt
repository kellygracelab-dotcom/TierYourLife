package com.artiuillab.tieryourlife.feature.tier.board.components.note

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.VerticalAlignmentLine
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.LayoutDirection

private val WordLeft = VerticalAlignmentLine(::minOf)
private val WordRight = VerticalAlignmentLine(::maxOf)

/** On the word of a button, for [wordInset] and [wordFirst] to know where it stands in it. */
internal fun Modifier.wordEdges() = layout { measurable, constraints ->
    val word = measurable.measure(constraints)
    layout(word.width, word.height, mapOf(WordLeft to 0, WordRight to word.width)) { word.place(0, 0) }
}

/** How far into a button its word begins: more than the padding where the word is short. */
internal fun Placeable.wordInset(direction: LayoutDirection): Int {
    val line = this[if (direction == LayoutDirection.Ltr) WordLeft else WordRight]
    return when {
        line == AlignmentLine.Unspecified -> 0
        direction == LayoutDirection.Ltr -> line
        else -> width - line
    }
}

/** A button whose word, not its edge, stands where the lines above begin; what is pressed stays as large. */
internal fun Modifier.wordFirst() = layout { measurable, constraints ->
    val button = measurable.measure(constraints)
    val inset = button.wordInset(layoutDirection)
    layout(button.width - inset, button.height) { button.placeRelative(-inset, 0) }
}
