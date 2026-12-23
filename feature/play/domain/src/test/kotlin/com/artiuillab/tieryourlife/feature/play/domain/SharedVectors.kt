package com.artiuillab.tieryourlife.feature.play.domain

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonArray
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.File

/** The vectors both platforms check: docs/play-vectors.json at the repository's root. */
internal val vectorsFile: File = generateSequence(File("").absoluteFile) { it.parentFile }
    .map { File(it, "docs/play-vectors.json") }
    .first { it.parentFile.isDirectory && File(it.parentFile.parentFile, "settings.gradle.kts").isFile }

/** The games over all the cards chosen; quick, place and edges have cases of their own below. */
internal val wholeGames = listOf(GameKind.Smart, GameKind.Swiss, GameKind.Hill, GameKind.Bracket)

internal data class StandingCase(val name: String, val count: Int, val tierCount: Int, val duels: List<Duel>)

internal data class GameCase(
    val name: String,
    val spec: GameSpec,
    val tierCount: Int,
    val answers: String,
    val script: List<String> = emptyList(),
)

internal val standingCases = listOf(
    StandingCase("nothing to rank", 0, 5, emptyList()),
    StandingCase("one card", 1, 5, emptyList()),
    StandingCase("no duels yet", 4, 5, emptyList()),
    StandingCase("a chain", 5, 5, listOf(Duel(0, 1), Duel(1, 2), Duel(2, 3), Duel(3, 4))),
    StandingCase(
        "two clear groups leave the middle empty",
        6,
        5,
        (0..2).flatMap { top -> (3..5).map { bottom -> Duel(top, bottom) } },
    ),
    StandingCase("an unbeaten card stays finite", 3, 3, listOf(Duel(0, 1), Duel(0, 1), Duel(0, 2), Duel(0, 2), Duel(1, 2))),
    StandingCase("a cycle is a tie, broken by original order", 3, 4, listOf(Duel(0, 1), Duel(1, 2), Duel(2, 0))),
    StandingCase("a single tier holds everything", 4, 1, listOf(Duel(3, 2), Duel(2, 1), Duel(1, 0))),
    StandingCase("more tiers than cards", 3, 6, listOf(Duel(2, 1), Duel(2, 0), Duel(1, 0), Duel(2, 1))),
    StandingCase(
        "a card nobody met sits by its strength",
        5,
        5,
        listOf(Duel(0, 1), Duel(0, 2), Duel(0, 3), Duel(1, 2), Duel(1, 3), Duel(2, 3)),
    ),
    StandingCase(
        "ties stay together, and fewer groups than tiers spread by strength",
        6,
        6,
        listOf(Duel(0, 1), Duel(1, 0), Duel(2, 3), Duel(3, 2), Duel(4, 5), Duel(5, 4)) +
            (0..1).flatMap { top -> (2..5).map { Duel(top, it) } } +
            (2..3).flatMap { middle -> (4..5).map { Duel(middle, it) } },
    ),
)

