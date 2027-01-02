package com.artiuillab.tieryourlife.feature.tier.board.components.note

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/** What stands open for a card, by its id: its details, its picture on the whole screen, its own page, and whether that is being written on. */
@Stable
internal class CardScreens(
    val details: MutableState<Long?>,
    val picture: MutableState<Long?>,
    val page: MutableState<Long?>,
    val writing: MutableState<Boolean>,
) {
    fun openPage(item: TierItem, words: CardWords) {
        words.of(item).opened()
        writing.value = false
        page.value = item.id
    }
}

@Composable
internal fun rememberCardScreens(): CardScreens {
    val details = rememberSaveable { mutableStateOf<Long?>(null) }
    val picture = rememberSaveable { mutableStateOf<Long?>(null) }
    val page = rememberSaveable { mutableStateOf<Long?>(null) }
    val writing = rememberSaveable { mutableStateOf(false) }
    return remember { CardScreens(details, picture, page, writing) }
}

/** A card and the tier it stands in. */
internal class PlacedCard(val item: TierItem, val tier: Tier)

/** Every card as the pages are leafed through: the tiers from the top, then Cards left. */
internal fun TierList.placedCards(): List<PlacedCard> {
    val (pool, ranked) = tiers.partition { it.isPool }
    return (ranked + pool).flatMap { tier -> tier.items.map { PlacedCard(it, tier) } }
}
