package com.artiuillab.tieryourlife.feature.tier.data.sync

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/** When a game began, and how far it went. */
private data class GameAge(val startedAt: Long, val answers: Int)

private fun ageOf(play: String?): GameAge? {
    play ?: return null
    val game = runCatching { Json.parseToJsonElement(play) }.getOrNull() as? JsonObject
    val startedAt = (game?.get("startedAt") as? JsonPrimitive)?.longOrNull ?: 0
    // Quick sort's cards sorted count as its duels do.
    val answers = listOf("sorted", "history").sumOf { (game?.get(it) as? JsonArray)?.size ?: 0 }
    return GameAge(startedAt, answers)
}

/**
 * A board's game changed both on this phone and elsewhere (Coordinator, 29.11):
 * never a second board, the cards being the same. The newer game stays,
 * started later or as late with more answers, as `latestGame` offers it; the
 * account's when they are as new. A game on one side only stays: no game never
 * wins, so no answers are lost. The site decides the same (Web, 29.11), so
 * both arrive at one board.
 */
internal fun newerGame(here: String?, there: String?): Pick {
    val ours = ageOf(here) ?: return Pick.THEIRS
    val theirs = ageOf(there) ?: return Pick.OURS
    return if (compareValuesBy(ours, theirs, { it.startedAt }, { it.answers }) > 0) Pick.OURS else Pick.THEIRS
}
