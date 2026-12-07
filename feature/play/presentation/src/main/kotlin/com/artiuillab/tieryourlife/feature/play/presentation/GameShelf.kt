package com.artiuillab.tieryourlife.feature.play.presentation

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.feature.play.domain.SavedGame
import com.artiuillab.tieryourlife.feature.play.domain.SavedGames
import com.artiuillab.tieryourlife.feature.play.domain.SharedGame
import com.artiuillab.tieryourlife.feature.play.domain.SharedGameJson
import com.artiuillab.tieryourlife.feature.play.domain.foundBy
import com.artiuillab.tieryourlife.feature.play.domain.isExpired
import com.artiuillab.tieryourlife.feature.play.domain.latestGame
import com.artiuillab.tieryourlife.feature.play.domain.local
import com.artiuillab.tieryourlife.feature.play.domain.progress
import com.artiuillab.tieryourlife.feature.play.domain.shared
import com.artiuillab.tieryourlife.feature.tier.board.play.PlayRequest
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import timber.log.Timber

/**
 * Where a game is put down: always in this phone's file, and on your own board
 * as well, whose `play` travels with the board on the next sync, so the website
 * and your other phones can pick it up. Someone else's list keeps its game in
 * the file alone. Sync runs on its own schedule, never on a write, so a pick
 * costs one small row update and nothing goes out until then.
 */
internal class GameShelf(
    private val games: SavedGames,
    private val boards: TierRepository,
    private val now: () -> Long,
) {

    // Foreign-board games live only as long as the Community screen's ViewModel.
    private val visiting = mutableMapOf<String, SavedGame>()

    /** A game with nothing answered is not worth keeping. */
    suspend fun put(session: Session): Shelved {
        val game = session.game.copy(round = progress(session.game.spec, session.game.history).round)
        if (game.history.isEmpty()) {
            clear(session)
            return Shelved.NothingToKeep
        }
        if (!session.own) {
            visiting[session.key] = game
            return Shelved.Kept
        }
        val shared = shared(session.board, game)
        val onBoard = shared != null && write(session.board.id, SharedGameJson.encode(shared))
        val kept = game.copy(onBoard = onBoard, uids = shared?.ids, scopeUids = shared?.scope, touchedAt = now())
        val inFile = runSuspendCatching { games.save(session.key, kept) }.getOrDefault(false)
        return if (inFile || onBoard) Shelved.Kept else Shelved.Lost
    }

    suspend fun clear(session: Session) {
        if (!session.own) {
            visiting.remove(session.key)
            return
        }
        games.discard(session.key)
        if (session.own) write(session.board.id, null)
    }

    /**
     * The game put down for [request]'s board: the board's copy unless the
     * file's is newer, the file's found on the board's rows by uid. One of an
     * older version of the list goes without a word, and so does one a month
     * past its last write here; the board's copy goes with it only when nothing
     * newer was put there since, as the account lets it go a month after its
     * last write.
     */
    suspend fun take(request: PlayRequest): SavedGame? {
        if (request.intoMine) return visiting[request.key] ?: games.load(request.key)?.takeUnless { it.isExpired(now()) }
        games.keys().filter { it != request.key && PlayRequest.sameBoard(it, request.key) }.forEach { games.discard(it) }
        val board = if (request.intoMine) null else runSuspendCatching { boards.getTierListById(request.board.id) }.getOrNull()
        val stored = games.load(request.key)?.let { file -> board?.let { file.foundOn(it) } ?: file }
        var onBoard = board?.let(::gameOn)
        val inFile = stored?.takeUnless { it.isExpired(now()) }
        if (stored != null && inFile == null) {
            games.discard(request.key)
            if (board != null && onBoard != null && !onBoard.newerThan(stored)) {
                write(board.id, null)
                onBoard = null
            }
        }
        val game = latestGame(onBoard = onBoard, inFile = inFile)
        // On the board once and gone from it: it ended elsewhere.
        if (game == null && inFile != null) games.discard(request.key)
        return game
    }

    /** What the file alone says, for the dot on the button before the board is at hand. */
    suspend fun peek(key: String): SavedGame? = games.load(key)?.takeUnless { it.isExpired(now()) }

    private fun gameOn(board: TierList): SavedGame? {
        val shared = board.play?.let(SharedGameJson::decode) ?: return null
        return shared.local(board.itemIds()::get, board.tierIds()::get)
    }

    private fun SavedGame.foundOn(board: TierList): SavedGame = foundBy(board.itemIds()::get, board.tierIds()::get)

    /** Null when a card or tier of the game has no uid here: such a game stays in the file. */
    private fun shared(board: TierList, game: SavedGame): SharedGame? {
        val itemUids = board.tiers.flatMap { it.items }.associate { it.id to it.uid }
        val tierUids = board.tiers.associate { it.id to it.uid }
        return game.shared(itemUids::get, tierUids::get, now())
    }

    /** False when the row did not take it: then only the file has the game. */
    private suspend fun write(boardId: Long, play: String?): Boolean =
        runSuspendCatching { boards.setPlay(boardId, play) }
            .onFailure { Timber.w(it, "Putting the game on the board failed") }
            .isSuccess
}

internal enum class Shelved { Kept, NothingToKeep, Lost }

private fun SavedGame.newerThan(other: SavedGame): Boolean =
    compareValuesBy(this, other, { it.startedAt }, { it.history.size }) > 0

private fun TierList.itemIds(): Map<String, Long> =
    tiers.flatMap { it.items }.filter { it.uid.isNotEmpty() }.associate { it.uid to it.id }

private fun TierList.tierIds(): Map<String, Long> = tiers.filter { it.uid.isNotEmpty() }.associate { it.uid to it.id }
