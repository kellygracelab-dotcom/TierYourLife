package com.artiuillab.tieryourlife.feature.tier.domain.model

/**
 * What a person wrote about a card on their own list. Theirs alone: it goes to their account and nowhere else, not
 * into a publish, a link, a shared picture or a log, so it never prints itself.
 */
data class CardNote(val text: String, val createdAt: Long, val changedAt: Long) {

    override fun toString(): String = "CardNote"

    companion object {
        /** As much as the page takes. */
        const val LONGEST = 4_000

        /** As much as the account takes: two devices' words kept together are longer than one page took. */
        const val LONGEST_JOINED = 20_000

        /** [text] as it is kept: line breaks of one kind, and nothing empty around it. Words from the account stay as they came. */
        fun clean(text: String): String = text.replace("\r\n", "\n").replace('\r', '\n').trim()
    }
}

/** A card written about on two devices: both stay, the newer first; where one holds the other, that one alone. */
fun joinNotes(newer: String, older: String): String = when {
    older in newer -> newer
    newer in older -> older
    else -> "$newer\n\n$older"
}

fun TierList.withNote(itemId: Long, note: CardNote?): TierList = copy(
    tiers = tiers.map { tier ->
        if (tier.items.none { it.id == itemId }) tier else tier.copy(items = tier.items.map { if (it.id == itemId) it.copy(note = note) else it })
    },
)

/** The list as anybody else may know it. */
fun TierList.withoutNotes(): TierList = copy(tiers = tiers.withoutNotes())

fun List<Tier>.withoutNotes(): List<Tier> = map { tier ->
    if (tier.items.none { it.note != null }) tier else tier.copy(items = tier.items.map { it.copy(note = null) })
}
