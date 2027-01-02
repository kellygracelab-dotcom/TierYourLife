package com.artiuillab.tieryourlife.feature.tier.domain.repository

/** What a person wrote about the cards of their own lists. Apart from [TierRepository]: nothing that publishes needs it. */
interface CardNotes {
    /**
     * Keeps [text] as the card's words, none when it is blank, and answers what is kept now. [seen] is what the writer
     * last knew to be kept: words another device brought since are not written over but joined to these.
     */
    suspend fun keep(itemId: Long, text: String, seen: String): String

    /** Whether the person has written about any card at all. */
    suspend fun any(): Boolean
}
