package com.artiuillab.tieryourlife.feature.play.presentation

import com.artiuillab.tieryourlife.core.settings.ReviewMoments
import com.artiuillab.tieryourlife.core.usage.Usage
import com.artiuillab.tieryourlife.feature.play.domain.SavedGames
import com.artiuillab.tieryourlife.feature.push.domain.PushAsks
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BoardSync

/** PlayViewModel with fakes for whatever a test leaves out; production passes every dependency. */
internal fun testPlayViewModel(
    games: SavedGames,
    boards: TierRepository,
    boardSync: BoardSync = BoardSync.None,
    reviewMoments: ReviewMoments = ReviewMoments.None,
    usage: Usage = Usage.None,
    pushAsks: PushAsks = PushAsks.None,
) = PlayViewModel(games, boards, boardSync, reviewMoments, usage, pushAsks)
