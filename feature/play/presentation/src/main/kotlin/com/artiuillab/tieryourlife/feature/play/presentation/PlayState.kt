package com.artiuillab.tieryourlife.feature.play.presentation

import androidx.compose.runtime.Immutable
import com.artiuillab.tieryourlife.feature.play.domain.BracketRound
import com.artiuillab.tieryourlife.feature.play.domain.GameKind
import com.artiuillab.tieryourlife.feature.play.domain.MIN_PLAY_CARDS
import com.artiuillab.tieryourlife.feature.play.domain.QUICK_FROM_CARDS
import com.artiuillab.tieryourlife.feature.play.domain.QUICK_MOST_TIERS
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

data class PlayState(
    val stage: PlayStage = PlayStage.Closed,
    /** Keys with a game put down, for the dot on the board's button. */
    val saved: Set<String> = emptySet(),
)

/** What Play has over the board. */
sealed interface PlayStage {
    data object Closed : PlayStage

    data class Picking(val picker: Picker) : PlayStage

    /** A duel; with [paused], ✕ stopped it and the sheet over it shows the tiers so far. */
    data class Dueling(val duel: DuelState, val paused: PausedState? = null) : PlayStage

    /** Quick sort's first part: one card at a time, and the tiers to put it in. */
    data class Sorting(val sort: SortState, val paused: PausedState? = null) : PlayStage

    /** The game is over and its result on the board: the window that says so. */
    data class Ready(val ready: ReadyState) : PlayStage
}

/** The tiers a game stopped part way would give, as "Paused" draws them; unsure cards dashed. */
@Immutable
data class PausedState(
    val tiers: List<ResultTier>,
    val canApply: Boolean,
    /** What Cards left will hold once this is put on the list, when only some tiers were chosen. */
    val left: Int = 0,
)

/** One card of quick sort: which it is, and the tiers it can go to with what each holds so far. */
@Immutable
data class SortState(
    val card: TierItem,
    val number: Int,
    val total: Int,
    val tiers: List<SortTier>,
    val canUndo: Boolean = false,
    val ahead: List<String> = emptyList(),
) {
    val progress: Float get() = if (total <= 0) 0f else ((number - 1).toFloat() / total).coerceIn(0f, 1f)
}

/** A tier's button in quick sort. */
@Immutable
data class SortTier(val group: CardGroup, val count: Int)

/** What a finished game put on the board, as the window at its end says it. */
@Immutable
data class ReadyState(
    /** Cards the game was over. */
    val cards: Int,
    /** Duels answered, skips not counted. */
    val duels: Int,
    /** The board as the result left it; its first tiers with cards are drawn. */
    val board: TierList,
    /** Someone else's list: the result went into Mine, and can be shown among the list's rankings. */
    val intoMine: Boolean,
    /** A bracket's winner, on its plate above the tiers. */
    val winner: TierItem? = null,
    /** Cards with too few duels to be sure of, drawn dashed. */
    val dashed: Set<Long> = emptySet(),
    /** King of the hill and Bracket: rough tiers, and Smart offered for every tier. */
    val rough: Boolean = false,
    val kind: GameKind = GameKind.Smart,
    /** After quick sort: the second tier, to put in order as the first was. */
    val playNext: CardGroup? = null,
    /** What Cards left holds now, when only some tiers were chosen. */
    val left: Int = 0,
    /** Closing the window asks for Play's review card, so the notifications card waits for another day. */
    val reviewNext: Boolean = false,
)

/** Games holds every game and Start; Cards and OnList choose what a game is played over, OnList card by card on the board itself. */
enum class PickerPage { Games, Cards, OnList }

@Immutable
data class CardOption(val item: TierItem, val tierId: Long)

/** The games in the order the picker lists them: the default first. */
val PlayGames = listOf(GameKind.Smart, GameKind.Swiss, GameKind.Hill, GameKind.Bracket)

/** One row of "Choose cards": the pool or a tier that has cards. */
@Immutable
data class CardGroup(
    val tierId: Long,
    val label: String,
    val caption: String?,
    val colorLight: String,
    val colorDark: String,
    val count: Int,
    val isPool: Boolean,
)

