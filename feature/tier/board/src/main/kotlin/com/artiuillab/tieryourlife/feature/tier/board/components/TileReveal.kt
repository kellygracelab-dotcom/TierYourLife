package com.artiuillab.tieryourlife.feature.tier.board.components

import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay

/**
 * How a board's card pictures arrive (design brief of 19.12): the pictures on screen when the board opens come in
 * together, once all of them are there or a second has passed; any after that comes in on its own. While any tile
 * waits, [waiting] is above nought and the one shimmer they share runs.
 */
class TileReveal {
    /** The first screen's pictures may show. */
    var open by mutableStateOf(false)
        private set

    var waiting by mutableIntStateOf(0)
        private set

    private val firstScreen = HashSet<Long>()
    private var firstFrameDrawn = false

    /** A tile started waiting for its picture; one drawn before the first screen opens is part of it. */
    fun started(id: Long) {
        waiting++
        if (!open) firstScreen += id
    }

    /** A tile's picture came, failed, or the tile left. */
    fun settled(id: Long) {
        waiting = (waiting - 1).coerceAtLeast(0)
        if (firstScreen.remove(id) && firstFrameDrawn && firstScreen.isEmpty()) open = true
    }

    internal fun frameDrawn() {
        firstFrameDrawn = true
        if (firstScreen.isEmpty()) open = true
    }

    internal fun timeUp() {
        open = true
    }
}

/** Where no board provides one, every picture shows as it comes. */
val LocalTileReveal = staticCompositionLocalOf<TileReveal?> { null }

/** The waiting tiles' shared shimmer, as SkeletonCard's: read while drawing, so only they redraw. */
val LocalTileShimmer = staticCompositionLocalOf<() -> Float> { { 1f } }

@Composable
internal fun rememberTileReveal(boardId: Long): TileReveal {
    val reveal = remember(boardId) { TileReveal() }
    LaunchedEffect(reveal) {
        withFrameNanos { }
        reveal.frameDrawn()
        delay(FIRST_SCREEN_WAIT_MS)
        reveal.timeUp()
    }
    return reveal
}

@Composable
internal fun rememberTileShimmer(running: Boolean): () -> Float {
    if (!running) return STILL
    val transition = rememberInfiniteTransition(label = "tile shimmer")
    val alpha = transition.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = InfiniteRepeatableSpec(
            animation = keyframes {
                durationMillis = SHIMMER_MILLIS
                1f at 0
                SHIMMER_LOW at SHIMMER_MILLIS / 2
                1f at SHIMMER_MILLIS
            },
            repeatMode = RepeatMode.Restart,
        ),
        label = "tile shimmer alpha",
    )
    return remember(alpha) { { alpha.value } }
}

private val STILL: () -> Float = { 1f }
private const val FIRST_SCREEN_WAIT_MS = 1_000L
private const val SHIMMER_MILLIS = 1_400
private const val SHIMMER_LOW = 0.55f
