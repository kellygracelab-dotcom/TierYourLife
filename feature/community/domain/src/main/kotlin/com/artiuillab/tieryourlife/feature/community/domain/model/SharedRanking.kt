package com.artiuillab.tieryourlife.feature.community.domain.model

/** What a link to somebody's placing of a list, tieryourlife.com/r/{code}, opens. */
data class SharedRanking(
    val code: String,
    /** The list as it was placed: the cards it had then, and after them any of the person's own. */
    val list: PublishedList,
    /** Whose list it is; null for one that stands without an author. The link never names the account. */
    val author: String?,
    /** Whether that list can still be opened. */
    val listAvailable: Boolean,
    /** Each tier's cards left to right, by position among the list's items. */
    val rows: List<List<Int>>,
    /** The cards in no tier, in their order. */
    val pool: List<Int>,
    /** Those cards are in no list, so they are reported by the link. */
    val hasOwnCards: Boolean = false,
    /** Made by this account, or by whoever is here before they signed in. */
    val mine: Boolean = false,
)

/** Whoever made the link turned it off; [listId] while the list itself is open to everybody. */
class LinkTurnedOff(val listId: String?) : Exception("The link is turned off")

/** Nothing was ever at this address, or moderation took it down. */
class NoSuchLink : Exception("No such link")