/** A game put down for this board, as the picker's first row says it. */
@Immutable
data class ResumeOffer(
    val kind: GameKind,
    val played: Int,
    val total: Int,
    val startedAt: Long,
    /** A hill or bracket whose cards changed: it can only start again. */
    val changed: Boolean = false,
    /** Whether enough of its cards are left to start it again. */
    val canStartAgain: Boolean = true,
    /** A tier it was played in is no longer on the board: the cards may all be there, the game's area is not. */
    val tierGone: Boolean = false,
    /** Cards that joined a Swiss game since it was put down. */
    val joined: Int = 0,
    val savedAt: Long = startedAt,
    /** How many cards the game is about: the new ones, when it places them. */
    val cards: Int = 0,
    /** The tiers its answers give so far, as "Paused" draws them; none when it cannot go on. */
    val tiers: List<ResultTier> = emptyList(),
    /** What Cards left would hold with [tiers] on the list, when only some tiers were chosen. */
    val left: Int = 0,
    /** Quick sort only: how far the sorting is, and the tier whose cards then meet. */
    val sorting: SortingOffer? = null,
    val bracket: BracketRound? = null,
    /** The tiers it was told to go into and its word on the rest, which a new game of its kind opens with; null for all of them. */
    val into: List<Long>? = null,
    val leaveRest: Boolean = false,
)

@Immutable
data class SortingOffer(val sorted: Int, val cards: Int, val top: String) {
    val over: Boolean get() = sorted >= cards
}

