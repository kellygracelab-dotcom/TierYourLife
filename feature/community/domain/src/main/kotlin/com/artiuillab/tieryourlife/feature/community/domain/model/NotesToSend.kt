package com.artiuillab.tieryourlife.feature.community.domain.model

import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import java.security.MessageDigest

/**
 * The words one publish or Update carries: all that others are to read once it is out, by the card's uid. With none of
 * this a request says nothing about words, and the server adds none.
 */
data class NotesToSend(
    val cards: Map<String, String>,
    /** Kept to oneself when asked: hidden together with the Update. */
    val hide: Set<String> = emptySet(),
    /** The switch of the publish window; an Update never carries one. */
    val show: Boolean? = null,
) {
    /** Tells these words from any others without holding them, for a publish finished by a later process. */
    val seal: String
        get() {
            val digest = MessageDigest.getInstance("SHA-256")
            cards.toSortedMap().forEach { (card, words) -> digest.update("$card\u0000$words\u0000".toByteArray()) }
            digest.update("$show".toByteArray())
            return digest.digest().joinToString("") { "%02x".format(it) }
        }

    override fun toString(): String = "NotesToSend(${cards.size} cards, show=$show)"

    companion object {
        /** A first publish: [show] is the switch as it stood, null when there was nothing to switch. */
        fun first(list: TierList, show: Boolean?): NotesToSend? {
            val written = list.writtenCards()
            if (show == null || written.isEmpty() || !list.mayShowNotes) return null
            return NotesToSend(if (show) written.asWritten() else emptyMap(), show = show)
        }

        /**
         * An Update, as [notes] stand. Of the words nobody was sent yet, those on the cards in [keep] are hidden with it,
         * and those on [unasked] ones are left out: their author was not told that they go.
         */
        fun update(list: TierList, notes: ListNotes?, keep: Set<String> = emptySet(), unasked: Set<String> = emptySet()): NotesToSend? {
            if (notes?.show != true || !list.mayShowNotes) return null
            val kept = notes.fresh(list).map { it.uid }.filterTo(HashSet()) { it in keep }
            return NotesToSend(notes.toSend(list).filter { it.uid !in kept && it.uid !in unasked }.asWritten(), hide = kept)
        }

        /** The words [seal] was put on, if [list] and [notes] still say the same; else null, and nothing may go for them. */
        fun sealed(seal: String, list: TierList, notes: ListNotes?): NotesToSend? {
            val fresh = notes?.fresh(list).orEmpty().mapTo(HashSet()) { it.uid }
            val could = if (list.publishedId == null) {
                listOf(first(list, true), first(list, false))
            } else {
                listOf(update(list, notes), update(list, notes, keep = fresh))
            }
            return could.firstOrNull { it?.seal == seal }
        }

        private fun List<TierItem>.asWritten() = associate { it.uid to it.note?.text.orEmpty() }
    }
}

/** How the server answered the words of a publish; [words] as they went, for the cards it took. */
data class NotesSent(
    val version: Long,
    val show: Boolean?,
    val hidden: Set<String>,
    val words: Map<String, String>,
    /** The whole Update waits for staff. */
    val underReview: Boolean,
) {
    override fun toString(): String = "NotesSent(version=$version, show=$show)"
}

/** The words of somebody's published list, by the card's place among its items. */
data class ReaderNotes(val version: Long, val words: Map<Int, String>) {
    override fun toString(): String = "ReaderNotes(version=$version)"
}
