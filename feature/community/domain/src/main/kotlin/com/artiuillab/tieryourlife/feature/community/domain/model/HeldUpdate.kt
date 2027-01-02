package com.artiuillab.tieryourlife.feature.community.domain.model

/** SafeSearch's word for a picture, as the server sends it; anything else reads as unknown. */
enum class Likelihood { Unknown, VeryUnlikely, Unlikely, Possible, Likely, VeryLikely }

/** A picture the Update shows on the edge: its file in `published/{id}/`, where it is read, and SafeSearch's words for it. */
data class EdgePicture(
    val name: String,
    val url: String,
    val adult: Likelihood,
    val racy: Likelihood,
    val violence: Likelihood,
)

/** Why an Update waits: its words' sexual score, when that was it, each picture on the edge, and the words on its cards. */
data class HeldWhy(val wordsSexual: Double? = null, val pictures: List<EdgePicture> = emptyList(), val texts: HeldTexts? = null)

/** [sexual] is the highest score among the cards' words; [unchecked] when the check could not be done. */
data class HeldTexts(val sexual: Double? = null, val unchecked: Boolean = false)

/**
 * An author's Update of a list people see, held for staff (proxy CONTRACT, Updates held for staff):
 * the list as everybody sees it now and as the Update would show it.
 */
data class HeldUpdate(
    val id: String,
    /** Sent back with the decision: a newer Update from the author is not decided unseen. */
    val revision: Long,
    val submittedAt: Long,
    val why: HeldWhy,
    val before: PublishedListSummary,
    /** Without a collage of its own: its previews are what it would show. */
    val after: PublishedListSummary,
    /** Who published a list without its author's name; null for a moderator. */
    val publishedBy: String?,
)

/** Both versions read whole, for comparing their cards; [texts] are the words the Update adds or changes. */
data class HeldVersions(val before: PublishedList, val after: PublishedList, val texts: List<StaffCardText> = emptyList())

enum class UpdateDecision {
    Done,

    /** The author sent a newer Update meanwhile: nothing was decided, the queue is read again. */
    Changed,
    Failed,
}
