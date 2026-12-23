package com.artiuillab.tieryourlife.feature.play.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonArray
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** Transport protection, matching the existing cloud-board limit; never a local game selection cap. */
const val MAX_SHARED_GAME_CARDS = 2000
const val MAX_SHARED_GAME_HISTORY = 14000
private const val MAX_SHARED_GAME_SCOPE = 64

/**
 * A game as the account keeps it on its board and the website reads it: the
 * engine's game with cards and tiers named by their uids, which are the same
 * on every device, where [SavedGame] holds this phone's row ids.
 */
data class SharedGame(
    val spec: GameSpec,
    val ids: List<String>,
    val history: List<Outcome>,
    /** Quick sort's answers, as [SavedGame.sorted]. */
    val sorted: List<Int> = emptyList(),
    /** The Swiss round being asked, as [progress] says it; 0 in the other games and after the main game. */
    val round: Int,
    val startedAt: Long,
    /** The tiers the cards came from, the pool by its uid too; null for the whole board. */
    val scope: List<String>? = null,
    val keepTier: Boolean = false,
    /** The tiers the result goes into, by uid; null for all of them. */
    val into: List<String>? = null,
    val leaveRest: Boolean = false,
)

/**
 * The JSON both clients write and the proxy checks (readPlay in its sync.ts),
 * in its one normal form: compact, the keys in the order below, `sorted` only
 * in quick sort, `tiers` only in the kinds that need it, `groups` only when
 * the edges are checked, `scope` only for part of a board (an empty one is
 * the whole board, as the website writes it), `keepTier` only when true
 * over a single tier, then `into` only for some of the board's tiers and
 * `leaveRest` only when true beside it. A
 * game written any other way the proxy writes back differently, and the
 * board's fingerprint would never settle.
 */
object SharedGameJson {

    fun encode(game: SharedGame): String = buildJsonObject {
        put("kind", game.spec.kind.wireName)
        put("count", game.ids.size)
        put("seed", game.spec.seed)
        put("refine", game.spec.refine)
        putJsonArray("ids") { game.ids.forEach { add(it) } }
        putJsonArray("history") {
            game.history.forEach { outcome ->
                addJsonArray {
                    add(outcome.first)
                    add(outcome.second)
                    add(outcome.winner)
                }
            }
        }
        if (game.spec.kind == GameKind.Quick) putJsonArray("sorted") { game.sorted.forEach { add(it) } }
        put("round", game.round)
        put("startedAt", game.startedAt)
        if (game.spec.kind.keepsTiers) put("tiers", tiersOf(game))
        if (game.spec.kind == GameKind.Edges) putJsonArray("groups") { game.spec.groups.orEmpty().forEach { add(it) } }
        putPlaces(game)
    }.toString()

    /** Where the cards come from and where they go. */
    private fun JsonObjectBuilder.putPlaces(game: SharedGame) {
        game.scope?.takeIf { it.isNotEmpty() }?.let { tiers -> putJsonArray("scope") { tiers.forEach { add(it) } } }
        if (game.keepTier && game.scope?.size == 1) put("keepTier", true)
        game.into?.takeIf { it.isNotEmpty() }?.let { tiers ->
            putJsonArray("into") { tiers.forEach { add(it) } }
            if (game.leaveRest) put("leaveRest", true)
        }
    }

    /** Smart never has more tiers than cards; the others have as many as their result goes into. */
    private fun tiersOf(game: SharedGame): Int {
        val tiers = game.spec.tiers ?: 1
        return if (game.spec.kind == GameKind.Smart) tiers.coerceIn(1, game.ids.size) else tiers
    }

