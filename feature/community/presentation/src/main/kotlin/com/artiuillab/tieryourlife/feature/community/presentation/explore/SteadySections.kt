package com.artiuillab.tieryourlife.feature.community.presentation.explore

import com.artiuillab.tieryourlife.feature.community.domain.model.Section

/**
 * The tiles as they were first drawn, for as long as this visit lasts (Danylo, 24.12: they swapped places and grew
 * from nine to eleven under the eye). An answer changes what a tile says and shows, and takes away a section that is
 * gone; its order and its new sections come at the next arrival, or at once when what this person follows changed.
 */
internal class SteadySections {
    private var drawn: List<Section>? = null
    private var drawnOn: Int? = null

    fun arrange(answer: List<Section>, visit: Int): List<Section> {
        val before = drawn.takeIf { visit == drawnOn }
        val steady = if (before == null || followed(before) != followed(answer)) answer else asDrawn(before, answer)
        drawn = steady
        drawnOn = visit
        return steady
    }

    private fun followed(sections: List<Section>) = sections.filter { it.following }.mapTo(HashSet()) { it.id }

    private fun asDrawn(before: List<Section>, answer: List<Section>): List<Section> {
        val byId = answer.associateBy { it.id }
        return before.mapNotNull { byId[it.id] }
    }
}
