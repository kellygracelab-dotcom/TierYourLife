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
    val answers = (game?.get("history") as? JsonArray)?.size ?: 0
    return GameAge(startedAt, answers)
}

/**
 * A board's game changed both on this phone and elsewhere (Coordinator, 29.11):
 * never a second board, the cards being the same. The newer game stays,
 * started later or as late with more answers, as `latestGame` offers it; the
 * account's when they are as new. A game ended on one side while the same game
 * went on on the other stays ended; a new game started on the other stays.
 * The site decides the same, so both arrive at one board.
 */
internal fun newerGame(before: String?, here: String?, there: String?): Pick {
    val was = ageOf(before)?.startedAt
    val ours = ageOf(here)
    val theirs = ageOf(there)
    return when {
        ours == null -> if (theirs != null && theirs.startedAt != was) Pick.THEIRS else Pick.OURS
        theirs == null -> if (ours.startedAt != was) Pick.OURS else Pick.THEIRS
        compareValuesBy(ours, theirs, { it.startedAt }, { it.answers }) > 0 -> Pick.OURS
        else -> Pick.THEIRS
    }
}
