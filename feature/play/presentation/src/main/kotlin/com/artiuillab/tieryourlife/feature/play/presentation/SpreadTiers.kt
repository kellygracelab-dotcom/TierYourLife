package com.artiuillab.tieryourlife.feature.play.presentation

import com.artiuillab.tieryourlife.feature.tier.domain.model.DefaultTierColors
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository

/** S to D, for a board that has one tier; an id below zero is a tier the board does not have yet. */
private val LETTERS = listOf(
    letter(-1, "S", DefaultTierColors.S_LIGHT, DefaultTierColors.S_DARK),
    letter(-2, "A", DefaultTierColors.A_LIGHT, DefaultTierColors.A_DARK),
    letter(-3, "B", DefaultTierColors.B_LIGHT, DefaultTierColors.B_DARK),
    letter(-4, "C", DefaultTierColors.C_LIGHT, DefaultTierColors.C_DARK),
    letter(-5, "D", DefaultTierColors.D_LIGHT, DefaultTierColors.D_DARK),
)

private fun letter(id: Long, label: String, light: String, dark: String) = CardGroup(id, label, null, light, dark, count = 0, isPool = false)

/**
 * "Place into S–D": where a board of one tier can be played into (design brief
 * of 22.12). Its own tier stays under the letters, or stands for its letter when
 * it is named by one. Null for a board of any other shape.
 */
internal fun spreadOf(board: TierList): PlaceInto? {
    val own = destinationsOf(board).singleOrNull() ?: return null
    val letters = LETTERS.map { if (it.label == own.label.trim().uppercase()) own else it }
    return PlaceInto(tiers = if (own in letters) letters else letters + own, range = LETTERS.indices, leaves = false)
}

internal val PlaceInto.addsTiers: Boolean get() = tiers.any { it.tierId < 0 }

/** [board] with the tiers of [into] it lacks, and which those are; null when the board has changed meanwhile. */
internal suspend fun TierRepository.spread(board: TierList, into: PlaceInto): Spread? {
    val rows = into.tiers.map { Tier(id = it.tierId, label = it.label, colorLight = it.colorLight, colorDark = it.colorDark, items = emptyList(), caption = it.caption) }
    val added = addTiers(board.id, rows).ifEmpty { return null }
    return getTierListById(board.id)?.let { Spread(it, added) }
}

internal class Spread(val board: TierList, val added: List<Long>)
