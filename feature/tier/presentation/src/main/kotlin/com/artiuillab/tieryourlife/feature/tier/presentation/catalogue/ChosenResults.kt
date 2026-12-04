package com.artiuillab.tieryourlife.feature.tier.presentation.catalogue

import com.artiuillab.tieryourlife.feature.tier.domain.model.CatalogueItem

/** Results ticked to add, in the order they were ticked, and where each stood in the results when it was. */
data class ChosenResults(
    val items: Map<String, CatalogueItem> = emptyMap(),
    val places: Map<String, Int> = emptyMap(),
) {
    fun toggled(item: CatalogueItem, place: Int): ChosenResults =
        if (item.id in items) {
            ChosenResults(items - item.id, places - item.id)
        } else {
            ChosenResults(items + (item.id to item), if (place >= 0) places + (item.id to place) else places)
        }
}
