package com.artiuillab.tieryourlife.core.theme.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun BackIcon() {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    VectorIcon(24.dp, autoMirror = true) { scale ->
        drawLine(color, Offset(19f * scale, 12f * scale), Offset(5f * scale, 12f * scale), 1.7f * scale, StrokeCap.Round)
        drawLine(color, Offset(11f * scale, 6f * scale), Offset(5f * scale, 12f * scale), 1.7f * scale, StrokeCap.Round)
        drawLine(color, Offset(5f * scale, 12f * scale), Offset(11f * scale, 18f * scale), 1.7f * scale, StrokeCap.Round)
    }
}

@Composable
fun PencilIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { scale ->
    drawLine(color, Offset(4f * scale, 20f * scale), Offset(8f * scale, 19f * scale), 1.7f * scale, StrokeCap.Round)
    drawLine(color, Offset(7f * scale, 19.5f * scale), Offset(19f * scale, 7.5f * scale), 1.7f * scale, StrokeCap.Round)
    drawLine(color, Offset(4.5f * scale, 19.5f * scale), Offset(16.5f * scale, 5f * scale), 1.7f * scale, StrokeCap.Round)
    drawLine(color, Offset(16.5f * scale, 5f * scale), Offset(19f * scale, 7.5f * scale), 1.7f * scale, StrokeCap.Round)
}

@Composable
fun CheckIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { scale ->
    val stroke = 1.8f * scale
    drawLine(color, Offset(4f * scale, 12.5f * scale), Offset(9f * scale, 17.5f * scale), stroke, StrokeCap.Round)
    drawLine(color, Offset(9f * scale, 17.5f * scale), Offset(20f * scale, 6f * scale), stroke, StrokeCap.Round)
}

@Composable
fun DeleteOutlineIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { scale ->
    val stroke = 1.6f * scale
    drawLine(color, Offset(4f * scale, 7f * scale), Offset(20f * scale, 7f * scale), stroke, StrokeCap.Round)
    drawLine(color, Offset(9f * scale, 4f * scale), Offset(15f * scale, 4f * scale), stroke, StrokeCap.Round)
    drawRoundRect(
        color,
        Offset(6f * scale, 7f * scale),
        Size(12f * scale, 13f * scale),
        CornerRadius(2f * scale),
        style = Stroke(stroke),
    )
    drawLine(color, Offset(10f * scale, 10f * scale), Offset(10f * scale, 17f * scale), stroke, StrokeCap.Round)
    drawLine(color, Offset(14f * scale, 10f * scale), Offset(14f * scale, 17f * scale), stroke, StrokeCap.Round)
}

@Composable
fun SouthIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { scale ->
    val stroke = 1.7f * scale
    drawLine(color, Offset(12f * scale, 4f * scale), Offset(12f * scale, 20f * scale), stroke, StrokeCap.Round)
    drawLine(color, Offset(12f * scale, 20f * scale), Offset(6f * scale, 14f * scale), stroke, StrokeCap.Round)
    drawLine(color, Offset(12f * scale, 20f * scale), Offset(18f * scale, 14f * scale), stroke, StrokeCap.Round)
}

@Composable
fun DeleteFilledIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { scale ->
    drawRoundRect(color, Offset(9f * scale, 3.5f * scale), Size(6f * scale, 2.5f * scale), CornerRadius(1f * scale))
    drawRoundRect(color, Offset(4f * scale, 6f * scale), Size(16f * scale, 2f * scale), CornerRadius(1f * scale))
    drawRoundRect(color, Offset(6f * scale, 8f * scale), Size(12f * scale, 12f * scale), CornerRadius(2f * scale))
}

@Composable
fun CategoryIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { scale ->
    val stroke = 1.7f * scale
    listOf(6f, 12f, 18f).forEach { y ->
        drawLine(color, Offset(4f * scale, y * scale), Offset(4f * scale, y * scale), stroke, StrokeCap.Round)
        drawLine(color, Offset(8f * scale, y * scale), Offset(20f * scale, y * scale), stroke, StrokeCap.Round)
    }
}

@Composable
fun CoverIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { scale ->
    val stroke = 1.7f * scale
    drawRoundRect(
        color = color,
        topLeft = Offset(4f * scale, 5f * scale),
        size = Size(16f * scale, 14f * scale),
        cornerRadius = CornerRadius(2f * scale),
        style = Stroke(stroke),
    )
    drawLine(color, Offset(6f * scale, 16f * scale), Offset(11f * scale, 10f * scale), stroke, StrokeCap.Round)
    drawLine(color, Offset(11f * scale, 10f * scale), Offset(18f * scale, 16f * scale), stroke, StrokeCap.Round)
    drawCircle(color, radius = 1.4f * scale, center = Offset(15f * scale, 9f * scale))
}

