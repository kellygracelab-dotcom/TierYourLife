package com.artiuillab.tieryourlife.feature.tier.board

import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

sealed interface TierDetailUiState {
    data object Loading : TierDetailUiState
    data class Success(
        val list: TierList,
        /** The last saved pool. Moving a tile updates the board before the repository finishes. */
        val savedPoolEmpty: Boolean = list.tiers.firstOrNull { it.isPool }?.items?.isEmpty() == true,
    ) : TierDetailUiState

    /** No such board: deleted, or never there. */
    data object NotFound : TierDetailUiState

    /** Reading it failed; it may well be there, and reading again may work. */
    data object ReadFailed : TierDetailUiState
}
