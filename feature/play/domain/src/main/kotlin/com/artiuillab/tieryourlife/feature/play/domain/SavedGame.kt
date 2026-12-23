package com.artiuillab.tieryourlife.feature.play.domain

import java.util.UUID

/**
 * A game put down part way. The engine needs only the spec and the history;
 * [ids] say which card each index stands for, so the same game can be picked
 * up after the board has changed under it.
 */
data class SavedGame(
    val spec: GameSpec,
    /** Card ids in game order: the engine's index i is ids[i]. */
    val ids: List<Long>,
    val history: List<Outcome>,
    /** Quick sort's answers, one a card in the order the seed shuffles them: a place in [into], or [QUICK_SKIPPED]. */
    val sorted: List<Int> = emptyList(),
    /** The Swiss round it had reached, to say so before it is resumed; 0 in the other games. */
    val round: Int,
    val startedAt: Long,
    /** The original tier/pool filter; the actual participants remain fixed in [ids]. */
    val scope: List<Long>? = null,
    /** One tier's cards, only being ordered inside it. */
    val keepTier: Boolean = false,
    /** The tiers the result goes into, top to bottom, never the pool; null for all of the board's. */
    val into: List<Long>? = null,
    /** The result is cut into one group more than [into], and the lowest goes to the pool: cards that did not make its last tier. */
    val leaveRest: Boolean = false,
    /**
     * This copy has been written to the board as well, so the account carries
     * it. Once it has, a board without the game means the game ended elsewhere.
     */
    val onBoard: Boolean = false,
    /**
     * The uids of the cards in [ids] and of the tiers in [scope] and [into], when each has
     * one: a sync that takes the account's board writes every row afresh, and
     * these find the cards again.
     */
    val uids: List<String>? = null,
    val scopeUids: List<String>? = null,
    val intoUids: List<String>? = null,
    /** When this copy was last written. */
    val touchedAt: Long = startedAt,
)

/** Everything answered so far, a card sorted or a duel: how far this copy of a game has gone. */
val SavedGame.answers: Int get() = sorted.size + history.size

const val SAVED_GAME_DAYS = 30
private const val DAY_MILLIS = 24 * 60 * 60 * 1000L

/** A month after its last write, as the account keeps it: nobody remembers which half of a game they were in by then. */
fun SavedGame.isExpired(now: Long): Boolean = now - touchedAt > SAVED_GAME_DAYS * DAY_MILLIS

/** This copy on the board's rows as they are now, found by [uids]; as it is when it kept none. */
fun SavedGame.foundBy(itemId: (String) -> Long?, tierId: (String) -> Long?): SavedGame {
    val cards = uids?.takeIf { it.size == ids.size } ?: return this
    return copy(
        ids = cards.mapIndexed { at, uid -> itemId(uid) ?: (MISSING_CARD - at) },
        scope = scope?.foundBy(scopeUids, tierId),
        into = into?.foundBy(intoUids, tierId),
    )
}

private fun List<Long>.foundBy(uids: List<String>?, tierId: (String) -> Long?): List<Long> =
    uids?.takeIf { it.size == size }?.mapIndexed { at, uid -> tierId(uid) ?: (MISSING_TIER - at) } ?: this

/** What a saved game can be on the board as it is now. */
sealed interface Resumption {
    /** It goes on as [game], with the original participants and outcomes. */
    data class Ready(val game: SavedGame, val joined: Int = 0) : Resumption

    /** At least one original participant is missing, so an explicit restart is needed. */
    data object Changed : Resumption
}

/**
 * The cohort is fixed when the game starts. New board cards never join, in
 * any mode. A missing participant, or a tier of its area that is gone,
 * requires an explicit new game, never a silently shortened, renumbered or
 * widened saved session.
 */
fun SavedGame.resumeOn(cards: List<Long>, tiers: Collection<Long>? = null): Resumption {
    if (tiers != null && lostTier(tiers)) return Resumption.Changed
    val present = cards.toSet()
    return if (spec.count == ids.size && ids.distinct().size == ids.size && ids.all { it in present }) {
        Resumption.Ready(this)
    } else {
        Resumption.Changed
    }
}

/** A tier of this game's area, or one its result goes into, is not on the board any more. */
fun SavedGame.lostTier(tiers: Collection<Long>): Boolean = (scope.orEmpty() + into.orEmpty()).any { it !in tiers }

/** Row ids count up from 1; a tier that is not on this board takes one of these, counting down from -1. */
const val MISSING_TIER = -1L

/**
 * A game on someone else's list, on this device alone: each account's its own, and a guest's too.
 * For [version] of the list: published again, its cards are numbered afresh.
 */
fun visitGameKey(publishedId: String, version: Long, owner: String?): String {
    val whose = owner?.let { UUID.nameUUIDFromBytes(it.toByteArray()).toString() } ?: "guest"
    return "$VISIT$whose:$publishedId@$version"
}

/** Kept under the account that plays it, so it outlives a sign-out as the account's boards do. */
fun isVisitGame(key: String): Boolean = key.startsWith(VISIT)

private const val VISIT = "visit:"

/**
 * Where games wait between sittings, one per board. On this device for now;
 * the account's board document is where they go next, behind the same door.
 */
interface SavedGames {
    suspend fun load(key: String): SavedGame?

    /** Returns whether it was written. */
    suspend fun save(key: String, game: SavedGame): Boolean

    suspend fun discard(key: String)

    suspend fun keys(): Set<String>

    /** The game last started on this device, which the picker offers first. */
    suspend fun lastKind(): GameKind?

    suspend fun rememberKind(kind: GameKind)
}