@Composable
fun ChevronRightIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize, autoMirror = true) { scale ->
    val stroke = 1.7f * scale
    drawLine(color, Offset(9f * scale, 6f * scale), Offset(15f * scale, 12f * scale), stroke, StrokeCap.Round)
    drawLine(color, Offset(15f * scale, 12f * scale), Offset(9f * scale, 18f * scale), stroke, StrokeCap.Round)
}

@Composable
fun LockIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { scale ->
    val stroke = 1.7f * scale
    drawRoundRect(
        color,
        topLeft = Offset(5f * scale, 10.5f * scale),
        size = Size(14f * scale, 10f * scale),
        cornerRadius = CornerRadius(2f * scale),
        style = Stroke(stroke),
    )
    drawArc(color, 180f, 180f, false, Offset(8f * scale, 4f * scale), Size(8f * scale, 8f * scale), style = Stroke(stroke))
    drawLine(color, Offset(8f * scale, 8f * scale), Offset(8f * scale, 10.5f * scale), stroke)
    drawLine(color, Offset(16f * scale, 8f * scale), Offset(16f * scale, 10.5f * scale), stroke)
}

@Composable
fun TuneIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize, autoMirror = true) { scale ->
    val trackStroke = 1.3f * scale
    val knobStroke = 1.8f * scale
    drawLine(color, Offset(4f * scale, 6f * scale), Offset(20f * scale, 6f * scale), trackStroke, StrokeCap.Round)
    drawLine(color, Offset(8f * scale, 3.5f * scale), Offset(8f * scale, 8.5f * scale), knobStroke, StrokeCap.Round)
    drawLine(color, Offset(4f * scale, 12f * scale), Offset(20f * scale, 12f * scale), trackStroke, StrokeCap.Round)
    drawLine(color, Offset(16f * scale, 9.5f * scale), Offset(16f * scale, 14.5f * scale), knobStroke, StrokeCap.Round)
    drawLine(color, Offset(4f * scale, 18f * scale), Offset(20f * scale, 18f * scale), trackStroke, StrokeCap.Round)
    drawLine(color, Offset(11f * scale, 15.5f * scale), Offset(11f * scale, 20.5f * scale), knobStroke, StrokeCap.Round)
}

@Composable
fun ContrastIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { scale ->
    drawArc(
        color,
        startAngle = -90f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(3f * scale, 3f * scale),
        size = Size(18f * scale, 18f * scale),
    )
    drawCircle(color, radius = 9f * scale, center = Offset(12f * scale, 12f * scale), style = Stroke(1.5f * scale))
}

@Composable
fun GridViewIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { scale ->
    val cell = CornerRadius(1.5f * scale)
    drawRoundRect(color, Offset(4f * scale, 4f * scale), Size(7f * scale, 7f * scale), cell)
    drawRoundRect(color, Offset(13f * scale, 4f * scale), Size(7f * scale, 7f * scale), cell)
    drawRoundRect(color, Offset(4f * scale, 13f * scale), Size(7f * scale, 7f * scale), cell)
    drawRoundRect(color, Offset(13f * scale, 13f * scale), Size(7f * scale, 7f * scale), cell)
}

@Composable
fun ViewCarouselIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { scale ->
    val corner = CornerRadius(1.5f * scale)
    drawRoundRect(color, Offset(2f * scale, 8f * scale), Size(4f * scale, 8f * scale), corner)
    drawRoundRect(color, Offset(8f * scale, 4f * scale), Size(8f * scale, 16f * scale), corner)
    drawRoundRect(color, Offset(18f * scale, 8f * scale), Size(4f * scale, 8f * scale), corner)
}

@Composable
fun FormatListNumberedIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize, autoMirror = true) { scale ->
    val stroke = 1.6f * scale
    repeat(3) { row ->
        val y = (6f + row * 6f) * scale
        drawCircle(color, radius = 1f * scale, center = Offset(4.5f * scale, y))
        drawLine(color, Offset(9f * scale, y), Offset(20f * scale, y), stroke, StrokeCap.Round)
    }
}