@Immutable
data class Picker(
    val title: String,
    val groups: List<CardGroup>,
    val chosen: Set<Long>,
    val kind: GameKind = GameKind.Smart,
    val page: PickerPage = PickerPage.Games,
    /** Opened on the cards because the board is too big to play whole: there is no game page behind it yet. */
    val cardsFirst: Boolean = false,
    val resume: ResumeOffer? = null,
    /** The game put down was just discarded here: its row offers "Undo" in its place. */
    val discarded: Boolean = false,
    val intoMine: Boolean = false,
    val cards: List<CardOption> = emptyList(),
    /** Null means all current candidates; a list freezes a sample/manual cohort and its order. */
    val selectedIds: List<Long>? = null,
    /** The cards picked so far on the list; nothing outside that page reads them. */
    val picked: Set<Long> = emptySet(),
    val placeInto: PlaceInto = PlaceInto(),
    /** A board of one tier can be placed into S–D instead; null once that is chosen. */
    val spread: PlaceInto? = null,
    /** The board is placed already: the games that keep it come first. */
    val placed: PlacedOffer? = null,
    /** A game was tapped here: quick sort no longer steps in for a big board. */
    val tapped: Boolean = false,
) {
    /** Quick sort has a button a tier, so it takes two to six. */
    private val offersQuick: Boolean get() = count >= QUICK_FROM_CARDS && into.size in 2..QUICK_MOST_TIERS

    /** Shown until a game is saved: that one comes first then. */
    val keeps: PlacedOffer? get() = placed.takeIf { resume == null && !discarded }

    /** Something stands above the new game: a saved one, or the games that keep the board. */
    val offersFirst: Boolean get() = resume != null || keeps != null

    /** Four games always (Danylo, 28.11): over a big board quick sort comes first and the bracket gives way. */
    val games: List<GameKind> get() = if (offersQuick) listOf(GameKind.Quick) + PlayGames.dropLast(1) else PlayGames

    /** The game Start starts: the one tapped or last played, where it is among [games]. */
    val game: GameKind get() = if (kind in games && (tapped || !offersQuick)) kind else games.first()

    val candidates: List<CardOption> get() = cards.filter { it.tierId in chosen }.distinctBy { it.item.id }
    val selectedCards: List<CardOption> get() {
        val available = candidates
        val explicit = selectedIds ?: return available
        val byId = cards.associateBy { it.item.id }
        return explicit.distinct().mapNotNull { byId[it] }
    }
    val count: Int get() = if (cards.isEmpty()) groups.filter { it.tierId in chosen }.sumOf { it.count } else selectedCards.size
    val total: Int get() = if (cards.isEmpty()) groups.sumOf { it.count } else cards.map { it.item.id }.distinct().size
    val everything: Boolean get() = groups.isNotEmpty() && groups.all { it.tierId in chosen } && selectedIds == null

    /** Every ranked tier with cards and nothing else: the area the pool stays out of. An empty tier in a saved scope does not count. */
    val rankedIds: Set<Long> get() = groups.filterNot { it.isPool }.map { it.tierId }.toSet()
    val rankedCount: Int get() = groups.filterNot { it.isPool }.sumOf { it.count }
    val ranked: Boolean get() = rankedIds.isNotEmpty() && chosen.filter { id -> groups.any { it.tierId == id } }.toSet() == rankedIds

    /** Ranked differs from Everything only when the board has a pool. */
    val offersRanked: Boolean get() = rankedIds.isNotEmpty() && groups.any { it.isPool }

    /** The one tier chosen, when it is one tier and not the pool: a game over it only orders it. */
    val singleTier: CardGroup?
        get() = chosen.singleOrNull()?.let { id -> groups.firstOrNull { it.tierId == id } }?.takeUnless { it.isPool }

    /**
     * The run of tiers the result goes into: the person's own, the saved
     * game's, the one tier being ordered, or all of them. A board whose cards all stand in one tier
     * is not ordered but spread, as on the website (design brief of 22.12).
     */
    val intoRange: IntRange get() {
        val tiers = placeInto.tiers
        val ordered = singleTier?.takeIf { groups.size > 1 }?.let { single -> tiers.indexOfFirst { it.tierId == single.tierId } }?.takeIf { it >= 0 }
        return placeInto.range ?: savedRange ?: ordered?.let { it..it } ?: tiers.indices
    }

    /** Where the game put down goes, for a new one of its kind over the whole board. */
    private val savedRange: IntRange? get() {
        val saved = resume?.takeIf { it.kind == kind && everything }?.into ?: return null
        val places = placeInto.tiers.indices.filter { placeInto.tiers[it].tierId in saved }
        return if (places.isEmpty()) null else places.first()..places.last()
    }
    val into: List<CardGroup> get() = placeInto.tiers.slice(intoRange)
    val intoAll: Boolean get() = intoRange == placeInto.tiers.indices

    /** A run that stops short of the lowest tier can leave what does not make it in Cards left; on by itself unless one tier's own cards are only put in order. */
    val canLeaveRest: Boolean get() = intoRange.last < placeInto.tiers.lastIndex
    val leaveRest: Boolean get() = canLeaveRest && (placeInto.leaves ?: savedRest ?: !intoItself)
    private val savedRest: Boolean? get() = if (placeInto.range == null && savedRange != null) resume?.leaveRest else null

    /** The one tier played is also the one filled. */
    private val intoItself: Boolean get() = singleTier?.let { single -> into.singleOrNull()?.tierId == single.tierId } == true

    /** One tier's cards put in order inside it. */
    val keepsTier: Boolean get() = singleTier?.let { !leaveRest && (placeInto.tiers.isEmpty() || intoItself) } == true

    /** Chosen cards that already stand in a tier: the game will move them. None when it only orders one tier of several. */
    val placedChosen: Int get() = when {
        keepsTier && placeInto.tiers.size != 1 -> 0
        cards.isEmpty() -> groups.filter { !it.isPool && it.tierId in chosen }.sumOf { it.count }
        else -> selectedCards.count { it.tierId in rankedIds }
    }

    /** The pool alone. */
    val poolOnly: Boolean get() = chosen.singleOrNull()?.let { id -> groups.firstOrNull { it.tierId == id } }?.isPool == true
    val canPlay: Boolean get() = count >= MIN_PLAY_CARDS
}

