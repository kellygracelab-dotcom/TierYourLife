package com.artiuillab.tieryourlife.feature.play.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.core.settings.ReviewMoments
import com.artiuillab.tieryourlife.core.usage.GameMode
import com.artiuillab.tieryourlife.core.usage.Usage
import com.artiuillab.tieryourlife.core.usage.UsageFeature
import com.artiuillab.tieryourlife.core.usage.UsageStep
import com.artiuillab.tieryourlife.core.usage.listFinished
import com.artiuillab.tieryourlife.feature.play.domain.GameKind
import com.artiuillab.tieryourlife.feature.play.domain.GameSpec
import com.artiuillab.tieryourlife.feature.play.domain.MIN_PLAY_CARDS
import com.artiuillab.tieryourlife.feature.play.domain.Outcome
import com.artiuillab.tieryourlife.feature.play.domain.Resumption
import com.artiuillab.tieryourlife.feature.play.domain.SavedGame
import com.artiuillab.tieryourlife.feature.play.domain.SavedGames
import com.artiuillab.tieryourlife.feature.play.domain.nextPair
import com.artiuillab.tieryourlife.feature.play.domain.progress
import com.artiuillab.tieryourlife.feature.play.domain.resumeOn
import com.artiuillab.tieryourlife.feature.push.domain.PushAsks
import com.artiuillab.tieryourlife.feature.tier.board.play.PlayRequest
import com.artiuillab.tieryourlife.feature.tier.domain.lists.allPlaced
import com.artiuillab.tieryourlife.feature.tier.domain.lists.cardCount
import com.artiuillab.tieryourlife.feature.tier.domain.lists.itemLayout
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BoardSync
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import kotlin.random.Random

/**
 * Play over one screen's board: the picker, the game, its result put on the
 * board, and the game put down between sittings. Scoped to the screen beneath, so it lives
 * exactly as long as the board it plays.
 */
