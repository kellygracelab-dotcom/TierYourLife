package com.artiuillab.tieryourlife.feature.play.domain

/*
 * The two games over a board already placed (design brief of 22.12.2026):
 * nothing moves but the new cards, or a card that keeps losing at its tier's
 * edge. The website does the same; docs/play-vectors.json holds the cases.
 */

/** The answered duels so far, one read at a time; [missing] is the pair to ask once they run out. */
private class Answers(private val history: List<Outcome>) {
    var used = 0
        private set
    var missing: Pair<Int, Int>? = null
        private set

    fun of(first: Int, second: Int): Outcome? {
        val outcome = history.getOrNull(used)
        if (outcome == null) missing = first to second else used++
        return outcome
    }
}

/** Duels a binary search over [tiers] takes at most. */
fun placeDuels(tiers: Int): Int = if (tiers < 2) 0 else Int.SIZE_BITS - Integer.numberOfLeadingZeros(tiers - 1)

private class Placing(val progress: Progress, val tierOf: List<Int?>)

/**
 * Place the new cards: the game's cards are the new ones, then one a tier,
 * its lowest, top to bottom. Each new card looks for its tier by halves: a win
 * over a tier's lowest card puts it there or higher, a loss lower. A skip
 * leaves it where it was.
 */
private fun placing(spec: GameSpec, history: List<Outcome>): Placing {
    val tiers = spec.tiers ?: 1
    val fresh = spec.count - tiers
    val answers = Answers(history)
    val tierOf = MutableList<Int?>(fresh) { null }
    for (card in 0 until fresh) {
        var low = 0
        var high = tiers - 1
        var skipped = false
        while (low < high && !skipped) {
            val middle = (low + high) / 2
            val outcome = answers.of(card, fresh + middle)
                ?: return Placing(Progress(answers.used, answers.missing, planned = answers.used + placeDuels(high - low + 1) + (fresh - card - 1) * placeDuels(tiers)), tierOf)
            when (outcome.winner) {
                null -> skipped = true
                card -> high = middle
                else -> low = middle + 1
            }
        }
        if (!skipped) tierOf[card] = low
    }
    return Placing(Progress(answers.used, null), tierOf)
}

internal fun placePairs(spec: GameSpec, history: List<Outcome>): Progress = placing(spec, history).progress

/** The tier each new card found, by index; null for one skipped or not finished, which stays where it is. */
fun placedTiers(spec: GameSpec, history: List<Outcome>): List<Int?> = placing(spec, history).tierOf

/** How many cards of a tier meet the next tier's at their edge. */
const val EDGE_CARDS = 2

private const val EDGE_DUELS = 3

private class Edge(val above: List<Int>, val below: List<Int>) {
    val most: Int get() = below.size + above.size - 1
}

/** The edges between neighbouring groups: the lowest cards above, lowest first, and the highest below, highest first. */
private fun edgesOf(groups: List<Int>): List<Edge> {
    val starts = groups.runningFold(0, Int::plus)
    val rows = groups.mapIndexed { at, size -> (starts[at] until starts[at] + size).toList() }
    return rows.zipWithNext { above, below -> Edge(above.takeLast(EDGE_CARDS).reversed(), below.take(EDGE_CARDS)) }
}

/** Duels checking these groups' edges takes at most: 12 for five tiers. */
fun edgeDuels(groups: List<Int>): Int = edgesOf(groups).sumOf { it.most }

private class Checking(val progress: Progress, val dropped: List<Int>)

/**
 * Check the tier edges, top to bottom, at most [EDGE_DUELS] duels each: the
 * lowest card above meets the highest below until it wins or is skipped, and
 * drops a tier only if it lost to them all; then the next lowest, if the edge
 * has duels left for it.
 */
private fun checking(spec: GameSpec, history: List<Outcome>): Checking {
    val edges = edgesOf(spec.groups.orEmpty())
    val answers = Answers(history)
    val dropped = mutableListOf<Int>()
    edges.forEachIndexed { at, edge ->
        val started = answers.used
        for (card in edge.above) {
            if (EDGE_DUELS - (answers.used - started) < edge.below.size) break
            val held = edge.below.any { rival ->
                val outcome = answers.of(card, rival)
                    ?: return Checking(Progress(answers.used, answers.missing, planned = started + edge.most + edges.drop(at + 1).sumOf { it.most }), dropped)
                outcome.winner != rival
            }
            if (!held) dropped += card
        }
    }
    return Checking(Progress(answers.used, null), dropped)
}

internal fun edgeCheckPairs(spec: GameSpec, history: List<Outcome>): Progress = checking(spec, history).progress

/** The cards that lost at their edge and go one tier down. */
fun droppedCards(spec: GameSpec, history: List<Outcome>): List<Int> = checking(spec, history).dropped
