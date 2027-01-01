package com.artiuillab.tieryourlife.core.theme.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * The name on a card without a picture, broken only between words. Hyphenation
 * alone did not stop "Ex Machina" becoming "Machin / a" on a narrow card: a
 * proper noun has no hyphenation point, so the line breaker cut it anywhere.
 * Here the type steps down until every word fits on one line, never below
 * [smallest]; a word too long even then ends in an ellipsis.
 */
@Composable
fun CardLabel(
    text: String,
    style: TextStyle,
    color: Color,
    maxLines: Int,
    modifier: Modifier = Modifier,
    smallest: TextUnit = 6.sp,
) {
    val said = style.saying(text)
    BoxWithConstraints(modifier) {
        val measurer = rememberTextMeasurer()
        val width = constraints.maxWidth
        val (shown, fitted) = remember(text, said, width) {
            val words = text.split(' ').filter { it.isNotBlank() }
            if (words.isEmpty() || !said.fontSize.isSp) return@remember text to said
            fun at(size: Float): TextStyle = said.copy(
                fontSize = size.sp,
                lineHeight = if (said.lineHeight.isSp) (said.lineHeight.value * size / said.fontSize.value).sp else said.lineHeight,
            )
            fun fits(word: String, candidate: TextStyle): Boolean =
                measurer.measure(word, candidate, softWrap = false, maxLines = 1).size.width <= width
            // Down in half-points until every word sits on one line: a ratio
            // alone landed a hair too wide and the breaker still cut the word.
            var size = said.fontSize.value
            while (size > smallest.value && !words.all { fits(it, at(size)) }) size -= STEP
            val last = at(size.coerceAtLeast(smallest.value))
            val whole = words.all { fits(it, last) }
            (if (whole) text else words.joinToString(" ") { word -> cutToFit(word) { fits(it, last) } }) to last
        }
        Text(
            text = shown,
            // A screen reader says the whole name.
            modifier = if (shown == text) Modifier else Modifier.clearAndSetSemantics { this.text = AnnotatedString(text) },
            style = fitted.copy(hyphens = Hyphens.None, lineBreak = LineBreak.Paragraph),
            color = color,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/** [word], or as much of its start as [fits] with an ellipsis after it. */
internal fun cutToFit(word: String, fits: (String) -> Boolean): String {
    if (fits(word)) return word
    val kept = (word.length - 1 downTo 1).firstOrNull { fits(word.take(it) + ELLIPSIS) } ?: 1
    return word.take(kept) + ELLIPSIS
}

private const val ELLIPSIS = "…"
private const val STEP = 0.5f