internal val gameCases = listOf(
    GameCase("hill, earlier card wins", GameSpec(GameKind.Hill, 7, seed = 7), 5, "lowerWins"),
    GameCase("hill, later card wins, then close calls", GameSpec(GameKind.Hill, 7, seed = 7, refine = true), 5, "higherWins"),
    GameCase("bracket of seven, earlier card wins", GameSpec(GameKind.Bracket, 7, seed = 42), 5, "lowerWins"),
    GameCase("bracket of eight with skips", GameSpec(GameKind.Bracket, 8, seed = 3), 4, "script", listOf("first", "skip", "second")),
    GameCase("swiss of five, earlier card wins", GameSpec(GameKind.Swiss, 5, seed = 1), 5, "lowerWins"),
    GameCase("swiss of nine, later card wins, then close calls", GameSpec(GameKind.Swiss, 9, seed = 99, refine = true), 5, "higherWins"),
    GameCase("swiss of two runs out of new pairs", GameSpec(GameKind.Swiss, 2, seed = 5), 3, "lowerWins"),
    GameCase("bracket of sixteen is held to three groups by thin evidence", GameSpec(GameKind.Bracket, 16, seed = 1), 8, "lowerWins"),
    GameCase("hill of twenty is held to three groups by thin evidence", GameSpec(GameKind.Hill, 20, seed = 20), 10, "lowerWins"),
    GameCase("swiss of twelve fills seven tiers", GameSpec(GameKind.Swiss, 12, seed = 12), 7, "lowerWins"),
    GameCase("swiss of sixty-four fills twenty tiers", GameSpec(GameKind.Swiss, 64, seed = 64), 20, "lowerWins"),
    GameCase("swiss of sixty-four into two tiers", GameSpec(GameKind.Swiss, 64, seed = 64), 2, "lowerWins"),
    smartCase("smart of two asks one duel", 2, seed = 2, tierCount = 2, "lowerWins"),
    smartCase("smart of ten, earlier card wins, five tiers", 10, seed = 10, tierCount = 5, "lowerWins"),
    smartCase(
        "smart of twelve with skips into four tiers",
        12,
        seed = 12,
        tierCount = 4,
        "script",
        listOf("first", "second", "first", "skip", "second"),
    ),
    smartCase("smart of eight in one tier orders it", 8, seed = 8, tierCount = 8, "higherWins"),
    smartCase(
        "smart of twenty, answers that disagree, six tiers",
        20,
        seed = -7,
        tierCount = 6,
        "script",
        listOf("first", "first", "second", "first", "second", "second", "skip"),
    ),
    smartCase("smart of forty, later card wins, five tiers", 40, seed = 40, tierCount = 5, "higherWins"),
    // Design brief of 22.12: smart stops at two and a half duels a card, however its answers go.
    smartCase(
        "smart at its ceiling: thirty in one tier, answers that disagree",
        30,
        seed = 30,
        tierCount = 30,
        "script",
        listOf("first", "second", "second", "first", "skip", "second", "first"),
    ),
    // Place into (design brief of 22.12): fewer cards than groups, and one tier with the rest left in the pool.
    GameCase("smart of three into five tiers", GameSpec(GameKind.Smart, 3, seed = 3, tiers = 3), 5, "lowerWins"),
    GameCase("smart of three into five tiers, the rest left: the sixth group", GameSpec(GameKind.Smart, 3, seed = 3, tiers = 3), 6, "lowerWins"),
    smartCase("smart of eight into one tier, the rest left: the second group", 8, seed = 8, tierCount = 2, "higherWins"),
)

/** A game stopped part way: its tiers from the duels so far, as Put on my list places them. */
internal data class StopCase(val name: String, val game: GameCase, val after: Int)

internal val stopCases = listOf(
    StopCase("smart of twenty stopped after twelve duels", smartCase("", 20, seed = 21, tierCount = 5, "lowerWins"), after = 12),
    StopCase("losers stay of nine stopped after the first round", GameCase("", GameSpec(GameKind.Swiss, 9, seed = 9), 4, "higherWins"), after = 4),
    StopCase("bracket of eight stopped after one duel", GameCase("", GameSpec(GameKind.Bracket, 8, seed = 8), 3, "lowerWins"), after = 1),
)

/** Losers stay's and smart's first round, drawn from the seed. */
internal val firstRoundCases = listOf(6 to 1, 7 to 7, 10 to -3, 25 to 25)

/** A smart game's tiers are the case's tier count, as the website's specOf gives them. */
private fun smartCase(name: String, count: Int, seed: Int, tierCount: Int, answers: String, script: List<String> = emptyList()) =
    GameCase(name, GameSpec(GameKind.Smart, count, seed, tiers = tierCount), tierCount, answers, script)

internal data class RefineCase(val name: String, val count: Int, val history: List<Outcome>)

internal val refineCases = listOf(
    RefineCase(
        "on equal gaps the card above wins",
        5,
        listOf(Outcome(0, 1, winner = 0), Outcome(1, 2, winner = 1), Outcome(2, 0, winner = 2)),
    ),
)

/** Plays a case to the end with its answer rule. */
internal fun play(case: GameCase): List<Outcome> {
    val history = mutableListOf<Outcome>()
    var pair = nextPair(case.spec, history)
    while (pair != null) {
        val (first, second) = pair
        val winner = when (case.answers) {
            "lowerWins" -> minOf(first, second)
            "higherWins" -> maxOf(first, second)
            else -> when (case.script[history.size % case.script.size]) {
                "first" -> first
                "second" -> second
                else -> null
            }
        }
        history += Outcome(first, second, winner)
        pair = nextPair(case.spec, history)
    }
    return history
}

internal fun buildVectors(): JsonObject = buildJsonObject {
    put("version", 4)
    put("mulberry32", randomVectors())
    put("shuffle", shuffleVectors())
    put("standings", standingVectors())
    put("games", gameVectors())
    put("refine", refineVectors())
    put("firstRound", firstRoundVectors())
    put("stops", stopVectors())
    put("quick", quickVectors())
    put("place", placeVectors())
    put("edges", edgeVectors())
}

private fun firstRoundVectors() = buildJsonArray {
    firstRoundCases.forEach { (count, seed) ->
        add(
            buildJsonObject {
                put("count", count)
                put("seed", seed)
                putJsonArray("pairs") {
                    firstRound(count, seed).forEach { (first, second) ->
                        addJsonArray {
                            add(first)
                            add(second)
                        }
                    }
                }
            },
        )
    }
}

