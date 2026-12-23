package com.artiuillab.tieryourlife.feature.play.presentation

import com.artiuillab.tieryourlife.core.settings.ReviewMoments
import com.artiuillab.tieryourlife.core.usage.Usage
import com.artiuillab.tieryourlife.feature.play.domain.SavedGames
import com.artiuillab.tieryourlife.feature.push.domain.PushAsks
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BoardSync
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout

/** PlayViewModel with fakes for whatever a test leaves out; production passes every dependency. */
internal fun testPlayViewModel(
    games: SavedGames,
    boards: TierRepository,
    boardSync: BoardSync = BoardSync.None,
    reviewMoments: ReviewMoments = ReviewMoments.None,
    usage: Usage = Usage.None,
    pushAsks: PushAsks = PushAsks.None,
) = PlayViewModel(games, boards, boardSync, reviewMoments, usage, pushAsks).apply { offersNewGames = true }

internal fun PlayViewModel.playToTheEnd(first: Boolean = true) {
    while (state.value.stage is PlayStage.Dueling) duel.pick(first)
}

/** The game on the board, which the view model writes there from a coroutine of its own. */
internal suspend fun TierRepository.keptGame(): String = withTimeout(5_000) {
    while (getTierListById(1)?.play == null) delay(10)
    getTierListById(1)!!.play!!
}
