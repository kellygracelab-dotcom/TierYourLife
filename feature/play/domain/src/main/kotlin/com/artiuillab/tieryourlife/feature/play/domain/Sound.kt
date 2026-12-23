package com.artiuillab.tieryourlife.feature.play.domain

/** A game read back, from the account or this phone's file, before anything plays on. */
internal class ReadGame(val spec: GameSpec, val history: List<Outcome>, val sorted: List<Int>, val into: Int?)

/** Whether a game's own fields hold together, as the proxy checks them; what a kind does not use is not looked at. */
internal fun ReadGame.isSound(): Boolean = when (spec.kind) {
    GameKind.Smart -> spec.tiers in 1..spec.count
    GameKind.Quick -> goesInto(2..QUICK_MOST_TIERS) && isSorted()
    GameKind.Place -> goesInto(2 until spec.count)
    GameKind.Edges -> goesInto(2..spec.count) && spec.groups.orEmpty().let { it.size == into && it.all { cards -> cards >= 1 } && it.sum() == spec.count }
    else -> true
}

/** As many tiers as the result goes into, and no close calls. */
private fun ReadGame.goesInto(tiers: IntRange): Boolean = into != null && into in tiers && spec.tiers == into && !spec.refine

/** One answer a card at most, and duels only once all are sorted, between the first tier's cards. */
private fun ReadGame.isSorted(): Boolean {
    val answered = sorted.size <= spec.count && sorted.all { it in QUICK_SKIPPED until (into ?: 0) }
    if (!answered || history.isEmpty()) return answered
    val top = topCards(spec, sorted).toSet()
    return sorted.size == spec.count && history.all { it.first in top && it.second in top }
}

/** Public for the file's reader, which keeps the same rules. */
fun isSoundGame(spec: GameSpec, history: List<Outcome>, sorted: List<Int>, into: Int?): Boolean = ReadGame(spec, history, sorted, into).isSound()

/** The kinds that say how many tiers they are cut or sorted into. */
val GameKind.keepsTiers: Boolean get() = this in setOf(GameKind.Smart, GameKind.Quick, GameKind.Place, GameKind.Edges)