private fun stopVectors() = buildJsonArray {
    stopCases.forEach { case ->
        val spec = case.game.spec
        val history = play(case.game).take(case.after)
        add(
            buildJsonObject {
                put("name", case.name)
                put("kind", spec.kind.name.lowercase())
                put("count", spec.count)
                put("seed", spec.seed)
                put("tierCount", case.game.tierCount)
                put("answers", case.game.answers)
                put("after", case.after)
                putJsonObject("expect") {
                    put("history", historyJson(history))
                    put("tiers", tiersJson(result(spec, history, case.game.tierCount)))
                    put("next", nextPair(spec, history)?.let { (first, second) -> JsonArray(listOf(JsonPrimitive(first), JsonPrimitive(second))) } ?: JsonNull)
                    put("duels", expectedDuels(spec, history))
                }
            },
        )
    }
}

private fun refineVectors() = buildJsonArray {
    refineCases.forEach { case ->
        add(
            buildJsonObject {
                put("name", case.name)
                put("count", case.count)
                put("history", historyJson(case.history))
                putJsonObject("expect") {
                    putJsonArray("pairs") {
                        refinePairs(case.count, case.history).forEach { (upper, lower) ->
                            addJsonArray {
                                add(upper)
                                add(lower)
                            }
                        }
                    }
                }
            },
        )
    }
}

private fun randomVectors() = buildJsonArray {
    listOf(42, 0, -1).forEach { seed ->
        val random = Mulberry32(seed)
        add(
            buildJsonObject {
                put("seed", seed)
                putJsonArray("first") { repeat(5) { add(random.nextUInt()) } }
            },
        )
    }
}

private fun shuffleVectors() = buildJsonArray {
    listOf(7 to 7, 8 to 3, 10 to 123).forEach { (count, seed) ->
        add(
            buildJsonObject {
                put("count", count)
                put("seed", seed)
                putJsonArray("order") { shuffled(count, seed).forEach { add(it) } }
            },
        )
    }
}

private fun standingVectors() = buildJsonArray {
    standingCases.forEach { case ->
        val standing = standing(case.count, case.duels)
        add(
            buildJsonObject {
                put("name", case.name)
                put("count", case.count)
                put("tierCount", case.tierCount)
                putJsonArray("duels") {
                    case.duels.forEach { duel ->
                        addJsonArray {
                            add(duel.winner)
                            add(duel.loser)
                        }
                    }
                }
                putJsonObject("expect") {
                    putJsonArray("order") { standing.order.forEach { add(it) } }
                    putJsonArray("logStrength") { standing.logStrength.forEach { add(it) } }
                    putJsonArray("wins") { standing.wins.forEach { add(it) } }
                    putJsonArray("played") { standing.played.forEach { add(it) } }
                    val placed = tiers(standing, case.tierCount)
                    put("tiers", tiersJson(placed))
                    put("thin", isThin(standing))
                }
            },
        )
    }
}

private fun gameVectors() = buildJsonArray {
    gameCases.forEach { case ->
        val history = play(case)
        add(
            buildJsonObject {
                put("name", case.name)
                put("kind", case.spec.kind.name.lowercase())
                put("count", case.spec.count)
                put("seed", case.spec.seed)
                put("refine", case.spec.refine)
                put("tierCount", case.tierCount)
                put("answers", case.answers)
                if (case.script.isNotEmpty()) putJsonArray("script") { case.script.forEach { add(it) } }
                putJsonObject("expect") {
                    put("history", historyJson(history))
                    val placed = result(case.spec, history, case.tierCount)
                    put("tiers", tiersJson(placed))
                    put("thin", isThin(standing(case.spec.count, history.duels())))
                }
            },
        )
    }
}

/**
 * Answers for the games of 23.12.2026: the card with the lower rank wins, and
 * the duels numbered in [skips], from 0, are skipped.
 */
internal data class RankedCase(val name: String, val spec: GameSpec, val rank: List<Int>, val sorted: List<Int> = emptyList(), val skips: Set<Int> = emptySet())

private fun quickCase(name: String, count: Int, seed: Int, tiers: Int, sorted: List<Int>, skips: Set<Int> = emptySet()) =
    RankedCase(name, GameSpec(GameKind.Quick, count, seed, tiers = tiers), shuffled(count, seed + 1), sorted, skips)

