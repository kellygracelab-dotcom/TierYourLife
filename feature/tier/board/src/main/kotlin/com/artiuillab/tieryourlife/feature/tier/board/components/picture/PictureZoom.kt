package com.artiuillab.tieryourlife.feature.tier.board.components.picture

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import kotlin.math.abs
import kotlin.math.max

/** How close one picture is looked at, and which part of it; [frame] is where the whole picture stands on the page. */
@Stable
internal class PictureZoom {
    var scale by mutableFloatStateOf(WHOLE)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    var frame by mutableStateOf(Rect.Zero)

    val isClose: Boolean get() = scale > WHOLE

    /** [by] times closer with the point under [at] kept under it, then moved by [pan]. */
    fun change(by: Float, pan: Offset, at: Offset) {
        val next = (scale * by).coerceIn(WHOLE, CLOSEST)
        val around = at - frame.center
        offset = held(around - (around - offset) * (next / scale) + pan, next)
        scale = next
    }

    fun toggle(at: Offset) = if (isClose) reset() else change(DOUBLE_TAP, Offset.Zero, at)

    fun reset() {
        scale = WHOLE
        offset = Offset.Zero
    }

    /** The picture's frame never leaves the page's middle uncovered. */
    private fun held(wanted: Offset, at: Float): Offset {
        val x = max(0f, frame.width * (at - WHOLE) / 2)
        val y = max(0f, frame.height * (at - WHOLE) / 2)
        return Offset(wanted.x.coerceIn(-x, x), wanted.y.coerceIn(-y, y))
    }
}

internal const val WHOLE = 1f
internal const val CLOSEST = 4f
internal const val DOUBLE_TAP = 2.5f

/** What a finger on the page is doing; a sideways one is the pager's. */
private enum class Finger { Undecided, Pulling, Pager }

/**
 * Two fingers zoom and, once closer, one moves the picture; one finger going down pulls the page away to close it.
 * Anything sideways is left to the pager.
 */
internal suspend fun PointerInputScope.detectPictureGestures(zoom: PictureZoom, onPull: (Float) -> Unit, onLetGo: (velocity: Float) -> Unit) =
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val tracker = VelocityTracker().apply { addPointerInputChange(down) }
        var finger = Finger.Undecided
        var travelled = Offset.Zero
        do {
            val event = awaitPointerEvent()
            val pan = event.calculatePan()
            val held = event.changes.count { it.pressed }
            if (finger != Finger.Pulling && (held > 1 || zoom.isClose)) {
                val at = event.calculateCentroid(useCurrent = false)
                if (at != Offset.Unspecified) zoom.change(event.calculateZoom(), pan, at)
                event.changes.forEach { if (it.positionChanged()) it.consume() }
            } else {
                travelled += pan
                if (finger == Finger.Undecided) finger = decide(travelled, viewConfiguration.touchSlop)
                if (finger == Finger.Pulling) {
                    event.changes.firstOrNull { it.id == down.id }?.let(tracker::addPointerInputChange)
                    onPull(pan.y)
                    event.changes.forEach { it.consume() }
                }
            }
        } while (event.changes.any { it.pressed })
        if (finger == Finger.Pulling) onLetGo(tracker.calculateVelocity().y)
    }

private fun decide(travelled: Offset, slop: Float): Finger = when {
    travelled.getDistance() <= slop -> Finger.Undecided
    travelled.y > abs(travelled.x) -> Finger.Pulling
    else -> Finger.Pager
}
