package com.artiuillab.tieryourlife.feature.play.domain

/*
 * Quick sort (design brief of 22.12.2026, for 50 cards and more): every card
 * is shown once and its tier named, then smart puts the first tier's cards in
 * order. The website does the same; docs/play-vectors.json holds the cases.
 */

/** From this many cards the picker offers quick sort first. */
const val QUICK_FROM_CARDS = 50

/** The most tiers a card is sorted into: as many buttons as fit under a thumb. */
const val QUICK_MOST_TIERS = 6

/** The answer that leaves a card in Cards left. */
const val QUICK_SKIPPED = -1

/** The card to sort next, or null once every card has its answer. */
fun nextToSort(spec: GameSpec, sorted: List<Int>): Int? =
    if (sorted.size < spec.count) shuffled(spec.count, spec.seed)[sorted.size] else null

/** Each card's answer by its index; null for a card not shown yet. */
fun sortedTiers(spec: GameSpec, sorted: List<Int>): List<Int?> {
    val answers = arrayOfNulls<Int>(spec.count)
    shuffled(spec.count, spec.seed).zip(sorted).forEach { (card, answer) -> answers[card] = answer }
    return answers.toList()
}

/** The cards sorted into the first tier, in their original order: the ones smart plays between. */
fun topCards(spec: GameSpec, sorted: List<Int>): List<Int> =
    sortedTiers(spec, sorted).withIndex().filter { it.value == 0 }.map { it.index }

/** The game inside the first tier: smart that gives every card its own place. */
private fun insideTop(spec: GameSpec, cards: Int) = GameSpec(GameKind.Smart, cards, spec.seed, tiers = cards)

/** The duels after the sorting; none until every card is sorted, or when fewer than [MIN_PLAY_CARDS] made the first tier. */
internal fun quickPairs(spec: GameSpec, history: List<Outcome>, sorted: List<Int>): Progress {
    if (sorted.size < spec.count) return Progress(0, null)
    val top = topCards(spec, sorted)
    if (top.size < MIN_PLAY_CARDS) return Progress(0, null)
    val inside = smartPairs(insideTop(spec, top.size), history.among(top))
    val next = inside.next?.let { (first, second) -> top[first] to top[second] }
    // Smart's own count, which stands until it is over: what it still plans can grow.
    return inside.copy(next = next, planned = if (next == null) inside.used else smartLimit(top.size))
}

private fun List<Outcome>.among(cards: List<Int>): List<Outcome> {
    val at = cards.withIndex().associate { (index, card) -> card to index }
    return map { Outcome(at.getValue(it.first), at.getValue(it.second), it.winner?.let(at::getValue)) }
}

/**
 * Where quick sort leaves its cards, stopped anywhere: a row a tier, the first
 * by its duels, the others in their original order. A skipped card, or one not
 * shown yet, is in none.
 */
fun quickResult(spec: GameSpec, history: List<Outcome>, sorted: List<Int>): List<List<Int>> {
    val answers = sortedTiers(spec, sorted)
    val top = topCards(spec, sorted)
    val ordered = standing(top.size, history.among(top).duels()).order.map { top[it] }
    return List(spec.tiers ?: 1) { tier -> if (tier == 0) ordered else answers.indices.filter { answers[it] == tier } }
}

/** 1.2 seconds a card to sort and 4 a duel, the first tier taken to hold its even share; whole minutes, never under one. */
fun quickMinutes(count: Int, tiers: Int): Int {
    val top = (count + tiers - 1) / tiers
    val duels = if (top < MIN_PLAY_CARDS) 0 else smartLimit(top)
    return minutesOf(count * TENTHS_PER_CARD + duels * TENTHS_PER_DUEL)
}

private const val TENTHS_PER_CARD = 12