internal val quickCases = listOf(
    quickCase("half sorted: no duels yet", 8, seed = 3, tiers = 3, listOf(0, 2, 0, -1)),
    quickCase("two cards in the first tier need no duels", 6, seed = 5, tiers = 2, listOf(0, 1, 1, 0, -1, 1)),
    quickCase("all in the first tier", 7, seed = 11, tiers = 5, List(7) { 0 }),
    quickCase("twenty into five, some skipped", 20, seed = -4, tiers = 5, List(20) { if (it % 7 == 6) -1 else (it * 3) % 5 % 3 }, skips = setOf(2)),
    quickCase("fifty into four", 50, seed = 50, tiers = 4, List(50) { it % 4 }),
)

private fun placeCase(name: String, tiers: Int, rank: List<Int>, skips: Set<Int> = emptySet()) =
    RankedCase(name, GameSpec(GameKind.Place, rank.size, seed = 1, tiers = tiers), rank, skips = skips)

/** The new cards' ranks, then the tiers' lowest cards', best first. */
internal val placeCases = listOf(
    placeCase("one new card, two tiers", 2, listOf(5, 1, 9)),
    placeCase("eight new cards, five tiers", 5, listOf(0, 11, 25, 31, 49, 60, 19, 38) + listOf(10, 20, 30, 40, 50)),
    placeCase("three tiers, a skip leaves the card", 3, listOf(1, 15, 29) + listOf(10, 20, 30), skips = setOf(1)),
    placeCase("six tiers", 6, listOf(5, 15, 25, 35, 45, 55) + listOf(10, 20, 30, 40, 50, 60)),
)

private fun edgeCase(name: String, groups: List<Int>, rank: List<Int>, skips: Set<Int> = emptySet()) =
    RankedCase(name, GameSpec(GameKind.Edges, rank.size, seed = 1, tiers = groups.size, groups = groups), rank, skips = skips)

internal val edgeCases = listOf(
    edgeCase("in order: nobody moves", listOf(2, 4, 4, 4, 2), (0 until 16).toList()),
    edgeCase("the lowest of the first tier drops", listOf(2, 2), listOf(0, 9, 1, 2)),
    edgeCase("a card alone in its tier is both its edges", listOf(2, 1, 2), listOf(0, 5, 3, 1, 2)),
    edgeCase("a skip holds the card", listOf(2, 2), listOf(0, 9, 1, 2), skips = setOf(1)),
    edgeCase("the next lowest drops when the lowest won at once", listOf(2, 2), listOf(9, 0, 1, 2)),
)

/** Plays a ranked case to the end, with the count said before each duel. */
internal fun play(case: RankedCase): Pair<List<Outcome>, List<Int>> {
    val history = mutableListOf<Outcome>()
    val planned = mutableListOf<Int>()
    while (true) {
        planned += expectedDuels(case.spec, history, case.sorted)
        val (first, second) = nextPair(case.spec, history, case.sorted) ?: break
        val better = if (case.rank[first] < case.rank[second]) first else second
        history += Outcome(first, second, better.takeUnless { history.size in case.skips })
    }
    return history to planned
}

private fun ints(values: Collection<Int?>) = JsonArray(values.map { value -> value?.let { JsonPrimitive(it) } ?: JsonNull })

private fun rankedVectors(cases: List<RankedCase>, expect: (RankedCase, List<Outcome>) -> Pair<String, JsonElement>) = buildJsonArray {
    cases.forEach { case ->
        val (history, planned) = play(case)
        add(
            buildJsonObject {
                put("name", case.name)
                put("count", case.spec.count)
                put("seed", case.spec.seed)
                put("tiers", case.spec.tiers)
                case.spec.groups?.let { put("groups", ints(it)) }
                put("rank", ints(case.rank))
                if (case.spec.kind == GameKind.Quick) put("sorted", ints(case.sorted))
                if (case.skips.isNotEmpty()) put("skips", ints(case.skips))
                putJsonObject("expect") {
                    put("history", historyJson(history))
                    put("planned", ints(planned))
                    expect(case, history).let { (key, value) -> put(key, value) }
                }
            },
        )
    }
}

private fun quickVectors() = rankedVectors(quickCases) { case, history -> "tiers" to tiersJson(quickResult(case.spec, history, case.sorted)) }

private fun placeVectors() = rankedVectors(placeCases) { case, history -> "tierOf" to ints(placedTiers(case.spec, history)) }

private fun edgeVectors() = rankedVectors(edgeCases) { case, history -> "dropped" to ints(droppedCards(case.spec, history)) }

private fun historyJson(history: List<Outcome>): JsonElement = buildJsonArray {
    history.forEach { outcome ->
        addJsonArray {
            add(outcome.first)
            add(outcome.second)
            add(outcome.winner?.let { JsonPrimitive(it) } ?: JsonNull)
        }
    }
}

private fun tiersJson(tiers: List<List<Int>>): JsonElement = buildJsonArray {
    tiers.forEach { tier -> add(JsonArray(tier.map { JsonPrimitive(it) })) }
}
