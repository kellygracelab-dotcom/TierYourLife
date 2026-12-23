package com.artiuillab.tieryourlife.feature.play.data

import com.artiuillab.tieryourlife.feature.play.domain.GameKind
import com.artiuillab.tieryourlife.feature.play.domain.GameSpec
import com.artiuillab.tieryourlife.feature.play.domain.Outcome
import com.artiuillab.tieryourlife.feature.play.domain.SavedGame
import com.artiuillab.tieryourlife.feature.play.domain.SavedGames
import com.artiuillab.tieryourlife.feature.play.domain.isSoundGame
import com.artiuillab.tieryourlife.feature.play.domain.isVisitGame
import com.artiuillab.tieryourlife.feature.play.domain.keepsTiers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.util.Base64

/**
 * Saved games, one small JSON file each, in a folder beside [file]: the board database does not change for
 * them, a file that will not read loses that one game, never a board or another game, and a move writes only
 * its own game (Codex A14). The single [file] they were all kept in before is read once and moved in.
 * The history is written as the shared spec writes it, [first, second, winner or null], so the account can
 * take it as it is.
 */
class FileSavedGames(
    private val file: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : SavedGames {

    private val folder = File(file.parentFile, file.nameWithoutExtension + GAMES_FOLDER)
    private val kindFile = File(folder, KIND_FILE)

    private val lock = Mutex()
    private var shelf: MutableMap<String, GameRecord>? = null

    /** Games whose file is there but did not open: asked for again, and never written over by another's move. */
    private val unread = mutableSetOf<String>()
    private var kind: String? = null

    override suspend fun load(key: String): SavedGame? = lock.withLock {
        val games = games()
        if (key in unread) {
            when (val read = withContext(io) { readGame(fileOf(key)) }) {
                is GameRead.Game -> games[key] = read.record
                GameRead.NotAGame -> unread -= key
                GameRead.DidNotOpen -> Unit
            }
            if (key in games) unread -= key
        }
        games[key]
    }?.toGame()

    override suspend fun save(key: String, game: SavedGame): Boolean = lock.withLock {
        val record = GameRecord.of(game)
        val games = games()
        withContext(io) { writeText(fileOf(key), json.encodeToString(GameRecord.serializer(), record)) }.also { written ->
            if (written) {
                games[key] = record
                unread -= key
            }
        }
    }

    override suspend fun discard(key: String) {
        lock.withLock {
            val games = games()
            val gone = withContext(io) { fileOf(key).let { !it.exists() || it.delete() } }
            if (gone) {
                games -= key
                unread -= key
            }
        }
    }

    override suspend fun keys(): Set<String> = lock.withLock { games().keys.toSet() }

    override suspend fun lastKind(): GameKind? = lock.withLock {
        games()
        kind
    }?.let(::kindNamed)

    override suspend fun rememberKind(kind: GameKind) {
        lock.withLock {
            games()
            if (withContext(io) { writeText(kindFile, kind.name) }) this.kind = kind.name
        }
    }

    /**
     * Every game and the last one chosen: they were played on somebody's boards. Those on other people's
     * lists are each kept under whoever plays them, and stay for them.
     */
    suspend fun forgetAll() {
        lock.withLock {
            val visits = games().filterKeys(::isVisitGame)
            withContext(io) {
                folder.listFiles()?.filterNot { keyOf(it)?.let(::isVisitGame) == true }?.forEach { it.delete() }
                file.delete()
            }
            shelf = visits.toMutableMap()
            unread.retainAll(::isVisitGame)
            kind = null
        }
    }

    private suspend fun games(): MutableMap<String, GameRecord> = shelf ?: withContext(io) { open() }.also { shelf = it }

    private fun open(): MutableMap<String, GameRecord> {
        moveInTheSingleFile()
        kind = if (kindFile.exists()) runCatching { kindFile.readText() }.getOrNull() else null
        val games = mutableMapOf<String, GameRecord>()
        folder.listFiles { candidate: File -> candidate.name.endsWith(GAME_SUFFIX) }?.forEach { gameFile ->
            val key = keyOf(gameFile) ?: return@forEach
            when (val read = readGame(gameFile)) {
                is GameRead.Game -> games[key] = read.record
                GameRead.NotAGame -> Unit
                GameRead.DidNotOpen -> unread += key
            }
        }
        return games
    }

    private fun readGame(gameFile: File): GameRead = try {
        GameRead.Game(json.decodeFromString(GameRecord.serializer(), gameFile.readText()))
    } catch (e: CancellationException) {
        throw e
    } catch (e: SerializationException) {
        Timber.w(e, "A saved game did not read; it is left out")
        GameRead.NotAGame
    } catch (e: IOException) {
        Timber.w(e, "A saved game could not be opened")
        GameRead.DidNotOpen
    }

    /**
     * The games once kept in one file, each moved to a file of its own unless one is there already, which is
     * newer. The single file goes once all of it is moved; one that did not open waits for the next start.
     */
    private fun moveInTheSingleFile() {
        if (!file.exists()) return
        val single = try {
            json.decodeFromString(Shelf.serializer(), file.readText())
        } catch (e: CancellationException) {
            throw e
        } catch (e: SerializationException) {
            Timber.w(e, "Saved games did not read; starting without them")
            Shelf()
        } catch (e: IOException) {
            Timber.w(e, "Saved games could not be opened")
            return
        }
        var moved = true
        for ((key, record) in single.games) {
            val target = fileOf(key)
            if (!target.exists()) moved = writeText(target, json.encodeToString(GameRecord.serializer(), record)) && moved
        }
        single.lastKind?.let { if (!kindFile.exists()) moved = writeText(kindFile, it) && moved }
        if (moved) file.delete()
    }

    private fun fileOf(key: String) = File(folder, BASE64.encodeToString(key.toByteArray(Charsets.UTF_8)) + GAME_SUFFIX)

    private fun keyOf(gameFile: File): String? = try {
        String(BASE64_DECODER.decode(gameFile.name.removeSuffix(GAME_SUFFIX)), Charsets.UTF_8)
    } catch (_: IllegalArgumentException) {
        null
    }

    /** Written beside and moved over, so a phone switched off mid-write keeps the last whole file. */
    private fun writeText(target: File, text: String): Boolean = try {
        target.parentFile?.mkdirs()
        val next = File(target.path + ".new")
        next.writeText(text)
        if (!next.renameTo(target)) {
            next.copyTo(target, overwrite = true)
            next.delete()
        }
        true
    } catch (e: IOException) {
        Timber.w(e, "Saving the game failed")
        false
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
        const val GAMES_FOLDER = ".games"
        const val GAME_SUFFIX = ".json"
        const val KIND_FILE = "kind.txt"
        val BASE64: Base64.Encoder = Base64.getUrlEncoder().withoutPadding()
        val BASE64_DECODER: Base64.Decoder = Base64.getUrlDecoder()
    }
}

/** A game's file read: its game, a whole file that is no game, or one that did not open and may next time. */
private sealed interface GameRead {
    data class Game(val record: GameRecord) : GameRead

    data object NotAGame : GameRead

    data object DidNotOpen : GameRead
}

/**
 * [last] is the choice from before smart, left unread: smart came in as
 * everyone's choice once, and [lastKind] remembers a person's own from then on.
 */
@Serializable
private data class Shelf(
    val last: String? = null,
    val lastKind: String? = null,
    val games: Map<String, GameRecord> = emptyMap(),
)

@Serializable
private data class GameRecord(
    val kind: String,
    val count: Int,
    val seed: Int,
    val refine: Boolean,
    val ids: List<Long>,
    val history: List<List<Int?>>,
    val round: Int,
    val startedAt: Long,
    val scope: List<Long>? = null,
    val keepTier: Boolean = false,
    val onBoard: Boolean = false,
    val uids: List<String>? = null,
    val scopeUids: List<String>? = null,
    val touchedAt: Long? = null,
    val tiers: Int? = null,
    val into: List<Long>? = null,
    val leaveRest: Boolean = false,
    val intoUids: List<String>? = null,
    val sorted: List<Int> = emptyList(),
    val groups: List<Int>? = null,
) {
    /** Null for a record this version cannot read: a game from a newer one is dropped, not guessed at. */
    fun toGame(): SavedGame? {
        val kind = kindNamed(kind) ?: return null
        if (count < 2 || count != ids.size || ids.toSet().size != count) return null
        val outcomes = history.map { readOutcome(it, count) ?: return null }
        val spec = GameSpec(kind, count, seed, refine, tiers.takeIf { kind.keepsTiers }, groups)
        if (!isSoundGame(spec, outcomes, sorted, into?.size)) return null
        return SavedGame(
            spec = spec,
            ids = ids,
            history = outcomes,
            sorted = sorted,
            round = round,
            startedAt = startedAt,
            scope = scope,
            keepTier = keepTier,
            into = into,
            leaveRest = leaveRest,
            onBoard = onBoard,
            uids = uids,
            scopeUids = scopeUids,
            intoUids = intoUids,
            touchedAt = touchedAt ?: startedAt,
        )
    }

    companion object {
        fun of(game: SavedGame) = GameRecord(
            kind = game.spec.kind.name,
            count = game.spec.count,
            seed = game.spec.seed,
            refine = game.spec.refine,
            ids = game.ids,
            history = game.history.map { listOf(it.first, it.second, it.winner) },
            round = game.round,
            startedAt = game.startedAt,
            scope = game.scope,
            keepTier = game.keepTier,
            onBoard = game.onBoard,
            uids = game.uids,
            scopeUids = game.scopeUids,
            touchedAt = game.touchedAt,
            tiers = game.spec.tiers,
            into = game.into,
            leaveRest = game.leaveRest,
            intoUids = game.intoUids,
            sorted = game.sorted,
            groups = game.spec.groups,
        )
    }
}

private fun kindNamed(name: String): GameKind? = GameKind.entries.firstOrNull { it.name == name }

private fun readOutcome(entry: List<Int?>, count: Int): Outcome? {
    if (entry.size != OUTCOME_FIELDS) return null
    val first = entry[0] ?: -1
    val second = entry[1] ?: -1
    val winner = entry[2]
    val validPair = first in 0 until count && second in 0 until count && first != second
    val validWinner = winner == null || winner == first || winner == second
    return if (validPair && validWinner) Outcome(first, second, winner) else null
}

private const val OUTCOME_FIELDS = 3
