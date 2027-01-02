package com.artiuillab.tieryourlife.feature.community.domain.model

import com.artiuillab.tieryourlife.feature.tier.domain.model.CardNote
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/**
 * What the server keeps about the words on the cards of one published list, as it tells its author: whether they are
 * shown, which cards are hidden, and the words others read. Cards go by their uid on the board. The words never print.
 */
data class ListNotes(
    val version: Long = 0,
    /** Null until the author has chosen. */
    val show: Boolean? = null,
    val hidden: Set<String> = emptySet(),
    /** What everybody reads now. */
    val out: Map<String, String> = emptyMap(),
    /** The words of an Update still waiting for staff. */
    val waiting: Map<String, String>? = null,
) {
    /** What the last Update sent, let out or not. */
    private val sent: Map<String, String> get() = waiting ?: out

    /** Every card of [list] whose words go out with an Update while they are shown. */
    fun toSend(list: TierList): List<TierItem> =
        if (show == true && list.mayShowNotes) list.writtenCards().filter { it.uid !in hidden } else emptyList()

    /** Words nobody was sent yet: asked about before they go. */
    fun fresh(list: TierList): List<TierItem> = toSend(list).filter { it.uid !in sent }

    /** Whether the words alone give an Update something to send: new, changed or erased ones. */
    fun behind(list: TierList): Boolean {
        if (show != true || !list.mayShowNotes) return false
        val now = toSend(list).associate { it.uid to it.words }
        return now != sent.filterKeys { it !in hidden }.mapValues { CardNote.clean(it.value) }
    }

    /** Before the first answer: words on a published list, and never asked whether to show them. */
    fun askFirst(list: TierList): Boolean = show == null && list.mayShowNotes && list.writtenCards().isNotEmpty()

    fun readersOf(item: TierItem): NoteReaders {
        val words = item.words
        val now = out[item.uid]?.let(CardNote::clean)
        val checked = waiting?.get(item.uid)?.let(CardNote::clean)
        return when {
            show != true -> NoteReaders.OnlyYou
            item.uid in hidden -> NoteReaders.Hidden
            words.isEmpty() -> if (now != null) NoteReaders.Erased else NoteReaders.AfterUpdate
            now == words -> NoteReaders.Everyone
            checked == words -> if (now != null) NoteReaders.OlderUntilChecked else NoteReaders.AfterCheck
            else -> if (now != null) NoteReaders.Older else NoteReaders.AfterUpdate
        }
    }

    /** For the line under the switch. */
    fun counts(list: TierList): NoteCounts {
        val cards = list.writtenCards()
        val open = cards.filter { it.uid !in hidden }
        return NoteCounts(
            written = cards.size,
            seen = out.keys.count { it !in hidden },
            next = open.count { it.uid !in sent },
            checked = waiting.orEmpty().count { (card, words) -> card !in hidden && out[card] != words },
            hidden = cards.size - open.size,
        )
    }

    /** The choice as the server now has it: what is hidden, and everything once it is off, is gone for others at once. */
    fun withChoice(version: Long, show: Boolean?, hidden: Set<String>): ListNotes {
        fun Map<String, String>.left() = if (show == true) filterKeys { it !in hidden } else emptyMap()
        return ListNotes(version, show, hidden, out.left(), waiting?.left())
    }

    /** After an answered publish; what others read stays as it was while an Update waits for staff. */
    fun after(sent: NotesSent): ListNotes {
        val chosen = withChoice(sent.version, sent.show, sent.hidden)
        return if (sent.underReview) chosen.copy(waiting = sent.words) else chosen.copy(out = sent.words, waiting = null)
    }

    override fun toString(): String = "ListNotes(version=$version, show=$show)"
}

/** Who reads the words on a card, as its own page says. */
enum class NoteReaders {
    OnlyYou,
    Everyone,
    AfterUpdate,

    /** Others read the words as they were before the last change. */
    Older,

    /** Others still read words taken off the card. */
    Erased,
    AfterCheck,
    OlderUntilChecked,
    Hidden,
}

data class NoteCounts(val written: Int, val seen: Int, val next: Int, val checked: Int, val hidden: Int)

/** Somebody else's list goes out as a ranking, and a ranking shows no words; one out under an id of its own is the author's. */
val TierList.mayShowNotes: Boolean get() = rankingOf == null && (takenFrom == null || publishedId != null)

val TierItem.words: String get() = note?.text?.let(CardNote::clean).orEmpty()

fun TierList.writtenCards(): List<TierItem> = tiers.flatMap { it.items }.filter { it.words.isNotEmpty() }