@Immutable
data class DuelState(
    val kind: GameKind,
    val first: TierItem,
    val second: TierItem,
    /** This duel's number and how many there will be; while refining, of the close calls alone. */
    val number: Int,
    val total: Int,
    /** Swiss only: the round this duel is in, and how many there are at most. */
    val round: Int = 0,
    val rounds: Int = 0,
    val refining: Boolean = false,
    /** After quick sort: the first tier, whose cards these are. */
    val inside: String? = null,
    /** How many cards the game is about: the new ones, when it places them. */
    val cards: Int = 0,
    val canUndo: Boolean = false,
    /** The next duels' pictures, to fetch while this one is answered. */
    val ahead: List<String> = emptyList(),
) {
    val progress: Float get() = if (total <= 0) 0f else ((number - 1).toFloat() / total).coerceIn(0f, 1f)

    /** The count's last duel: "Last duel", or a bracket's "Final". */
    val last: Boolean get() = !refining && total > 0 && number >= total

    /** Only the first few duels say what Skip is for; after that it is known. */
    val explainsSkip: Boolean get() = !refining && number <= SKIP_EXPLAINED_DUELS
}

private const val SKIP_EXPLAINED_DUELS = 3

@Immutable
data class ResultState(
    val kind: GameKind,
    /** Duels answered: a skip is no evidence and is not counted. */
    val duels: Int,
    val tiers: List<ResultTier>,
    val dashed: Int,
    val thin: Boolean,
    /** Close calls Refine would add; 0 once it has been used or when there are none. */
    val refineDuels: Int,
    val intoMine: Boolean,
    val unplayedCount: Int = 0,
    val unplayedPolicy: UnplayedPolicy = UnplayedPolicy.Keep,
    /** A bracket's winner. */
    val winner: TierItem? = null,
    /** Quick sort: cards given a tier. */
    val sorted: Int = 0,
    /** The games that keep the board: how many cards they moved; null in the others, which place every card. */
    val moved: Int? = null,
) {
    val canRefine: Boolean get() = refineDuels > 0

    /** The cards of each tier, as the board takes them. */
    val placement: Map<Long, List<Long>> get() = tiers.associate { tier -> tier.tierId to tier.cards.map { it.item.id } }

    /** Every duel skipped is no evidence at all: applying would only pile the cards into the first tier. */
    val canApply: Boolean get() = duels > 0 || sorted > 0

    /** Whether putting it on the board would move a card: edges that held move none. */
    val moves: Boolean get() = canApply && moved != 0
}

enum class UnplayedPolicy { Keep, Pool }

@Immutable
data class ResultTier(
    val tierId: Long,
    val label: String,
    val colorLight: String,
    val colorDark: String,
    val cards: List<ResultCard>,
    /** The band's name under its letter, as the board shows it. */
    val caption: String? = null,
    /** Cards left, where the cards go that did not make the last tier chosen. */
    val isPool: Boolean = false,
)

@Immutable
data class ResultCard(val item: TierItem, val dashed: Boolean)

sealed interface PlayEvent {
    data object Closed : PlayEvent

    /** The board an applied result, or its undo, left: the screen beneath takes it. */
    data class Arranged(val board: TierList, val undone: Boolean = false) : PlayEvent

    data class Said(val notice: PlayNotice) : PlayEvent

    /** The game "Game saved" spoke of is played on, replaced or gone: its Discard has nothing left to mean. */
    data object SavedGameTaken : PlayEvent
}

/** What Play says on the board once it has stepped aside, each with the one thing that can be done about it. */
sealed interface PlayNotice {
    /** With Discard. */
    data class GameSaved(val played: Int, val total: Int) : PlayNotice

    /** With Undo. */
    data class BoardArranged(val duels: Int) : PlayNotice

    /** With Undo. */
    data object SavedGameDiscarded : PlayNotice

    /** The board as before the game; with Redo, unless the game's own tiers went too. */
    data class GameUndone(val duels: Int, val canRedo: Boolean = true) : PlayNotice

    /** Every duel skipped: nothing moved. */
    data object NothingAnswered : PlayNotice

    /** Quick sort with every card skipped. */
    data object NothingSorted : PlayNotice

    data object Failed : PlayNotice

    /** Neither the file nor the board took the game. */
    data object NotSaved : PlayNotice

    /** The list was published again while it was played, and the game went. */
    data object ListUpdated : PlayNotice
}
