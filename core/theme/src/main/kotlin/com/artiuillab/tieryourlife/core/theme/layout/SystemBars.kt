package com.artiuillab.tieryourlife.core.theme.layout

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * The app draws behind the system bars, so every screen keeps clear of them
 * itself, once, by one rule:
 *
 * - The status bar belongs to the screen, never to a bar that scrolls away.
 *   A header that leaves with the content leaves its inset behind
 *   ([BarredScreen] pads the container, not the bar), or whatever is pinned
 *   under the header slides up beneath the clock.
 *   Its room is [statusBarRoom], kept while the bar is hidden: Samsung's share
 *   window hides it, and the page behind jumped up by its height.
 * - The navigation bar belongs to the end of what scrolls: a list, grid,
 *   board or column ends with [systemBarsContentPadding], so its last item can
 *   scroll clear of the bar and nothing sits under it at rest.
 * - The sides are the app root's: it pads for the cutout and a sideways
 *   navigation bar once, so nothing below adds them again.
 *
 * - The keyboard belongs to what is typed for: a list of results ends above
 *   it ([systemBarsContentPadding] with aboveKeyboard), since the window
 *   drawn behind the bars is not made shorter for it either.
 *
 * Where a bar is absent the inset is zero, so none of this leaves a gap.
 */

/** Padding for the status bar, the same whether the bar is shown or some window over this one has hidden it. */
@OptIn(ExperimentalLayoutApi::class)
fun Modifier.statusBarRoom(): Modifier = composed { windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility) }

/** [safeDrawing] with the status bar's room kept as [statusBarRoom] keeps it. */
@OptIn(ExperimentalLayoutApi::class)
val WindowInsets.Companion.steadySafeDrawing: WindowInsets
    @Composable get() = safeDrawing.union(statusBarsIgnoringVisibility)

/**
 * The padding a scrolling list needs at its end: [bottom] for whatever floats
 * over it (a button, a strip), plus the navigation bar under it. The keyboard
 * already covers the bar when it is up, so the bar is not added twice then.
 * [aboveKeyboard] ends the list above the keyboard instead, for results
 * that are read while still typing.
 */
@Composable
fun systemBarsContentPadding(
    start: Dp = 0.dp,
    top: Dp = 0.dp,
    end: Dp = 0.dp,
    bottom: Dp = 0.dp,
    aboveKeyboard: Boolean = false,
): PaddingValues = PaddingValues(
    start = start,
    top = top,
    end = end,
    bottom = bottom + if (aboveKeyboard) keyboardOrNavigationBarBottom() else navigationBarBottom(),
)

/** How tall the navigation bar is at the bottom of the window, or zero: gesture navigation, a sideways phone, a cover screen. */
@Composable
fun navigationBarBottom(): Dp = WindowInsets.navigationBars.exclude(WindowInsets.ime).asPaddingValues().calculateBottomPadding()

/** The keyboard while it is up, the navigation bar otherwise: whichever covers the bottom of the window. */
@Composable
private fun keyboardOrNavigationBarBottom(): Dp =
    WindowInsets.navigationBars.union(WindowInsets.ime).asPaddingValues().calculateBottomPadding()