@HiltViewModel
class PlayViewModel @Inject constructor(
    private val games: SavedGames,
    private val boards: TierRepository,
    private val boardSync: BoardSync,
    private val reviewMoments: ReviewMoments,
    private val usage: Usage,
    private val pushAsks: PushAsks,
) : ViewModel() {

    private val _state = MutableStateFlow(PlayState())
    val state: StateFlow<PlayState> = _state.asStateFlow()

    private val _events = Channel<PlayEvent>(Channel.BUFFERED)
    val events: Flow<PlayEvent> = _events.receiveAsFlow()

    /** Read once per game, so a test can stop the clock and fix the shuffle. */
    internal var clock: () -> Long = System::currentTimeMillis
    internal var seeds: () -> Int = { Random.nextInt() }

    private var request: PlayRequest? = null

    /** The game put down for [request]'s board, as last read. */
    private var stored: SavedGame? = null
    private var lastKind: GameKind? = null
    private var session: Session? = null

    /** What the last notice's action would act on. */
    private var quitted: Session? = null
    private var discarded: Session? = null
    private var arranged: Arrangement? = null

    /** A game being let go from the picker: "Undo" waits for it, and nothing re-reads it meanwhile. */
    private var letting: Job? = null

    private val shelf = GameShelf(games, boards) { clock() }

    /** A game's result on the board: one step, undone and redone as a whole while it stands. */
    private data class Arrangement(val before: TierList, val after: TierList, val own: Boolean, val duels: Int, val undone: Boolean = false)

    private var turning: Job? = null

    val picker = PickerControls()
    val selection = SelectionControls()
    val duel = DuelControls()
    val notices = NoticeControls()
    val ready = ReadyControls()

    private var stage: PlayStage
        get() = _state.value.stage
        set(value) = _state.update { it.copy(stage = value) }

    /**
     * The board on screen now; the screen hands it in each time it changes, and
     * what the picker opens with is read then, so it rises as it will stay.
     */
    fun offer(request: PlayRequest) {
        val before = this.request
        this.request = request
        val news = before?.key != request.key || before.board.play != request.board.play
        if (news && session == null) {
            viewModelScope.launch {
                if (lastKind == null) {
                    val remembered = games.lastKind()
                    if (lastKind == null) lastKind = remembered
                }
                reread(request)
            }
        }
    }

    /** Reads whether a game of [key] is put down, for the dot on the button. */
    fun watch(key: String) {
        viewModelScope.launch {
            val current = request
            if (current?.key == key) taken(current) else markSaved(key, shelf.peek(key) != null)
        }
    }

    fun open() {
        val request = request ?: return
        if (stage != PlayStage.Closed) return
        val groups = groupsOf(request.board)
        val shownKind = lastKind ?: GameKind.Smart
        stage = PlayStage.Picking(
            Picker(
                title = request.board.title,
                groups = groups,
                chosen = groups.map { it.tierId }.toSet(),
                cards = cardsOf(request.board),
                kind = shownKind,
                resume = stored?.let { offerFor(it, request.board) },
                intoMine = request.intoMine,
            ),
        )
        viewModelScope.launch {
            offerResume(request, shownKind)
            // A game saved on the website since the board was opened reaches the picker as it stands open.
            if (!request.intoMine && runSuspendCatching { boardSync.sync() }.isSuccess) reread(request)
        }
    }

    inner class PickerControls {
        fun choose(kind: GameKind) = updatePicker { it.copy(kind = kind) }

        /** Back on the games page, the cards are no longer what the sheet opened on. */
        fun show(page: PickerPage) = updatePicker { it.copy(page = page, cardsFirst = it.cardsFirst && page != PickerPage.Games) }

        fun toggle(tierId: Long) = updatePicker {
            it.copy(chosen = if (tierId in it.chosen) it.chosen - tierId else it.chosen + tierId, selectedIds = null)
        }

        fun toggleEverything() = updatePicker {
            it.copy(chosen = if (it.everything) emptySet() else it.groups.map { group -> group.tierId }.toSet(), selectedIds = null)
        }

        fun toggleRanked() = updatePicker { it.copy(chosen = if (it.ranked) emptySet() else it.rankedIds, selectedIds = null) }

        /** A game discarded here and not brought back is offered once more on the board, beyond the sheet. */
        fun dismiss() {
            val picker = (stage as? PlayStage.Picking)?.picker ?: return
            close()
            if (picker.discarded && discarded != null) viewModelScope.launch { say(PlayNotice.SavedGameDiscarded) }
        }

        fun start() {
            val picker = (stage as? PlayStage.Picking)?.picker ?: return
            val request = request ?: return
            if (!picker.canPlay) return
            val allGroups = picker.groups.all { it.tierId in picker.chosen }
            val scope = if (allGroups && !picker.keepsTier) null else picker.groups.map { it.tierId }.filter { it in picker.chosen }
            begin(request, picker.kind, scope, picker.keepsTier, picker.selectedCards.map { it.item.id })
        }

        fun resume() {
            val request = request ?: return
            val saved = stored ?: return
            val ready = saved.resumeOn(request.board.cardsIn(null).map { it.id }, request.board.tierRowIds()) as? Resumption.Ready ?: return
            val next = Session(request.key, request.board, ready.game, own = !request.intoMine)
            // Nothing answered is left: what is put down stays as it is until something is.
            if (ready.game == saved || ready.game.history.isEmpty()) show(next) else record(next)
        }

        /** A hill or bracket whose cards changed: the same game over the cards there are now. */
        fun startAgain() {
            val request = request ?: return
            val saved = stored ?: return
            if (!offerFor(saved, request.board).canStartAgain) return
            begin(request, saved.spec.kind, saved.scope, saved.keepTier, saved.ids)
        }
    }

    inner class SelectionControls {
        fun sample(count: Int) = updatePicker { picker ->
            val ids = picker.candidates.map { it.item.id }
            if (count !in quickCounts(ids.size)) picker else picker.copy(selectedIds = ids.shuffled().take(count))
        }

        /** To the list itself: a sample or an earlier pick comes along, whole tiers do not. */
        fun pickOnList() = updatePicker { it.copy(page = PickerPage.OnList, picked = it.selectedIds.orEmpty().toSet()) }

        fun leaveList() = updatePicker { it.copy(page = PickerPage.Cards, picked = emptySet()) }

        fun toggleCard(id: Long) = updatePicker { it.toggled(setOf(id)) }

        fun toggleTier(tierId: Long) = updatePicker { picker ->
            picker.toggled(picker.cards.filter { it.tierId == tierId }.map { it.item.id }.toSet())
        }

        fun toggleAll() = updatePicker { picker -> picker.toggled(picker.cards.map { it.item.id }.toSet()) }

        /** The picked cards become the game's, in the board's order; every card of their tiers is the same as choosing the tiers. */
        fun usePicked() = updatePicker { picker ->
            val cards = picker.cards.filter { it.item.id in picker.picked }
            val chosen = picker.copy(chosen = cards.map { it.tierId }.toSet(), page = PickerPage.Games, cardsFirst = false, picked = emptySet())
            chosen.copy(selectedIds = cards.map { it.item.id }.takeIf { it.size < chosen.candidates.size })
        }

        /** All of [ids] let go when all are picked, else all picked. */
        private fun Picker.toggled(ids: Set<Long>) = copy(picked = if (picked.containsAll(ids)) picked - ids else picked + ids)
    }

    inner class DuelControls {
        fun pick(first: Boolean) = answer { a, b -> if (first) a else b }

        fun skip() = answer { _, _ -> null }

        fun undo() {
            val current = session ?: return
            if (current.game.history.isEmpty()) return
            record(current.withHistory(current.game.history.dropLast(1)))
        }

        /**
         * ✕: "Paused", with the tiers the answers so far give, to put them on
         * the list, play on or come back later. Before the first answer there
         * is nothing to show, and it closes as Back does.
         */
        fun stop() {
            val current = session ?: return
            val dueling = stage as? PlayStage.Dueling ?: return
            if (current.game.history.none { it.winner != null }) return quit()
            val result = resultOf(current, request?.intoMine == true, partial = true)
            stage = dueling.copy(paused = PausedState(result.tiers, result.dashed, result.canApply))
        }

        /** Keep playing, or the sheet let go: the duel as it was. */
        fun keepPlaying() {
            val dueling = stage as? PlayStage.Dueling ?: return
            stage = dueling.copy(paused = null)
        }

        /**
         * Put on my list: the tiers so far onto the board, one step Undo takes
         * back, and the game kept where it stopped, to sharpen later.
         */
        fun putOnList() {
            val current = session ?: return
            val request = request ?: return
            val shown = resultOf(current, request.intoMine, partial = true)
            if (!shown.canApply) return
            session = null
            close()
            viewModelScope.launch {
                if (outdated(current)) return@launch
                val placement = shown.tiers.associate { tier -> tier.tierId to tier.cards.map { it.item.id } }
                val into = request.applyTo
                val area = current.game.scope
                val after = if (into != null) {
                    intoMine(into, placement, shown.unplayedPolicy, area, shown.duels)
                } else {
                    ontoBoard(request.board, placement, shown.unplayedPolicy, area, shown.duels)
                }
                if (persist(current) == Shelved.Kept) stored = current.game
                if (after == null) return@launch
                _events.send(PlayEvent.Arranged(after))
                if (current.own) say(PlayNotice.BoardArranged(shown.duels))
            }
        }

        /** Continue later, Back or the system's back: no question asked, the game is kept and the board says so. */
        fun quit() {
            val current = session ?: return
            session = null
            close()
            viewModelScope.launch {
                if (outdated(current)) return@launch
                when (persist(current)) {
                    Shelved.Kept -> {
                        stored = current.game
                        quitted = current
                        val played = progress(current.game.spec, current.game.history).played
                        if (current.own) say(PlayNotice.GameSaved(played, totalOf(current.game)))
                    }
                    Shelved.Lost -> say(PlayNotice.NotSaved)
                    Shelved.NothingToKeep -> Unit
                }
            }
        }

        private fun answer(winner: (Int, Int) -> Int?) {
            val current = session ?: return
            val (first, second) = nextPair(current.game.spec, current.game.history) ?: return
            record(current.withHistory(current.game.history + Outcome(first, second, winner(first, second))))
        }
    }

    inner class ReadyControls {
        /** See my list, Back or a tap beside it: the result stays, and one's own board offers Undo where it always has. */
        fun dismiss() {
            val shown = (stage as? PlayStage.Ready)?.ready ?: return
            close()
            if (!shown.intoMine) viewModelScope.launch { say(PlayNotice.BoardArranged(shown.duels)) }
            // Back on the board after "Your ranking is ready": the moment for Play's review card.
            if (shown.board.allPlaced()) {
                reviewMoments.listFinished(shown.board.cardCount())
                usage.listFinished(shown.board.cardCount())
            }
        }

        /** Play again: the picker over the board as the game left it. */
        fun again() {
            if (stage !is PlayStage.Ready) return
            stage = PlayStage.Closed
            open()
        }
    }

    inner class NoticeControls {
        /** From "Game saved": the game is not wanted after all. */
        fun discardSaved() {
            val gone = quitted ?: return
            quitted = null
            viewModelScope.launch { forget(gone) }
        }

        /**
         * A game nothing can pick up again, let go here as on the website. The
         * sheet stands over the board's notices, so its row says so and offers
         * "Undo" itself.
         */
        fun discardStored() {
            val request = request ?: return
            val saved = stored ?: return
            stored = null
            updatePicker { it.copy(resume = null, discarded = true) }
            val gone = Session(request.key, request.board, saved, own = !request.intoMine)
            discarded = gone
            letting = viewModelScope.launch { forget(gone) }
        }

        /** The game that was discarded comes back; one started in its place gives way to it. */
        fun undoDiscard() {
            val back = discarded ?: return
            discarded = null
            val current = session
            val request = request
            if (current != null && current.key == back.key && request != null) {
                val ready = back.game.resumeOn(request.board.cardsIn(null).map { it.id }, request.board.tierRowIds()) as? Resumption.Ready
                if (ready != null) {
                    record(back.copy(board = request.board, game = ready.game))
                    return
                }
            }
            viewModelScope.launch {
                letting?.join()
                persist(back)
                if (request?.key == back.key) {
                    stored = back.game
                    updatePicker { it.copy(resume = offerFor(back.game, request.board), discarded = false) }
                }
            }
        }

        /** The board as it was before the game; Redo puts the game's result back. */
        fun undoArrange() = turn(undone = true)

        fun redoArrange() = turn(undone = false)

        private fun turn(undone: Boolean) {
            val step = arranged ?: return
            if (turning?.isActive == true || step.undone == undone) return
            val target = if (undone) step.before else step.after
            val expected = if (undone) step.after else step.before
            turning = viewModelScope.launch {
                val done = if (step.own) restore(expected, target) else target
                if (done == null) {
                    say(PlayNotice.Failed)
                    return@launch
                }
                if (arranged === step) arranged = step.copy(undone = undone)
                _events.send(PlayEvent.Arranged(done, undone))
                if (step.own) say(if (undone) PlayNotice.GameUndone(step.duels) else PlayNotice.BoardArranged(step.duels))
            }
        }
    }

    private fun begin(request: PlayRequest, kind: GameKind, scope: List<Long>?, keepTier: Boolean, ids: List<Long>) {
        val available = request.board.cardsIn(null).associateBy { it.id }
        val cards = ids.distinct().mapNotNull { available[it] }
        if (cards.size < MIN_PLAY_CARDS) return
        val spec = GameSpec(kind, cards.size, seeds(), tiers = smartTiers(kind, request.board, keepTier, cards.size))
        val game = SavedGame(
            spec = spec,
            ids = cards.map { it.id },
            history = emptyList(),
            round = progress(spec, emptyList()).round,
            startedAt = clock(),
            scope = scope,
            keepTier = keepTier,
        )
        val replaced = stored
        stored = null
        arranged = null
        lastKind = kind
        show(Session(request.key, request.board, game, own = !request.intoMine))
        usage.count(UsageFeature.game(kind.mode, done = false))
        viewModelScope.launch {
            games.rememberKind(kind)
            if (replaced != null) {
                val gone = Session(request.key, request.board, replaced, own = !request.intoMine)
                forget(gone)
                discarded = gone
                say(PlayNotice.SavedGameDiscarded)
            }
        }
    }

    private fun intoMine(mine: TierList, placement: Map<Long, List<Long>>, unplayed: UnplayedPolicy, area: List<Long>?, duels: Int): TierList {
        val after = mine.arrangedBy(placement, unplayed, area)
        arranged = Arrangement(mine, after, own = false, duels)
        return after
    }

    /**
     * One compare-and-apply transaction on the current board. A concurrent edit
     * or a failed commit leaves that board intact and the result available to retry.
     */
    private suspend fun ontoBoard(board: TierList, placement: Map<Long, List<Long>>, unplayed: UnplayedPolicy, area: List<Long>?, duels: Int): TierList? {
        val before = runSuspendCatching { boards.getTierListById(board.id) }.getOrNull()
        val done = before?.let {
            runSuspendCatching {
                val after = before.arrangedBy(placement, unplayed, area)
                if (!boards.arrangeBoard(before.id, before.itemLayout(), after.itemLayout())) return@runSuspendCatching null
                after
            }.onFailure { Timber.w(it, "Arranging a board from a game failed") }.getOrNull()
        }
        if (before != null && done != null) {
            arranged = Arrangement(before, done, own = true, duels)
            return done
        }
        val back = runSuspendCatching { boards.getTierListById(board.id) }.getOrNull() ?: board
        say(PlayNotice.Failed)
        _events.send(PlayEvent.Arranged(back))
        return null
    }

    /** Undo only the arrangement still on screen: later edits and sync must not be overwritten. */
    private suspend fun restore(expected: TierList, before: TierList): TierList? = runSuspendCatching {
        val now = boards.getTierListById(before.id) ?: return null
        if (now.uid != expected.uid || now.itemLayout() != expected.itemLayout()) return null
        val target = now.restoredTo(before)
        if (boards.arrangeBoard(now.id, now.itemLayout(), target.itemLayout())) target else null
    }.onFailure { Timber.w(it, "Putting the board back failed") }.getOrNull()

    private fun show(next: Session) {
        session = next
        val duel = stageOf(next)
        if (duel != null) stage = duel else finish(next, resultOf(next, request?.intoMine == true))
    }

    private fun record(next: Session) {
        show(next)
        if (session == next) viewModelScope.launch { persist(next) }
    }

    /**
     * The last answer puts the result on the board, one step that Undo takes
     * back and Redo puts again, and a window says what it came to. A game of
     * skips alone is no evidence and moves nothing.
     */
    private fun finish(current: Session, shown: ResultState) {
        val request = request ?: return
        session = null
        // The duels go at once; the window takes their place once the result is on the board.
        stage = PlayStage.Closed
        viewModelScope.launch {
            val ready = settle(current, shown, request)
            when {
                ready != null -> {
                    // Counted before the window comes up: its card may ask from this very result.
                    pushAsks.listFinished()
                    stage = PlayStage.Ready(ready)
                    usage.count(UsageFeature.game(current.game.spec.kind.mode, done = true))
                    usage.step(UsageStep.FirstGame)
                }
                // Unless the picker was opened again meanwhile, to apply it once more.
                stage == PlayStage.Closed -> close()
            }
        }
    }

    /** The result put where it goes: what the window says, or null when nothing was put. */
    private suspend fun settle(current: Session, shown: ResultState, request: PlayRequest): ReadyState? {
        if (outdated(current)) return null
        if (!shown.canApply) {
            forget(current)
            say(PlayNotice.NothingAnswered)
            return null
        }
        val placement = shown.tiers.associate { tier -> tier.tierId to tier.cards.map { it.item.id } }
        val into = request.applyTo
        val area = current.game.scope
        val after = if (into != null) {
            intoMine(into, placement, shown.unplayedPolicy, area, shown.duels)
        } else {
            ontoBoard(request.board, placement, shown.unplayedPolicy, area, shown.duels)
        }
        if (after == null) {
            // Kept, finished: Resume puts the result on the board again.
            if (persist(current) == Shelved.Kept) stored = current.game
            return null
        }
        forget(current)
        _events.send(PlayEvent.Arranged(after))
        return ReadyState(
            cards = current.game.ids.size,
            duels = shown.duels,
            board = after,
            intoMine = into != null,
            winner = shown.winner,
            dashed = shown.tiers.flatMap { tier -> tier.cards.filter { it.dashed }.map { it.item.id } }.toSet(),
            rough = shown.kind == GameKind.Hill || shown.kind == GameKind.Bracket,
        )
    }

    private suspend fun persist(current: Session): Shelved =
        shelf.put(current).also { shelved -> markSaved(current.key, shelved == Shelved.Kept) }

    /**
     * Someone else's list published again while [ended] was played: its
     * answers are about the old version's cards, which the new one numbers
     * afresh, so it is neither kept nor applied. Returns whether that was so.
     */
    private suspend fun outdated(ended: Session): Boolean {
        val request = request ?: return false
        if (ended.key == request.key) return false
        forget(ended)
        if (ended.game.history.isNotEmpty()) say(PlayNotice.ListUpdated)
        stored = taken(request)
        return true
    }

    private suspend fun forget(gone: Session) {
        shelf.clear(gone)
        markSaved(gone.key, false)
        if (request?.key == gone.key) stored = null
    }

    /** The device's last game takes the picker's choice, unless somebody has already chosen while it was read. */
    private suspend fun offerResume(request: PlayRequest, shownKind: GameKind) {
        val remembered = games.lastKind()?.also { lastKind = it }
        val saved = taken(request)
        stored = saved
        updatePicker { picker ->
            picker.copy(
                resume = saved?.let { offerFor(it, request.board) },
                kind = if (remembered != null && picker.kind == shownKind) remembered else picker.kind,
            )
        }
    }

    /** The game put down for [request]'s board read afresh, and offered so by a picker that stands open. */
    private suspend fun reread(request: PlayRequest) {
        if (letting?.isActive == true) return
        val saved = taken(request)
        val current = this.request
        if (current?.key != request.key || session != null || letting?.isActive == true) return
        stored = saved
        updatePicker { picker ->
            if (picker.discarded && saved == null) picker else picker.copy(resume = saved?.let { offerFor(it, current.board) }, discarded = false)
        }
    }

    private suspend fun taken(request: PlayRequest): SavedGame? =
        shelf.take(request).also { game -> markSaved(request.key, game != null) }

    private fun markSaved(key: String, saved: Boolean) =
        _state.update { it.copy(saved = if (saved) it.saved + key else it.saved - key) }

    private fun updatePicker(change: (Picker) -> Picker) = _state.update { state ->
        val picking = state.stage as? PlayStage.Picking ?: return@update state
        state.copy(stage = PlayStage.Picking(change(picking.picker)))
    }

    private fun close() {
        stage = PlayStage.Closed
        viewModelScope.launch { _events.send(PlayEvent.Closed) }
    }

    private suspend fun say(notice: PlayNotice) = _events.send(PlayEvent.Said(notice))
}

private fun Session.withHistory(history: List<Outcome>) = copy(game = game.copy(history = history))

/**
 * The tiers a smart game cuts its cards into, fixed as it starts: the board's
 * ranked tiers (the pool is none), or every card its own place when one tier is
 * being ordered. Null in the other games, which do not need it.
 */
internal fun smartTiers(kind: GameKind, board: TierList, keepTier: Boolean, count: Int): Int? = when {
    kind != GameKind.Smart -> null
    keepTier -> count
    else -> board.tiers.count { !it.isPool }.coerceIn(1, maxOf(1, count))
}

/** As the picker names them: Swiss is Losers stay, Hill is King of the hill. */
internal val GameKind.mode: GameMode
    get() = when (this) {
        GameKind.Hill -> GameMode.King
        GameKind.Bracket -> GameMode.Bracket
        GameKind.Swiss -> GameMode.Losers
        GameKind.Smart -> GameMode.Smart
    }
