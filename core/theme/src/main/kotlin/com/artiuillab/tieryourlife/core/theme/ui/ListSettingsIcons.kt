package com.artiuillab.tieryourlife.core.theme.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp

private const val LINE = 1.7f

private fun line(scale: Float) = Stroke(LINE * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun path(scale: Float, vararg points: Pair<Float, Float>) = Path().apply {
    points.forEachIndexed { index, (x, y) -> if (index == 0) moveTo(x * scale, y * scale) else lineTo(x * scale, y * scale) }
}

/** schedule: a clock, something waits for its time or for a check. */
@Composable
fun ScheduleIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { s ->
    val stroke = Stroke(1.8f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawCircle(color, 8.5f * s, Offset(12f * s, 12f * s), style = stroke)
    drawPath(path(s, 12f to 7.5f, 12f to 12f, 15f to 14f), color, style = stroke)
}

/** folder: the section a list is filed under. */
@Composable
fun FolderIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize, autoMirror = true) { s ->
    val folder = path(s, 3.5f to 6f, 9.5f to 6f, 11.5f to 8f, 20.5f to 8f, 20.5f to 18.5f, 3.5f to 18.5f).apply { close() }
    drawPath(folder, color, style = line(s))
}

/** sell: a tag, the topic inside the section. */
@Composable
fun TagIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize, autoMirror = true) { s ->
    val tag = path(s, 12.5f to 4f, 20f to 4f, 20f to 11.5f, 11.5f to 20f, 4f to 12.5f).apply { close() }
    drawPath(tag, color, style = line(s))
    drawCircle(color, 1.3f * s, Offset(16.3f * s, 7.7f * s))
}

/** A card with a strip of words at its foot. */
@Composable
fun NameStripIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { s ->
    drawRoundRect(color, Offset(5.5f * s, 4f * s), Size(13f * s, 16f * s), CornerRadius(2f * s), line(s))
    drawLine(color, Offset(9f * s, 16f * s), Offset(15f * s, 16f * s), LINE * s, StrokeCap.Round)
}

/** A card with its corner folded over. */
@Composable
fun FoldedCornerIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize, autoMirror = true) { s ->
    drawPath(path(s, 13f to 4f, 5.5f to 4f, 5.5f to 20f, 18.5f to 20f, 18.5f to 9.5f).apply { close() }, color, style = line(s))
    drawPath(path(s, 13f to 4f, 13f to 9.5f, 18.5f to 9.5f), color, style = line(s))
}

/** A sheet of paper with words on it. */
@Composable
fun WrittenSheetIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize, autoMirror = true) { s ->
    drawRoundRect(color, Offset(5f * s, 3.5f * s), Size(14f * s, 17f * s), CornerRadius(2f * s), line(s))
    listOf(8f to 16f, 12f to 16f, 16f to 13f).forEach { (y, end) ->
        drawLine(color, Offset(8f * s, y * s), Offset(end * s, y * s), LINE * s, StrokeCap.Round)
    }
}

/** error: something did not work. */
@Composable
fun FailedIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { s ->
    drawCircle(color, 8.5f * s, Offset(12f * s, 12f * s), style = line(s))
    drawLine(color, Offset(12f * s, 7.5f * s), Offset(12f * s, 12.8f * s), LINE * s, StrokeCap.Round)
    drawCircle(color, s, Offset(12f * s, 16f * s))
}