/** Three bars of a podium: other people's placings. */
@Composable
fun LeaderboardIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { scale ->
    val stroke = Stroke(width = 1.6f * scale)
    val corner = CornerRadius(1f * scale)
    drawRoundRect(color, Offset(3f * scale, 11f * scale), Size(6f * scale, 9f * scale), corner, style = stroke)
    drawRoundRect(color, Offset(9f * scale, 5f * scale), Size(6f * scale, 15f * scale), corner, style = stroke)
    drawRoundRect(color, Offset(15f * scale, 14f * scale), Size(6f * scale, 6f * scale), corner, style = stroke)
}

@Composable
fun ExpandLessIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { scale ->
    val stroke = 1.7f * scale
    drawLine(color, Offset(6f * scale, 15f * scale), Offset(12f * scale, 9f * scale), stroke, StrokeCap.Round)
    drawLine(color, Offset(12f * scale, 9f * scale), Offset(18f * scale, 15f * scale), stroke, StrokeCap.Round)
}

@Composable
fun ImagePlaceholderIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { scale ->
    val stroke = 1.5f * scale
    drawRoundRect(
        color,
        Offset(3f * scale, 4f * scale),
        Size(18f * scale, 16f * scale),
        CornerRadius(2f * scale),
        style = Stroke(stroke),
    )
    drawCircle(color, radius = 1.6f * scale, center = Offset(8f * scale, 9.5f * scale))
    drawLine(color, Offset(5f * scale, 17f * scale), Offset(10.5f * scale, 11f * scale), stroke, StrokeCap.Round)
    drawLine(color, Offset(10.5f * scale, 11f * scale), Offset(14f * scale, 14.5f * scale), stroke, StrokeCap.Round)
    drawLine(color, Offset(14f * scale, 14.5f * scale), Offset(19f * scale, 9.5f * scale), stroke, StrokeCap.Round)
    drawLine(color, Offset(19f * scale, 9.5f * scale), Offset(21f * scale, 12f * scale), stroke, StrokeCap.Round)
}

/** Material's link: two open loops and the bar between them, for a picture's address (Codex review 22.12, point 5). */
@Composable
fun LinkIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { scale ->
    drawChain(color, scale)
    drawLine(color, Offset(8f * scale, 12f * scale), Offset(16f * scale, 12f * scale), 1.6f * scale, StrokeCap.Round)
}

/** The same chain, broken and struck through: a link that stops opening. */
@Composable
fun LinkOffIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { scale ->
    drawChain(color, scale)
    drawLine(color, Offset(5f * scale, 3.5f * scale), Offset(19f * scale, 20.5f * scale), 1.6f * scale, StrokeCap.Round)
}

