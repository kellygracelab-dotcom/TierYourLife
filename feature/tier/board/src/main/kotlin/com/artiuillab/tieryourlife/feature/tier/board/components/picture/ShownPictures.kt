package com.artiuillab.tieryourlife.feature.tier.board.components.picture

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/** A card with a picture, and where on the board it stands. */
@Immutable
internal class ShownPicture(val item: TierItem, val tier: Tier)

/** The board's pictures as they are leafed through: the tiers from the top, then Cards left. A card without one is passed over. */
internal fun TierList.pictures(): List<ShownPicture> {
    val (pool, ranked) = tiers.partition { it.isPool }
    return (ranked + pool).flatMap { tier -> tier.items.filter { it.imageUrl != null }.map { ShownPicture(it, tier) } }
}

internal fun TierList.itemOf(itemId: Long): TierItem? = tiers.firstNotNullOfOrNull { tier -> tier.items.firstOrNull { it.id == itemId } }

internal fun TierList.pictureOf(itemId: Long): String? = itemOf(itemId)?.imageUrl

/**
 * The card a tap picked, for the panel that says what to do with it. [onView] opens its page on one's own list, and its
 * picture elsewhere: null there for a card without one.
 */
internal class PickedCard(val item: TierItem, val hasPage: Boolean, val onView: (() -> Unit)?)

/** The card with [id] as the panel shows it; nothing while a tip only rings one. */
@Composable
internal fun rememberPickedCard(list: TierList, id: Long?, hasPage: Boolean, onView: (Long) -> Unit): PickedCard? {
    val view by rememberUpdatedState(onView)
    return remember(list, id, hasPage) {
        val item = id?.let { picked -> list.tiers.firstNotNullOfOrNull { tier -> tier.items.firstOrNull { it.id == picked } } }
        item?.let { card -> PickedCard(card, hasPage, onView = if (card.imageUrl == null && !hasPage) null else ({ view(card.id) })) }
    }
}

internal val LocalPickedCard = compositionLocalOf<PickedCard?> { null }

/** Where cards cannot be placed, a tap has nothing to pick: it opens the card's picture. */
internal val LocalPictureTap = compositionLocalOf<((itemId: Long) -> Unit)?> { null }
