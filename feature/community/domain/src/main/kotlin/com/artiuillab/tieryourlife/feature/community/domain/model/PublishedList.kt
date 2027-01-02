package com.artiuillab.tieryourlife.feature.community.domain.model

import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import com.artiuillab.tieryourlife.feature.tier.domain.model.PictureAttribution
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem

data class PublishedListSummary(
    val id: String,
    val title: String,
    val authorUid: String,
    val authorName: String,
    val authorPhotoUrl: String? = null,
    /** A section id; Other's when the server named none. */
    val category: String,
    val itemCount: Int,
    val coverImageUrl: String? = null,
    /** Which part of [coverImageUrl] shows; null for the picture's default. */
    val coverFocus: CoverFocus? = null,
    /** Card art the feed draws a mosaic from when there is no cover. */
    val previewImages: List<String> = emptyList(),
    /** Which part of each of [previewImages] a mosaic cell shows, by picture; a picture left out shows its default. */
    val previewFocus: Map<String, CoverFocus> = emptyMap(),
    /** The author's palette, for a card with neither a cover nor card art. */
    val tierColors: List<String> = emptyList(),
    val updatedAtMillis: Long,
    /** Set by the server once it marks lists that stand without an author; absent before. */
    val anonymous: Boolean = false,
    /** The topic the author filed it under, if any; the name travels too, so a card needs no second read. */
    val topicId: String? = null,
    val topicName: String? = null,
    /** How many readers have placed these cards their own way. */
    val rankingCount: Int = 0,
    /** The list this one was made from, when a reader changed the cards rather than only placing them. */
    val basedOn: BasedOn? = null,
    /** On the author's own list: the waiting proposal it moves to once approved, and its name. */
    val proposedSection: String? = null,
    val proposedSectionName: String? = null,
    /** This person's own list, as [isOwnList] decides: no Save, Hide or Report, no following themselves. */
    val mine: Boolean = false,
    /** Cards per tier as the author left them, the pool last; empty from a server that does not say. */
    val tierCounts: List<Int> = emptyList(),
    /** Whether the signed-in reader follows the author; null when the server did not say. */
    val viewerFollowsAuthor: Boolean? = null,
    /** The title in other languages, by locale; read through [titleIn]. */
    val names: Map<String, String> = emptyMap(),
    /** On the author's own list: the board it was published from, when the server kept that. */
    val boardUid: String? = null,
    /** [previewImages] as one picture the website drew, to load at once; the mosaic stays for when it does not come. */
    val collageUrl: String? = null,
    /** On the author's own list: it waits for approval before the feed, and opens by its link all the same. */
    val awaitingApproval: Boolean = false,
    /** On the author's own list: what staff make of their last Update of it. */
    val updateReview: UpdateReview? = null,
    /** One of the few the owner put at the top of the feed: the card says so rather than pass it off as popular. */
    val featured: Boolean = false,
    /** Staff's pick among lists by people. */
    val staffPick: Boolean = false,
    /** In the approval queue: the adult topic whose words the server found, as a hint for staff. */
    val adultTopic: AdultTopic? = null,
    /** In the approval queue: how many cards have words for staff to read. */
    val noteCards: Int = 0,
) {
    /** Shown without its author, and leading to no profile. */
    val editorial: Boolean get() = EditorialAuthors.isEditorial(authorUid, anonymous)
}

/**
 * Whether a list is the signed-in person's own. The server says so with
 * [mine]; without it a matching uid does, but an anonymous list carries no
 * uid, so only the server can say it is theirs.
 */
fun isOwnList(mine: Boolean, authorUid: String, myUid: String?): Boolean = mine || (authorUid.isNotBlank() && authorUid == myUid)

/** Their cards and tier definitions, with no ranking; where it goes is the reader's business. */
data class PublishedList(
    val summary: PublishedListSummary,
    val tiers: List<Tier>,
    val items: List<TierItem>,
    /**
     * Where the author put each card, aligned with [items]: a tier's position
     * in [tiers], or null for unranked. Empty on a snapshot published before
     * this was recorded -- not the same as all-null: nobody knows, versus they
     * ranked nothing.
     */
    val arrangement: List<Int?> = emptyList(),
    /** A house list's title, tiers and cards in the readers' languages. */
    val translations: ListTranslations = ListTranslations(),
    /** The language its author wrote it in, "fa", when staff marked it; it may be none of the app's. */
    val language: String? = null,
    /** Who made [PublishedListSummary.coverImageUrl], when the house editor said so. */
    val coverAttribution: PictureAttribution? = null,
    /** Where a house list's ranking came from, as its editor named it. */
    val source: ListSource? = null,
    /** The cards whose author lets others read what they wrote; null when there are none. */
    val noted: NotedCards? = null,
)

/** Places among [PublishedList.items]; the words themselves are read apart and told by the same [version]. */
data class NotedCards(val version: Long, val cards: Set<Int>)

/** A house list's source: what the page calls it, and the https address a tap opens. */
data class ListSource(val label: String, val url: String)

/** A list a copy was changed from: named on the copy's page, and a tap away. Its author is empty when the original is anonymous. */
data class BasedOn(val id: String, val title: String, val authorName: String, val authorUid: String = "")