private fun DrawScope.drawChain(color: Color, scale: Float) {
    val stroke = Stroke(1.6f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val left = Path().apply {
        moveTo(10.5f * scale, 7.5f * scale)
        lineTo(7f * scale, 7.5f * scale)
        cubicTo(4.5f * scale, 7.5f * scale, 2.5f * scale, 9.5f * scale, 2.5f * scale, 12f * scale)
        cubicTo(2.5f * scale, 14.5f * scale, 4.5f * scale, 16.5f * scale, 7f * scale, 16.5f * scale)
        lineTo(10.5f * scale, 16.5f * scale)
    }
    val right = Path().apply {
        moveTo(13.5f * scale, 7.5f * scale)
        lineTo(17f * scale, 7.5f * scale)
        cubicTo(19.5f * scale, 7.5f * scale, 21.5f * scale, 9.5f * scale, 21.5f * scale, 12f * scale)
        cubicTo(21.5f * scale, 14.5f * scale, 19.5f * scale, 16.5f * scale, 17f * scale, 16.5f * scale)
        lineTo(13.5f * scale, 16.5f * scale)
    }
    drawPath(left, color, style = stroke)
    drawPath(right, color, style = stroke)
}

@Composable
fun ClipboardIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { scale ->
    val stroke = Stroke(1.6f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val board = Path().apply {
        moveTo(9f * scale, 5f * scale)
        lineTo(5.5f * scale, 5f * scale)
        lineTo(5.5f * scale, 20f * scale)
        lineTo(18.5f * scale, 20f * scale)
        lineTo(18.5f * scale, 5f * scale)
        lineTo(15f * scale, 5f * scale)
    }
    val clip = Path().apply {
        moveTo(9f * scale, 3.5f * scale)
        lineTo(15f * scale, 3.5f * scale)
        lineTo(15f * scale, 7.5f * scale)
        lineTo(9f * scale, 7.5f * scale)
        close()
    }
    drawPath(board, color, style = stroke)
    drawPath(clip, color, style = stroke)
}

@Composable
fun PhotoLibraryIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize, autoMirror = true) { scale ->
    val stroke = 1.4f * scale
    drawRoundRect(
        color,
        Offset(3f * scale, 6f * scale),
        Size(13f * scale, 13f * scale),
        CornerRadius(2f * scale),
        style = Stroke(stroke),
    )
    drawLine(color, Offset(8f * scale, 3f * scale), Offset(19f * scale, 3f * scale), stroke, StrokeCap.Round)
    drawLine(color, Offset(19f * scale, 3f * scale), Offset(19f * scale, 14f * scale), stroke, StrokeCap.Round)
    drawCircle(color, radius = 1.3f * scale, center = Offset(7f * scale, 10.5f * scale))
    drawLine(color, Offset(5f * scale, 17f * scale), Offset(9.5f * scale, 12.5f * scale), stroke, StrokeCap.Round)
    drawLine(color, Offset(9.5f * scale, 12.5f * scale), Offset(16f * scale, 19f * scale), stroke, StrokeCap.Round)
}

@Composable
fun AutoAwesomeIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { scale ->
    drawSparkle(color, scale)
}

fun DrawScope.drawSparkle(
    color: Color,
    scale: Float,
    centerX: Float = 12f,
    centerY: Float = 12f,
    outerRadius: Float = 9f,
    innerRadius: Float = 3.6f,
) {
    val path = Path()
    for (index in 0 until STAR_POINTS) {
        val angleDegrees = -90.0 + index * 45.0
        val radius = if (index % 2 == 0) outerRadius else innerRadius
        val angleRadians = Math.toRadians(angleDegrees)
        val x = (centerX + radius * cos(angleRadians)).toFloat() * scale
        val y = (centerY + radius * sin(angleRadians)).toFloat() * scale
        if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}

/** open_in_new: a box with an arrow leaving it by the top corner. */
@Composable
fun OpenInNewIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize, autoMirror = true) { scale ->
    val stroke = 1.8f * scale
    fun at(x: Float, y: Float) = Offset(x * scale, y * scale)
    val box = listOf(at(11f, 5f), at(5f, 5f), at(5f, 19f), at(19f, 19f), at(19f, 13f))
    box.zipWithNext { a, b -> drawLine(color, a, b, stroke, StrokeCap.Round) }
    drawLine(color, at(11f, 13f), at(19f, 5f), stroke, StrokeCap.Round)
    drawLine(color, at(14f, 5f), at(19f, 5f), stroke, StrokeCap.Round)
    drawLine(color, at(19f, 5f), at(19f, 10f), stroke, StrokeCap.Round)
}

@Composable
fun ShareIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { scale ->
    val stroke = 1.8f * scale
    val right = Offset(18f * scale, 5f * scale)
    val left = Offset(6f * scale, 12f * scale)
    val bottom = Offset(18f * scale, 19f * scale)
    drawLine(color, right, left, stroke, StrokeCap.Round)
    drawLine(color, left, bottom, stroke, StrokeCap.Round)
    for (node in listOf(right, left, bottom)) drawCircle(color, radius = 2.6f * scale, center = node)
}

/** Two arrows out to opposite corners: a picture on the whole screen. */
@Composable
fun OpenInFullIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { scale ->
    val stroke = 1.8f * scale
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
        drawLine(color, Offset(x1 * scale, y1 * scale), Offset(x2 * scale, y2 * scale), stroke, StrokeCap.Round)
    line(4f, 20f, 20f, 4f)
    line(13f, 4f, 20f, 4f)
    line(20f, 4f, 20f, 11f)
    line(4f, 13f, 4f, 20f)
    line(4f, 20f, 11f, 20f)
}

/** Four corners: what stands between them on the whole screen. */
@Composable
fun FullscreenIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { scale ->
    val stroke = 2f * scale
    for (x in listOf(-1f, 1f)) {
        for (y in listOf(-1f, 1f)) {
            val corner = Offset((12f + 6f * x) * scale, (12f + 6f * y) * scale)
            drawLine(color, corner, corner - Offset(4f * x * scale, 0f), stroke, StrokeCap.Square)
            drawLine(color, corner, corner - Offset(0f, 4f * y * scale), stroke, StrokeCap.Square)
        }
    }
}

/** A five-pointed star drawn as eight alternate outer and inner points. */
private const val STAR_POINTS = 8
