package com.artiuillab.tieryourlife.feature.community.domain.model

/**
 * What staff set on a published list (Proxy #264): out of New, off the home
 * page, a Staff pick; a house list's shelf is Marketing's and only shown.
 */
data class ListMarks(
    val offNew: Boolean = false,
    val offHome: Boolean = false,
    val staffPick: Boolean = false,
    val houseShelf: Int? = null,
    val house: Boolean = false,
    val popularScore: Int? = null,
    val popularPlace: Int? = null,
)

/** One change to a list's marks; null leaves that mark as it is. */
data class MarksChange(
    val offNew: Boolean? = null,
    val offHome: Boolean? = null,
    val staffPick: Boolean? = null,
)

/** A list as the admin shows it: [list] is null once it is withdrawn. */
data class StaffListRow(
    val id: String,
    val title: String,
    val withdrawn: Boolean = false,
    val list: PublishedListSummary? = null,
    val marks: ListMarks = ListMarks(),
    val publishedAtMillis: Long? = null,
)

/** One of the lists the owner put on top of the feed, until [untilMillis] or for good. */
data class FeaturedEntry(
    val id: String,
    val untilMillis: Long?,
    /** False once its time ended. */
    val active: Boolean = true,
    /** False while the list is out of the feed or kept off the home page. */
    val shown: Boolean = true,
    val list: PublishedListSummary? = null,
    val marks: ListMarks? = null,
)

data class FeaturedLists(val max: Int, val entries: List<FeaturedEntry>)

/** Why the top of the feed did not take a change. */
sealed interface FeaturedRefusal {
    data object Full : FeaturedRefusal
    data object NotShown : FeaturedRefusal
    data object OffHome : FeaturedRefusal
    data object OwnerOnly : FeaturedRefusal
    data object Failed : FeaturedRefusal
}

class FeaturedRefused(val why: FeaturedRefusal, cause: Throwable? = null) : Exception("The top of the feed refused: $why", cause)

/** A list's marks were refused: a Staff pick on a house list, or on one kept off the home page. */
class MarksRefused(val code: String) : Exception("Marks refused: $code")
