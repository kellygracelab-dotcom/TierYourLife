package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components

import com.artiuillab.tieryourlife.feature.community.domain.model.ListNotes
import com.artiuillab.tieryourlife.feature.community.domain.model.NotesToSend
import com.artiuillab.tieryourlife.feature.community.domain.model.mayShowNotes
import com.artiuillab.tieryourlife.feature.community.domain.model.writtenCards
import com.artiuillab.tieryourlife.feature.community.domain.repository.NotesChange
import com.artiuillab.tieryourlife.feature.community.domain.repository.NotesChangedElsewhere
import com.artiuillab.tieryourlife.feature.community.domain.repository.PublishedNotes
import com.artiuillab.tieryourlife.feature.tier.board.components.note.CardChange
import com.artiuillab.tieryourlife.feature.tier.board.components.note.ThoughtsAsk
import com.artiuillab.tieryourlife.feature.tier.board.components.note.ThoughtsCalls
import com.artiuillab.tieryourlife.feature.tier.board.components.note.ThoughtsState
import com.artiuillab.tieryourlife.feature.tier.board.components.note.ThoughtsTrouble
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Showing others the words on one board (Danylo, 02.01.2027). Nothing goes out that the person was not told about: an
 * Update carries the words already out, and new ones only after [gate] has asked. The choice is the server's to keep.
 */
