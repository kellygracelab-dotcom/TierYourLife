package com.artiuillab.tieryourlife.feature.play.presentation

import com.artiuillab.tieryourlife.feature.play.domain.SavedGame
import com.artiuillab.tieryourlife.feature.play.domain.duels
import com.artiuillab.tieryourlife.feature.play.domain.quickResult
import com.artiuillab.tieryourlife.feature.play.domain.shuffled
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

private const val CARDS_AHEAD = 4

/** The first tier a quick sort puts cards in, by its name on the board now. */
internal fun topLabel(game: SavedGame, board: TierList): String {
    val top = game.into?.firstOrNull()
    return board.tiers.firstOrNull { it.id == top }?.label.orEmpty()
}

/** The next card to sort; null once all are, or in any other game. */
internal fun sortingOf(session: Session): PlayStage.Sorting? {
    val game = session.game
    if (!game.isSorting) return null
    val order = shuffled(game.spec.count, game.spec.seed)
    val at = game.sorted.size
    val groups = destinationsOf(session.board).associateBy { it.tierId }
    return PlayStage.Sorting(
        SortState(
            card = session.card(order[at]),
            number = at + 1,
            total = game.spec.count,
            tiers = game.into.orEmpty().mapIndexedNotNull { tier, id -> groups[id]?.let { SortTier(it, game.sorted.count { answer -> answer == tier }) } },
            canUndo = at > 0,
            ahead = order.drop(at + 1).take(CARDS_AHEAD).mapNotNull { session.card(it).imageUrl },
        ),
    )
}

/** Quick sort's cards in the tiers named for them, the first tier by its duels; a skipped card, or one not shown, stays where it was. */
internal fun sortedResult(session: Session, intoMine: Boolean): ResultState {
    val game = session.game
    val ranked = session.board.tiers.filterNot { it.isPool }.associateBy { it.id }
    val rows = game.into.orEmpty().zip(quickResult(game.spec, game.history, game.sorted))
    return ResultState(
        kind = game.spec.kind,
        duels = game.history.duels().size,
        tiers = rows.mapNotNull { (id, cards) -> ranked[id]?.let { tier -> resultTier(tier, cards.map { ResultCard(session.card(it), dashed = false) }) } },
        dashed = 0,
        thin = false,
        refineDuels = 0,
        intoMine = intoMine,
        unplayedCount = unplayedIn(session.board, game, game.ids.toSet()),
        sorted = rows.sumOf { it.second.size },
    )
}
