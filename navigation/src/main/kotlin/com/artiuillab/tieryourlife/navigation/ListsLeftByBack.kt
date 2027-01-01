package com.artiuillab.tieryourlife.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first

/**
 * Tells a list that the person went back from it: by the arrow, the system's button or the gesture alike.
 * Not when another screen took its place, and not when the app was closed over it.
 */
internal class ListsLeftByBack {
    private class Open(val entry: NavBackStackEntry, val tell: () -> Unit)

    private val open = mutableMapOf<String, Open>()
    private var top: String? = null
    private var beneath: String? = null
    private var waiting: (() -> Unit)? = null

    fun shown(entry: NavBackStackEntry, tell: () -> Unit) {
        open[entry.id] = Open(entry, tell)
    }

    fun arrivedAt(current: String, under: String?) {
        if (current != top) {
            waiting = if (current == beneath) open.remove(top)?.tell ?: waiting else null
            // Replaced rather than left: nobody comes back from those.
            open.values.removeAll { it.entry.lifecycle.currentState == Lifecycle.State.DESTROYED }
        }
        top = current
        beneath = under
    }

    fun settled() {
        val tell = waiting
        waiting = null
        tell?.invoke()
    }
}

@Composable
internal fun TellListsLeftByBack(navController: NavController, lists: ListsLeftByBack) {
    LaunchedEffect(navController, lists) {
        navController.currentBackStackEntryFlow.collectLatest { entry ->
            lists.arrivedAt(entry.id, navController.previousBackStackEntry?.id)
            // Resumed only once the list has slid away.
            entry.lifecycle.currentStateFlow.first { it == Lifecycle.State.RESUMED }
            lists.settled()
        }
    }
}
