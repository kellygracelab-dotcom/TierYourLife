package com.artiuillab.tieryourlife.feature.play.presentation

import com.artiuillab.tieryourlife.feature.play.domain.GameKind
import com.artiuillab.tieryourlife.feature.play.domain.MIN_PLAY_CARDS
import com.artiuillab.tieryourlife.feature.play.domain.Outcome
import com.artiuillab.tieryourlife.feature.play.domain.Resumption
import com.artiuillab.tieryourlife.feature.play.domain.SavedGame
import com.artiuillab.tieryourlife.feature.play.domain.answers
import com.artiuillab.tieryourlife.feature.play.domain.bracketRound
import com.artiuillab.tieryourlife.feature.play.domain.duels
import com.artiuillab.tieryourlife.feature.play.domain.expectedDuels
import com.artiuillab.tieryourlife.feature.play.domain.isDashed
import com.artiuillab.tieryourlife.feature.play.domain.isThin
import com.artiuillab.tieryourlife.feature.play.domain.lostTier
import com.artiuillab.tieryourlife.feature.play.domain.nextPair
import com.artiuillab.tieryourlife.feature.play.domain.progress
import com.artiuillab.tieryourlife.feature.play.domain.refineDuels
import com.artiuillab.tieryourlife.feature.play.domain.resumeOn
import com.artiuillab.tieryourlife.feature.play.domain.standing
import com.artiuillab.tieryourlife.feature.play.domain.swissRounds
import com.artiuillab.tieryourlife.feature.play.domain.tiers
import com.artiuillab.tieryourlife.feature.tier.board.play.PlayRequest
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/**
 * A game: where it is kept, the board its cards were read from, the game itself, and whether that board is your own.
 * [added] are the tiers put on the board for this very game, which go again when nothing comes of it.
 */
internal data class Session(
    val key: String,
    val board: TierList,
    val game: SavedGame,
    val own: Boolean,
    val added: List<Long> = emptyList(),
    val earlierKey: String? = null,
) {
    constructor(request: PlayRequest, game: SavedGame, added: List<Long> = emptyList()) :
        this(request.key, request.board, game, own = !request.intoMine, added = added, earlierKey = request.earlierKey)

    private val cards = board.tiers.flatMap { it.items }.associateBy { it.id }

    fun card(index: Int): TierItem {
        val id = game.ids[index]
        return cards[id] ?: TierItem(id = id, title = "", imageUrl = null)
    }
}

/** "Choose cards" rows: the pool first, then each tier that has cards, as the design lists them. */
internal fun groupsOf(board: TierList): List<CardGroup> =
    (board.tiers.filter { it.isPool } + board.tiers.filterNot { it.isPool })
        .filter { it.items.isNotEmpty() }
        .map(::groupOf)

/** The tiers a result can go into: every ranked one, with cards or without. */
internal fun destinationsOf(board: TierList): List<CardGroup> = board.tiers.filterNot { it.isPool }.map(::groupOf)

private fun groupOf(tier: Tier) = CardGroup(
    tierId = tier.id,
    label = tier.label,
    caption = tier.caption,
    colorLight = tier.colorLight,
    colorDark = tier.colorDark,
    count = tier.items.size,
    isPool = tier.isPool,
)

internal fun cardsOf(board: TierList): List<CardOption> =
    board.playOrder().flatMap { tier -> tier.items.map { CardOption(it, tier.id) } }.distinctBy { it.item.id }

internal fun quickCounts(available: Int): List<Int> =
    generateSequence(FIRST_QUICK_COUNT) { if (it <= Int.MAX_VALUE / 2) it * 2 else null }.takeWhile { it <= available }.toList()

/** Duels a game will take, the number the picker promised: see [expectedDuels]. */
internal fun totalOf(game: SavedGame): Int = expectedDuels(game.spec, game.history, game.sorted)

/** Quick sort still has cards to show. */
internal val SavedGame.isSorting: Boolean get() = spec.kind == GameKind.Quick && sorted.size < spec.count

/** How far a game is and out of how many: cards while they are sorted, duels otherwise. */
internal fun howFar(game: SavedGame): Pair<Int, Int> =
    if (game.isSorting) game.sorted.size to game.spec.count else progress(game.spec, game.history, game.sorted).played to totalOf(game)

/** The game put down for [board], whose result goes onto [onto]: the same board, or Mine beside someone else's. */
internal fun offerFor(saved: SavedGame, board: TierList, onto: TierList = board): ResumeOffer {
    val cards = board.cardsIn(null)
    val resumption = saved.resumeOn(cards.map { it.id }, board.tierRowIds())
    val game = (resumption as? Resumption.Ready)?.game ?: saved
    val tierGone = saved.lostTier(board.tierRowIds())
    val (played, total) = howFar(game)
    val soFar = if (resumption is Resumption.Ready) resultOf(Session("", board, game, own = true), intoMine = false, partial = true) else null
    return ResumeOffer(
        kind = game.spec.kind,
        played = played,
        total = total,
        startedAt = saved.startedAt,
        changed = resumption is Resumption.Changed,
        joined = (resumption as? Resumption.Ready)?.joined ?: 0,
        // What it asked was about the board as it stood then.
        canStartAgain = !saved.spec.kind.keepsBoard && !tierGone && saved.ids.count { id -> cards.any { it.id == id } } >= MIN_PLAY_CARDS,
        tierGone = tierGone,
        savedAt = saved.touchedAt,
        cards = game.newCards,
        tiers = soFar?.takeIf { it.moves }?.tiers.orEmpty().filterNot { it.isPool },
        left = soFar?.let { onto.leftWith(it, game) } ?: 0,
        sorting = if (game.spec.kind == GameKind.Quick) SortingOffer(game.sorted.size, game.spec.count, topLabel(game, board)) else null,
        bracket = if (game.spec.kind == GameKind.Bracket) bracketRound(game.spec.count, played) else null,
        into = saved.into?.takeUnless { tierGone || saved.spec.kind.keepsBoard },
        leaveRest = saved.leaveRest,
    )
}

