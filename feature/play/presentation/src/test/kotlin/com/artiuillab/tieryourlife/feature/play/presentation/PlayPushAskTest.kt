package com.artiuillab.tieryourlife.feature.play.presentation

import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.feature.play.domain.FakeSavedGames
import com.artiuillab.tieryourlife.feature.push.domain.AskMoment
import com.artiuillab.tieryourlife.feature.push.domain.AskRecord
import com.artiuillab.tieryourlife.feature.push.domain.FakePushAsks
import com.artiuillab.tieryourlife.feature.tier.board.play.PlayRequest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** A game's result is a finished list before its window comes up, so the second game's window may ask (brief of 12.12). */
class PlayPushAskTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val unranked = board(1L to emptyList(), 2L to emptyList(), POOL to (1L..6L).toList())

    @Test
    fun aSecondResult_onTheInstallDay_mayAsk() = runBlocking {
        val asks = FakePushAsks(AskRecord(finished = 1, installDay = 1), today = 1)
        val viewModel = testPlayViewModel(FakeSavedGames(), MovingTierRepository(unranked), pushAsks = asks).apply {
            clock = { 1_800_000_000_000L }
            seeds = { 7 }
            offer(PlayRequest.ownBoard(unranked))
        }
        viewModel.open()
        viewModel.picker.start()
        while (viewModel.state.value.stage is PlayStage.Dueling) viewModel.duel.pick(first = true)
        viewModel.state.firstWithin { it.stage is PlayStage.Ready }

        assertEquals(2, asks.record.finished)
        assertTrue(asks.take(AskMoment.Result))
    }
}
