package com.artiuillab.tieryourlife.feature.community.presentation.link

import androidx.compose.runtime.Immutable
import com.artiuillab.tieryourlife.feature.community.domain.model.SharedRanking
import com.artiuillab.tieryourlife.feature.community.domain.model.readIn
import com.artiuillab.tieryourlife.feature.community.domain.model.textOf
import com.artiuillab.tieryourlife.feature.community.domain.model.titleIn
import com.artiuillab.tieryourlife.feature.community.presentation.list.pool
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/** What a link to somebody's placing opened. */
@Immutable
sealed interface SharedRankingUiState {
    data object Loading : SharedRankingUiState

    /** [own]: where the placing behind the link can be changed; null for somebody else's, or where it is not here. */
    data class Shown(val ranking: SharedRanking, val own: OwnPlacing? = null) : SharedRankingUiState

    /** Turned off by whoever made it; [listId] while the list itself opens. */
    data class TurnedOff(val listId: String?) : SharedRankingUiState

    /** Nothing at this address. */
    data object Missing : SharedRankingUiState

    /** Not read this time: it may be there. */
    data object Failed : SharedRankingUiState
}

/** Where one's own placing of the list is changed. */
sealed interface OwnPlacing {
    data object OnTheList : OwnPlacing

    /** The saved copy: what the link follows, or all there is once the list is gone. */
    data class OnBoard(val id: Long, val uid: String = "") : OwnPlacing
}

/** The cards where the link has them, in the words of a reader in [languageTag]. */
internal fun SharedRanking.boardIn(languageTag: String): TierList {
    fun cards(places: List<Int>): List<TierItem> = places.mapNotNull(list.items::getOrNull)
    val words = list.translations.wordsIn(languageTag)
    val title = list.summary.title
    return TierList(
        id = code.hashCode().toLong(),
        title = title,
        tiers = list.tiers.mapIndexed { at, tier -> tier.copy(items = cards(rows.getOrNull(at).orEmpty())) } + pool(cards(pool)),
    ).readIn(words).copy(title = list.summary.titleIn(languageTag).takeIf { it != title } ?: words.textOf(title))
}
