package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinkUpkeep
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinks
import com.artiuillab.tieryourlife.feature.tier.board.share.OwnLinkActions
import com.artiuillab.tieryourlife.feature.tier.board.share.OwnRankingLink
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class OwnLinkViewModel @Inject constructor(links: RankingLinks, val upkeep: RankingLinkUpkeep) : ViewModel() {
    val link = OwnRankingLink(links, viewModelScope)
}

/** Share's link to this copy as it is placed; null for a board that is nobody's copy. */
@Composable
internal fun ownLinkOf(list: TierList?, link: OwnRankingLink, signedIn: Boolean, onSignIn: () -> Unit): OwnLinkActions? {
    val original = list?.original() ?: return null
    return remember(list, link, signedIn, onSignIn) {
        OwnLinkActions(
            link = link,
            signedIn = signedIn,
            onOpened = { link.opened(original) },
            onShare = { link.share(original) { send -> send(list) } },
            onTurnOff = { link.turnOff(original) },
            onSignIn = onSignIn,
        )
    }
}
