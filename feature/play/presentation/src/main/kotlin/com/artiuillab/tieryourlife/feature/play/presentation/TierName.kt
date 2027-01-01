package com.artiuillab.tieryourlife.feature.play.presentation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.artiuillab.tieryourlife.core.theme.ui.saying
import java.text.BreakIterator

private const val SMALLEST_SP = 10f

/** A tier's name on a small plate, on one line: smaller until it fits, and only its first letter when even 10 sp does not. */
@Composable
internal fun TierName(label: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val width = constraints.maxWidth
        val bold = style.copy(fontWeight = FontWeight.Bold).saying(label)
        val (text, fitted) = remember(label, bold, width, measurer) { fitted(measurer, label, bold, width) }
        Text(text = text, style = fitted, color = color, maxLines = 1, softWrap = false)
    }
}

private fun fitted(measurer: TextMeasurer, label: String, style: TextStyle, width: Int): Pair<String, TextStyle> {
    var size = style.fontSize.value
    while (size >= SMALLEST_SP) {
        val smaller = style.copy(fontSize = size.sp)
        if (measurer.measure(label, smaller, softWrap = false, maxLines = 1).size.width <= width) return label to smaller
        size--
    }
    return firstLetter(label) to style
}

/** What a reader sees as one letter, which can be several characters. */
internal fun firstLetter(label: String): String {
    val end = BreakIterator.getCharacterInstance().apply { setText(label) }.next()
    return if (end == BreakIterator.DONE) label else label.substring(0, end)
}