    /** Read as strictly as the proxy reads it: anything that is not a whole, valid game is no game. */
    fun decode(raw: String): SharedGame? {
        val game = runCatching { Json.parseToJsonElement(raw) }.getOrNull() as? JsonObject ?: return null
        val ids = uids(game["ids"], MAX_SHARED_GAME_CARDS)?.takeIf { it.size >= MIN_SHARED_CARDS } ?: return null
        val spec = specOf(game, ids.size) ?: return null
        val round = game.whole("round")?.takeIf { it >= 0 } ?: return null
        val startedAt = (game["startedAt"] as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull?.takeIf { it >= 1 } ?: return null
        val sorted = if (spec.kind == GameKind.Quick) wholes(game["sorted"]) ?: return null else emptyList()
        val history = historyOf(game, spec.count) ?: return null
        val scope = tierUids(game["scope"]) ?: return null
        val into = tierUids(game["into"]) ?: return null
        return SharedGame(
            spec = spec,
            ids = ids,
            history = history,
            sorted = sorted,
            round = round,
            startedAt = startedAt,
            scope = scope.ifEmpty { null },
            keepTier = game["keepTier"] == JsonPrimitive(true) && scope.size == 1,
            into = into.ifEmpty { null },
            leaveRest = game["leaveRest"] == JsonPrimitive(true),
        ).takeIf { isSoundGame(it.spec, it.history, it.sorted, it.into?.size) && wellPlaced(it) }
    }

    private fun specOf(game: JsonObject, cards: Int): GameSpec? {
        val kind = GameKind.entries.firstOrNull { it.wireName == game.text("kind") } ?: return null
        val count = game.whole("count")?.takeIf { it == cards } ?: return null
        val seed = game.whole("seed") ?: return null
        val refine = (game["refine"] as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull ?: return null
        val groups = if (kind == GameKind.Edges) wholes(game["groups"]) ?: return null else null
        // Read for the kinds that cannot go on without it; the board's fingerprint leaves it out.
        return GameSpec(kind, count, seed, refine, game.whole("tiers").takeIf { kind.keepsTiers }, groups)
    }

    private fun historyOf(game: JsonObject, count: Int): List<Outcome>? =
        (game["history"] as? JsonArray)?.takeIf { it.size <= MAX_SHARED_GAME_HISTORY }?.map { outcome(it, count) ?: return null }

    /** Empty when the game names no tiers; null when what it names is not a list of them, an empty one included. */
    private fun tierUids(element: JsonElement?): List<String>? =
        if (element == null || element is JsonNull) emptyList() else uids(element, MAX_SHARED_GAME_SCOPE)?.takeIf { it.isNotEmpty() }

    /** A game that orders one tier goes nowhere else, and the rest is left only by a game sent into some tiers. */
    private fun wellPlaced(game: SharedGame): Boolean = if (game.into == null) !game.leaveRest else !game.keepTier

    private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonObject.whole(key: String): Int? = (this[key] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull

    /** Whole numbers, no more of them than a game has cards; null when the list is anything else. */
    private fun wholes(element: JsonElement?): List<Int>? {
        val list = (element as? JsonArray)?.takeIf { it.size <= MAX_SHARED_GAME_CARDS } ?: return null
        return list.map { (it as? JsonPrimitive)?.takeUnless { value -> value.isString }?.intOrNull ?: return null }
    }

    /** Distinct, non-blank strings, at most [most] of them; null when the list is anything else. */
    private fun uids(element: JsonElement?, most: Int): List<String>? {
        val list = element as? JsonArray ?: return null
        val uids = list.map { (it as? JsonPrimitive)?.takeIf { value -> value.isString }?.content?.trim() ?: return null }
        return uids.takeIf { it.size <= most && it.none(String::isEmpty) && it.toSet().size == it.size }
    }

    private fun outcome(element: JsonElement, count: Int): Outcome? {
        val parts = (element as? JsonArray)?.takeIf { it.size == OUTCOME_SIZE } ?: return null
        val (first, second) = parts.take(2).map { (it as? JsonPrimitive)?.takeUnless { value -> value.isString }?.intOrNull ?: return null }
        val winner = parts[2].takeUnless { it is JsonNull }?.let { (it as? JsonPrimitive)?.intOrNull ?: return null }
        val twoCards = first in 0 until count && second in 0 until count && first != second
        val oneOfThem = winner == null || winner == first || winner == second
        return if (twoCards && oneOfThem) Outcome(first, second, winner) else null
    }

    private const val OUTCOME_SIZE = 3

    /** The proxy keeps a game of two cards, one a resumed Swiss game can shrink to. */
    private const val MIN_SHARED_CARDS = 2
}

private val GameKind.wireName: String get() = name.lowercase()

/**
 * The game in the account's words, or null when a card or tier of it has no
 * uid here, which keeps it on this phone alone. It never starts later than [now].
 */
fun SavedGame.shared(itemUid: (Long) -> String?, tierUid: (Long) -> String?, now: Long): SharedGame? {
    if (ids.size > MAX_SHARED_GAME_CARDS || history.size > MAX_SHARED_GAME_HISTORY) return null
    val uids = ids.map { id -> itemUid(id)?.takeIf { it.isNotBlank() } ?: return null }
    val tiers = scope?.map { id -> tierUid(id)?.takeIf { it.isNotBlank() } ?: return null }
    val target = into?.map { id -> tierUid(id)?.takeIf { it.isNotBlank() } ?: return null }
    return SharedGame(
        spec = spec.copy(count = uids.size),
        ids = uids,
        history = history,
        sorted = sorted,
        round = round,
        startedAt = minOf(startedAt, now),
        scope = tiers,
        keepTier = keepTier && tiers?.size == 1,
        into = target,
        leaveRest = leaveRest && target != null,
    )
}

/**
 * The account's game on this phone's board. A card the board does not have
 * takes an id no card has, so the resume rules see it as deleted; so does a
 * tier it does not have, so the area never quietly widens to the whole board.
 */
fun SharedGame.local(itemId: (String) -> Long?, tierId: (String) -> Long?): SavedGame = SavedGame(
    spec = spec,
    ids = ids.mapIndexed { at, uid -> itemId(uid) ?: (MISSING_CARD - at) },
    history = history,
    sorted = sorted,
    round = round,
    startedAt = startedAt,
    scope = scope?.mapIndexed { at, uid -> tierId(uid) ?: (MISSING_TIER - at) },
    keepTier = keepTier,
    into = into?.mapIndexed { at, uid -> tierId(uid) ?: (MISSING_TIER - at) },
    leaveRest = leaveRest,
    onBoard = true,
)

/** Row ids count up from 1; these count down from -1, one per missing card. */
internal const val MISSING_CARD = -1L

/**
 * Which copy of a board's game to offer: this phone's file when it is newer
 * (started later, or as late with more answers); the one on the board, which
 * the account carries and whose cards are found by uid, otherwise. A file
 * copy that was on the board and is gone from it now ended somewhere else, so
 * it is not offered.
 */
fun latestGame(onBoard: SavedGame?, inFile: SavedGame?): SavedGame? = when {
    onBoard == null -> inFile?.takeUnless { it.onBoard }
    inFile == null -> onBoard
    compareValuesBy(inFile, onBoard, { it.startedAt }, { it.answers }) > 0 -> inFile
    else -> onBoard
}
