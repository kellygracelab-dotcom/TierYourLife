package com.artiuillab.tieryourlife.feature.play.presentation

import com.artiuillab.tieryourlife.feature.tier.domain.RecordingTierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.lists.withItemMoved
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository

internal const val POOL = 99L

/** A board from tier ids to card ids, the pool last; a card's title is its id, its uid "c" and its id, a tier's "t" and its id. */
internal fun board(vararg tiers: Pair<Long, List<Long>>, id: Long = 1): TierList = TierList(
    id = id,
    title = "Films",
    tiers = tiers.map { (tierId, cards) ->
        Tier(
            id = tierId,
            label = if (tierId == POOL) "Pool" else "T$tierId",
            colorLight = "#B03A32",
            colorDark = "#F1948C",
            items = cards.map { TierItem(it, "Card $it", null, uid = "c$it") },
            isPool = tierId == POOL,
            uid = "t$tierId",
        )
    },
)

internal fun TierList.ids(): List<Pair<Long, List<Long>>> = tiers.map { tier -> tier.id to tier.items.map { it.id } }

/**
 * A repository holding one board that moves its cards the way the database does, and remembers every move.
 * The board is written on the main thread and read from the test's own, so each write is seen at once.
 */
internal class MovingTierRepository(
    @Volatile var board: TierList,
    private val rest: TierRepository = RecordingTierRepository(),
) : TierRepository by rest {

    val moves = mutableListOf<Move>()

    /** Every game written to the board, the last one on it. */
    val plays = mutableListOf<String?>()

    override suspend fun getTierListById(id: Long): TierList? = board.takeIf { it.id == id }

    override suspend fun moveItem(itemId: Long, toTierId: Long, toPosition: Int) {
        moves += Move(itemId, toTierId, toPosition)
        board = board.withItemMoved(itemId, toTierId, toPosition)
    }

    override suspend fun setPlay(id: Long, play: String?) {
        plays += play
        board = board.copy(play = play)
    }

    override suspend fun arrangeBoard(id: Long, expected: Map<Long, List<Long>>, target: Map<Long, List<Long>>): Boolean {
        if (board.tiers.associate { it.id to it.items.map { card -> card.id } } != expected) return false
        if (!com.artiuillab.tieryourlife.feature.tier.domain.lists.sameLayoutCards(expected, target)) return false
        val cards = board.tiers.flatMap { it.items }.associateBy { it.id }
        board = board.copy(tiers = board.tiers.map { it.copy(items = target.getValue(it.id).map(cards::getValue)) })
        return true
    }

    override suspend fun addTiers(id: Long, rows: List<Tier>): List<Long> {
        val own = board.tiers.associateBy { it.id }
        val ranked = rows.map { row -> own[row.id] ?: row.copy(id = ADDED - row.id, uid = "t${ADDED - row.id}") }
        board = board.copy(tiers = ranked + board.tiers.filter { it.isPool })
        return ranked.map { it.id }.filter { it !in own }
    }

    override suspend fun removeEmptyTiers(id: Long, tierIds: List<Long>): Boolean {
        if (board.tiers.any { it.id in tierIds && it.items.isNotEmpty() }) return false
        board = board.copy(tiers = board.tiers.filterNot { it.id in tierIds })
        return true
    }

    private companion object {
        const val ADDED = 500L
    }
}
