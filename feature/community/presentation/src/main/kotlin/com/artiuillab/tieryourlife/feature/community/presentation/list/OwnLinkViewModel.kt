package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinkUpkeep
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinks
import com.artiuillab.tieryourlife.feature.tier.board.share.OwnLinkActions
import com.artiuillab.tieryourlife.feature.tier.board.share.OwnRankingLink
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class OwnLinkViewModel @Inject constructor(links: RankingLinks, val upkeep: RankingLinkUpkeep) : ViewModel() {
    val link = OwnRankingLink(links, viewModelScope)
}

/** Share's link to Mine, saved or not. */
internal fun CommunityListViewModel.ownLink(link: OwnRankingLink, signedIn: Boolean, onSignIn: () -> Unit) = OwnLinkActions(
    link = link,
    signedIn = signedIn,
    onOpened = { link.opened(publishedId, progress.version) },
    onShare = { link.share(publishedId, progress.version) { send -> progress.withPublicBoard(send).fold(onSuccess = { it }, onFailure = { Result.failure(it) }) } },
    onTurnOff = { link.turnOff(publishedId) },
    onSignIn = {
        progress.keepTrialForRankingSignIn()
        onSignIn()
    },
)
