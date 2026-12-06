package com.artiuillab.tieryourlife.feature.tier.presentation.navigation

import androidx.lifecycle.SavedStateHandle
import kotlinx.serialization.Serializable

sealed interface Route {
    /** [community] rides in the route: the rail navigates here to switch tabs, and a rail that could not say which would work from one of them only. */
    @Serializable
    /** [makeBoard] rides in the route so exactly one screen sees it; a counter above the graph was read by the screen being left as well. */
    data class TierLists(val community: Boolean = false, val makeBoard: Boolean = false) : Route

    @Serializable
    /** [focusTierId] is the tier the board opens on, when the cover handed it over; [fresh] when New list just made it. */
    data class TierDetail(val tierListId: Long, val focusTierId: Long? = null, val fresh: Boolean = false, val firstBoard: Boolean = false, val focusPoolCardId: Long? = null) : Route

    @Serializable
    data class CoverPicker(val tierListId: Long) : Route

    /** The board's cover, or with [itemId] one card's picture. */
    @Serializable
    data class AdjustCover(val tierListId: Long, val itemId: Long? = null) : Route

    @Serializable
    data class TopicPicker(val tierListId: Long) : Route

    @Serializable
    data object Trash : Route
}

/**
 * The route read straight from the handle, by property name, as Navigation
 * stores it. toRoute() would do the same through Android's Bundle, which
 * keeps a view model off the JVM. RouteFromHandleTest holds the two equal.
 */
internal fun SavedStateHandle.tierDetailRoute() = Route.TierDetail(
    tierListId = required(Route.TierDetail::tierListId.name),
    focusTierId = get<Long>(Route.TierDetail::focusTierId.name),
    fresh = get<Boolean>(Route.TierDetail::fresh.name) ?: false,
    firstBoard = get<Boolean>(Route.TierDetail::firstBoard.name) ?: false,
    focusPoolCardId = get<Long>(Route.TierDetail::focusPoolCardId.name),
)

internal fun SavedStateHandle.coverPickerRoute() = Route.CoverPicker(tierListId = required(Route.CoverPicker::tierListId.name))

internal fun SavedStateHandle.adjustCoverRoute() = Route.AdjustCover(
    tierListId = required(Route.AdjustCover::tierListId.name),
    itemId = get<Long>(Route.AdjustCover::itemId.name),
)

internal fun SavedStateHandle.topicPickerRoute() = Route.TopicPicker(tierListId = required(Route.TopicPicker::tierListId.name))

private fun <T : Any> SavedStateHandle.required(key: String): T =
    checkNotNull(get<T>(key)) { "Route argument $key is missing" }
