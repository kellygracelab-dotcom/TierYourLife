package com.artiuillab.tieryourlife.core.theme.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp

/** Notifications: a bell, in the line weight of the other outline icons. */
@Composable
fun BellIcon(iconSize: Dp, color: Color) = VectorIcon(iconSize) { scale ->
    val stroke = Stroke(1.7f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val bell = Path().apply {
        moveTo(5f * scale, 17f * scale)
        lineTo(19f * scale, 17f * scale)
        lineTo(17.5f * scale, 15f * scale)
        lineTo(17.5f * scale, 10.5f * scale)
        cubicTo(17.5f * scale, 7.3f * scale, 15.1f * scale, 4.8f * scale, 12f * scale, 4.8f * scale)
        cubicTo(8.9f * scale, 4.8f * scale, 6.5f * scale, 7.3f * scale, 6.5f * scale, 10.5f * scale)
        lineTo(6.5f * scale, 15f * scale)
        close()
    }
    drawPath(bell, color, style = stroke)
    drawArc(
        color = color,
        startAngle = 0f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(10f * scale, 17.5f * scale),
        size = Size(4f * scale, 3.2f * scale),
        style = stroke,
    )
    drawLine(color, Offset(12f * scale, 3f * scale), Offset(12f * scale, 4.8f * scale), 1.7f * scale, StrokeCap.Round)
}
