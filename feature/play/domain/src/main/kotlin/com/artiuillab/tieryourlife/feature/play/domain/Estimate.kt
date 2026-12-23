package com.artiuillab.tieryourlife.feature.play.domain

/** Below this there is nothing for duels to sort out. */
const val MIN_PLAY_CARDS = 3

/**
 * Duels a game asks before any refining. Hill and bracket take exactly one
 * fewer than the cards (a bye is no duel); Swiss at most its rounds times the
 * pairs a round holds, and fewer when a round runs out of cards who have not
 * met; smart about two and a half a card, never more than Swiss.
 */
fun estimatedDuels(kind: GameKind, count: Int): Int = when {
    count < 2 -> 0
    kind == GameKind.Swiss -> swissRounds(count) * (count / 2)
    kind == GameKind.Smart -> smartLimit(count)
    else -> count - 1
}

/**
 * Duels the whole game takes, before any refining, as one number for the
 * picker, the duel's count and bar, the saved game's row and its notice: the
 * estimate while the game runs, and what it took once it is over. It never
 * grows: smart stops at its estimate.
 */
fun expectedDuels(spec: GameSpec, progress: GameProgress): Int = when {
    progress.mainOver -> progress.played
    spec.kind in PLANNED -> progress.planned
    else -> estimatedDuels(spec.kind, spec.count)
}

fun expectedDuels(spec: GameSpec, history: List<Outcome>, sorted: List<Int> = emptyList()): Int =
    expectedDuels(spec, progress(spec, history, sorted))

/** These say the most they can still take, which only falls as cards settle early. */
private val PLANNED = setOf(GameKind.Quick, GameKind.Place, GameKind.Edges)

/** At 4 seconds a duel, the pace a person keeps looking at two pictures, in whole minutes rounded half up, never under one. */
fun estimatedMinutes(duels: Int): Int = minutesOf(duels * TENTHS_PER_DUEL)

internal fun minutesOf(tenths: Int): Int = maxOf(1, (tenths + TENTHS_PER_MINUTE / 2) / TENTHS_PER_MINUTE)

internal const val TENTHS_PER_DUEL = 40
private const val TENTHS_PER_MINUTE = 600
