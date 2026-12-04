package com.artiuillab.tieryourlife.feature.tier.presentation.trash

import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/**
 * [board] with the id of the list it went out as, when only a publish whose
 * answer never came ([answered] false) can have put it there: found by the
 * board's uid among this account's own lists. A failure means nobody can tell
 * yet, and the board stays as it is.
 */
internal suspend fun CommunityRepository.withListSent(board: TierList, answered: Boolean): Result<TierList> =
    if (answered || board.isPublic || board.uid.isBlank()) {
        Result.success(board)
    } else {
        myPublished().map { lists -> board.copy(publishedId = lists.firstOrNull { it.boardUid == board.uid }?.id) }
    }
