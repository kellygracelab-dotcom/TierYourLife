package com.artiuillab.tieryourlife.feature.play.presentation

import com.artiuillab.tieryourlife.feature.play.domain.GameKind
import com.artiuillab.tieryourlife.feature.play.domain.GameSpec
import com.artiuillab.tieryourlife.feature.play.domain.Outcome
import com.artiuillab.tieryourlife.feature.play.domain.SavedGame
import com.artiuillab.tieryourlife.feature.play.domain.nextPair
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PicturesAheadTest {

    private fun session(kind: GameKind, count: Int, history: List<Outcome> = emptyList()): Session {
        val cards = List(count) { TierItem(id = it + 1L, title = "Card $it", imageUrl = "https://img.test/${it + 1}.webp") }
        val board = TierList(id = 1, title = "Board", tiers = listOf(Tier(9, "", "#DAD7E0", "#46464F", cards, isPool = true)))
        val spec = GameSpec(kind = kind, count = count, seed = 7, tiers = if (kind == GameKind.Smart) 5 else null)
        return Session("k", board, SavedGame(spec, cards.map { it.id }, history, round = 0, startedAt = 0), own = true)
    }

    private fun pictureOf(session: Session, index: Int) = session.card(index).imageUrl!!

    @Test
    fun theNextDuels_whateverIsPicked_areAmongThePicturesAhead() {
        GameKind.entries.forEach { kind ->
            val game = session(kind, 16)
            val pair = nextPair(game.game.spec, game.game.history)!!
            val ahead = picturesAhead(game, pair)
            listOf(pair.first, pair.second, null).forEach { winner ->
                val next = nextPair(game.game.spec, listOf(Outcome(pair.first, pair.second, winner))) ?: return@forEach
                listOf(next.first, next.second).filterNot { it == pair.first || it == pair.second }.forEach {
                    assertTrue("$kind $winner", pictureOf(game, it) in ahead)
                }
            }
        }
    }

    @Test
    fun theCardsOnScreen_areNotFetchedAgain_andNoneTwice() {
        GameKind.entries.forEach { kind ->
            val game = session(kind, 16)
            val pair = nextPair(game.game.spec, game.game.history)!!
            val ahead = picturesAhead(game, pair)
            assertFalse(kind.name, pictureOf(game, pair.first) in ahead || pictureOf(game, pair.second) in ahead)
            assertEquals(kind.name, ahead.distinct(), ahead)
        }
    }

    @Test
    fun aLongGame_findsItsNextPictures_quickly() {
        GameKind.entries.forEach { kind ->
            var history = emptyList<Outcome>()
            val spec = session(kind, 256).game.spec
            repeat(150) {
                val (a, b) = nextPair(spec, history) ?: return@repeat
                history = history + Outcome(a, b, a)
            }
            val game = session(kind, 256, history)
            val pair = nextPair(spec, history) ?: return@forEach
            val started = System.nanoTime()
            picturesAhead(game, pair)
            val millis = (System.nanoTime() - started) / 1_000_000
            assertTrue("$kind took $millis ms", millis < 250)
        }
    }
}