/** The cards the game is about: without the one a tier that new cards are measured by. */
private val SavedGame.newCards: Int get() = if (spec.kind == GameKind.Place) ids.size - into.orEmpty().size else ids.size

/** The next duel; null once the game is over. */
internal fun stageOf(session: Session): PlayStage.Dueling? {
    val spec = session.game.spec
    val history = session.game.history
    val sorted = session.game.sorted
    val pair = nextPair(spec, history, sorted) ?: return null
    val progress = progress(spec, history, sorted)
    val refining = progress.mainOver
    return PlayStage.Dueling(
        DuelState(
            kind = spec.kind,
            first = session.card(pair.first),
            second = session.card(pair.second),
            number = if (refining) progress.refineAsked + 1 else progress.played + 1,
            total = if (refining) progress.refineTotal else expectedDuels(spec, progress),
            round = progress.round,
            rounds = if (spec.kind == GameKind.Swiss) swissRounds(spec.count) else 0,
            refining = refining,
            inside = if (spec.kind == GameKind.Quick) topLabel(session.game, session.board) else null,
            cards = session.game.newCards,
            canUndo = session.game.answers > 0,
            ahead = picturesAhead(session, pair),
        ),
    )
}

/**
 * The pictures of the duels that can come next, whichever card is picked or
 * skipped, and of the ones after those: fetched while this duel is on screen,
 * so the next one opens with its pictures rather than grey cards.
 */
internal fun picturesAhead(session: Session, pair: Pair<Int, Int>, depth: Int = AHEAD_DUELS): List<String> {
    val spec = session.game.spec
    val seen = mutableSetOf(pair.first, pair.second)
    val ahead = mutableListOf<Int>()
    var level = listOf(session.game.history to pair)
    repeat(depth) {
        level = level.flatMap { (history, duel) ->
            listOf(duel.first, duel.second, null).mapNotNull { winner ->
                val after = history + Outcome(duel.first, duel.second, winner)
                nextPair(spec, after, session.game.sorted)?.let { after to it }
            }
        }.distinctBy { it.second }
        level.forEach { (_, next) -> listOf(next.first, next.second).filter(seen::add).forEach(ahead::add) }
    }
    return ahead.mapNotNull { session.card(it).imageUrl }
}

/** This duel's answers and the answers after them: a few new cards each, the ones already on screen left out. */
private const val AHEAD_DUELS = 2

/**
 * Where the game leaves its cards. One tier being ordered keeps them all in
 * it, best first, and when that tier is gone they go nowhere rather than
 * across the board; otherwise the board's tiers, or those chosen for the game,
 * take them as the engine cuts them, and the pool only what did not make the
 * last of them.
 */
internal fun resultOf(session: Session, intoMine: Boolean, partial: Boolean = false): ResultState {
    val game = session.game
    if (game.spec.kind == GameKind.Quick) return sortedResult(session, intoMine)
    if (game.spec.kind.keepsBoard) return placedResult(session, intoMine)
    val standing = standing(game.spec.count, game.history.duels())
    // A game stopped part way leaves a card that has not played yet where it was, not in the middle (design brief of 22.12).
    val played = game.history.filter { it.winner != null }.flatMap { listOf(it.first, it.second) }.toSet()
    val shown = { card: Int -> !partial || card in played }
    val ranked = session.board.tiers.filterNot { it.isPool }
    val keptId = game.scope?.singleOrNull()?.takeIf { game.keepTier }
    val kept = keptId?.let { id -> ranked.firstOrNull { it.id == id } }
    val into = game.into?.let { ids -> ranked.filter { it.id in ids } } ?: ranked
    // The pool stands last where the rest is left, and takes the lowest group.
    val targets = if (game.leaveRest) into + session.board.tiers.filter { it.isPool } else into
    val placed: List<Pair<Tier, List<Int>>> = when {
        kept != null -> listOf(kept to standing.order)
        keptId != null -> emptyList()
        targets.isEmpty() -> emptyList()
        else -> targets.zip(tiers(standing, targets.size))
    }
    val participants = game.ids.toSet()
    return ResultState(
        kind = game.spec.kind,
        duels = game.history.duels().size,
        tiers = placed.map { (tier, cards) -> resultTier(tier, cards.filter(shown).map { ResultCard(session.card(it), standing.isDashed(it)) }) },
        dashed = (0 until game.spec.count).count { shown(it) && standing.isDashed(it) },
        thin = isThin(standing),
        refineDuels = if (game.spec.refine) 0 else refineDuels(game.spec.count, game.history),
        intoMine = intoMine,
        unplayedCount = unplayedIn(session.board, game, participants),
        winner = winnerOf(session).takeUnless { partial },
    )
}

internal fun resultTier(tier: Tier, cards: List<ResultCard>) = ResultTier(
    tierId = tier.id,
    label = tier.label,
    colorLight = tier.colorLight,
    colorDark = tier.colorDark,
    cards = cards,
    caption = tier.caption?.takeIf { it.isNotBlank() },
    isPool = tier.isPool,
)

/** Who won a bracket's final; nobody when the final was skipped. */
private fun winnerOf(session: Session): TierItem? {
    val game = session.game
    if (game.spec.kind != GameKind.Bracket || game.spec.refine) return null
    return game.history.lastOrNull()?.winner?.let(session::card)
}

private const val FIRST_QUICK_COUNT = 16