internal class BoardThoughts(
    private val published: PublishedNotes,
    private val scope: CoroutineScope,
    /** The board, with the words as they are typed. */
    private val board: () -> TierList?,
    private val owner: () -> String?,
    /** The button Update, as if tapped. */
    private val update: () -> Unit,
    /** The question before an Update is gone unanswered: another device had chosen. */
    private val onChosenElsewhere: () -> Unit,
) : ThoughtsCalls {
    private val mutable = MutableStateFlow(ThoughtsState())
    val state: StateFlow<ThoughtsState> = mutable.asStateFlow()

    private var watched: Watched? = null
    private var watching: Job? = null
    private var reading: Job? = null
    private var asking: Job? = null

    /** Cards already answered about, until an Update is out: one tried again does not ask again. */
    private val agreed = HashSet<String>()
    private val kept = HashSet<String>()

    private data class Watched(val owner: String, val listId: String)

    /** The board was shown, or changed: follows the list it is out as, and says whether its words are behind. */
    fun seen() {
        val list = board()
        val listId = list?.takeIf { it.mayShowNotes }?.publishedId
        val who = owner()
        val now = if (listId != null && who != null) Watched(who, listId) else null
        if (now != watched) follow(now)
        if (reading == null) refresh()
        weigh()
    }

    private fun follow(now: Watched?) {
        listOf(watching, reading, asking).forEach { it?.cancel() }
        watched = now
        reading = null
        answeredFor()
        mutable.value = ThoughtsState()
        if (now == null) return
        watching = scope.launch {
            published.own(now.listId).collect { notes -> if (watched == now) take(notes) }
        }
    }

    private fun take(notes: ListNotes?) {
        mutable.update { it.copy(notes = notes) }
        weigh()
    }

    private fun weigh() {
        val list = board()
        mutable.update { it.copy(behind = list != null && watched?.listId == list.publishedId && it.notes?.behind(list) == true) }
    }

    /** Another device may have chosen. Asked with no words here too: a card's page says who will read them before the first. */
    fun refresh() {
        val now = watched ?: return
        if (reading?.isActive == true) return
        reading = scope.launch { published.read(now.listId) }
    }

    /** What goes with [list] as it is sent; [first]: the publish window's switch, null where there was none. */
    fun toSend(list: TierList, first: Boolean?): NotesToSend? {
        if (list.publishedId == null) return NotesToSend.first(list, first)
        val notes = mutable.value.notes.takeIf { watched?.listId == list.publishedId }
        return NotesToSend.update(list, notes, keep = kept, unasked = unasked(list, notes).mapTo(HashSet()) { it.uid })
    }

    private fun unasked(list: TierList, notes: ListNotes?): List<TierItem> =
        notes?.fresh(list).orEmpty().filter { it.uid !in agreed && it.uid !in kept }

    /** Before any Update: [go] at once, or the question, whose answer comes back here. */
    fun gate(go: () -> Unit) {
        if (asking?.isActive == true) return
        val now = watched ?: return go()
        val list = board()?.takeIf { it.publishedId == now.listId && it.writtenCards().isNotEmpty() } ?: return go()
        if (mutable.value.notes != null) return askOr(list, go)
        asking = scope.launch {
            // Never heard of its choice: asked for now, and with no answer the Update goes without a word about them.
            withTimeoutOrNull(ANSWER_WAIT_MS) { published.read(now.listId) }?.getOrNull()?.let(::take)
            board()?.let { askOr(it, go) }
        }
    }

    private fun askOr(list: TierList, go: () -> Unit) {
        val notes = mutable.value.notes
        val first = notes?.askFirst(list) == true
        val cards = if (first) list.writtenCards().filter { it.uid !in notes.hidden } else unasked(list, notes)
        if (cards.isEmpty()) go() else mutable.update { it.copy(ask = ThoughtsAsk(if (first) ThoughtsAsk.Kind.First else ThoughtsAsk.Kind.New, cards)) }
    }

    override fun showOthers(card: TierItem) {
        val notes = mutable.value.notes ?: return
        val cards = board()?.writtenCards().orEmpty().filter { it.uid == card.uid || it.uid !in notes.hidden }
        from = card.uid
        mutable.update { it.copy(ask = ThoughtsAsk(ThoughtsAsk.Kind.FromCard, cards), card = null) }
    }

    /** The card «Show to others» was tapped on. */
    private var from: String? = null

    override fun answer(show: Boolean) {
        val ask = mutable.value.ask?.takeIf { !it.busy } ?: return
        val cards = ask.cards.map { it.uid }
        val tapped = from.takeIf { ask.kind == ThoughtsAsk.Kind.FromCard }
        when {
            ask.kind == ThoughtsAsk.Kind.New -> answered(cards, show)
            ask.kind == ThoughtsAsk.Kind.FromCard && !show -> closeAsk()
            else -> {
                mutable.update { it.copy(ask = ask.copy(busy = true, failed = false)) }
                change(if (show) NotesChange.Show(tapped?.takeIf { it in mutable.value.notes?.hidden.orEmpty() }) else NotesChange.Stop) { failure ->
                    when (failure) {
                        null -> answered(cards, show)
                        is NotesChangedElsewhere -> chosenElsewhere(tapped)
                        else -> mutable.update { it.copy(ask = it.ask?.copy(busy = false, failed = true)) }
                    }
                }
            }
        }
    }

    /** Said where the question was asked from: on the card's page, or over the board. */
    private fun chosenElsewhere(tapped: String?) {
        val card = tapped?.let { CardChange(it, hiding = false, trouble = ThoughtsTrouble.ChangedElsewhere) }
        mutable.update { it.copy(ask = null, card = card ?: it.card) }
        if (card == null) onChosenElsewhere()
    }

    private fun answered(cards: List<String>, show: Boolean) {
        (if (show) agreed else kept) += cards
        mutable.update { it.copy(ask = null, trouble = null) }
        update()
    }

    override fun closeAsk() = mutable.update { if (it.ask?.busy == true) it else it.copy(ask = null) }

    /** An Update is out with what was answered, or the answers no longer stand. */
    fun answeredFor() {
        agreed.clear()
        kept.clear()
    }

    override fun turn(on: Boolean) {
        if (mutable.value.turning != null) return
        mutable.update { it.copy(turning = on, trouble = null) }
        change(if (on) NotesChange.Show() else NotesChange.Stop) { failure ->
            if (failure == null && !on) answeredFor()
            val trouble = failure?.let { troubleOf(it, orElse = if (on) ThoughtsTrouble.NotSaved else ThoughtsTrouble.StillShown) }
            mutable.update { it.copy(turning = null, trouble = trouble) }
        }
    }

    override fun hide(card: TierItem) = turnCard(CardChange(card.uid, hiding = true), NotesChange.Hide(card.uid))

    override fun showAgain(card: TierItem) = turnCard(CardChange(card.uid, hiding = false), NotesChange.Unhide(card.uid))

    private fun turnCard(now: CardChange, change: NotesChange) {
        if (mutable.value.card?.trouble == null && mutable.value.card != null) return
        mutable.update { it.copy(card = now) }
        change(change) { failure ->
            if (failure == null) {
                agreed -= now.card
                kept -= now.card
            }
            mutable.update { it.copy(card = failure?.let { why -> now.copy(trouble = troubleOf(why, ThoughtsTrouble.NotSaved)) }) }
        }
    }

    private fun change(change: NotesChange, then: (Throwable?) -> Unit) {
        val now = watched ?: return
        scope.launch {
            val result = published.change(now.listId, change)
            if (watched != now) return@launch
            result.getOrNull()?.let(::take)
            then(result.exceptionOrNull())
        }
    }

    private fun troubleOf(failure: Throwable, orElse: ThoughtsTrouble) =
        if (failure is NotesChangedElsewhere) ThoughtsTrouble.ChangedElsewhere else orElse

    private companion object {
        const val ANSWER_WAIT_MS = 4_000L
    }
}
