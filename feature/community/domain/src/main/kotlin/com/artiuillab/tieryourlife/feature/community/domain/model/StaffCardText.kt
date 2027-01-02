package com.artiuillab.tieryourlife.feature.community.domain.model

import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem

/** The words on a card as staff read them before they decide. */
data class StaffCardText(
    val card: TierItem,
    /** Null for a card in no tier. */
    val tier: Tier?,
    val text: String,
    /** What everybody reads on it now, when an Update changes that. */
    val was: String? = null,
) {
    override fun toString(): String = "StaffCardText"
}

/** The words of the card at this place among the list's items; null where the list has no such card. */
fun PublishedList.staffText(at: Int, text: String, was: String? = null): StaffCardText? =
    items.getOrNull(at)?.let { StaffCardText(it, arrangement.getOrNull(at)?.let(tiers::getOrNull), text, was) }
