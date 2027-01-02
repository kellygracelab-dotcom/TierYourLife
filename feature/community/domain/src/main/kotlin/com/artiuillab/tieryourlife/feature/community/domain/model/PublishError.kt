package com.artiuillab.tieryourlife.feature.community.domain.model

import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/** Why a list could not be published, in terms a screen can explain. */
sealed interface PublishError {
    data object NotSignedIn : PublishError

    data object NothingToPublish : PublishError

    data object TooManyLists : PublishError

    /** New lists can be published again after this server timestamp; removing a list does not return a slot. */
    data class WeeklyLimit(val retryAtMillis: Long) : PublishError

    /** The list was written since the version this board was edited from: another device, a tab, staff or the house. */
    data object ChangedElsewhere : PublishError

    /** The board does not know which version it was edited from, and says something else than the list. */
    data object BaseUnknown : PublishError
    data object SourceChanged : PublishError

    /** The board came from somebody else's list and differs from it: it goes out only as a ranking in that list's Rankings. */
    data object RankInstead : PublishError

    /** Three of this account's topics already wait for a moderator; a fourth must wait for one of them. */
    data object TooManyPendingTopics : PublishError

    /** The topic the board remembers is not open any more: merged, turned down, or somebody else's waiting word. */
    data object TopicUnavailable : PublishError

    /** Heavier than the server stores for one list, though within its counts: long words, mostly. */
    data object TooLarge : PublishError

    /** More ranked tiers than a new publication may bring: nineteen, beside the pool. */
    data object TooManyTiers : PublishError

    /** More cards than one list publishes. */
    data object TooManyCards : PublishError

    /** More of the person's own words than one list shows others: some of them can be hidden. */
    data object TooMuchText : PublishError

    /** More of the person's own photographs than one list publishes. */
    data object TooManyPhotos : PublishError

    /** The list this board was out as is another account's: only its author changes it. */
    data object NotYours : PublishError

    /** More pictures from other sites than one list may have. */
    data object TooManyWebPictures : PublishError

    /** More pictures from other sites than the server fetches for one account in a day; tomorrow it can. */
    data object WebPicturesToday : PublishError

    /** The list this board was out as is not there any more: taken down, or deleted. */
    data object ListGone : PublishError

    /** The list a ranking would go beside is not there any more, so the ranking cannot be shown. */
    data object OriginalGone : PublishError

    /** The board's section takes no lists now: hidden, or gone. Choosing another is the way on. */
    data object SectionUnavailable : PublishError

    /** Taking the list down did not go through: it is still public. */
    data object NotTakenDown : PublishError

    /** One of the photographs on the board may not go into a public feed. */
    data object PictureRefused : PublishError

    /** One of the photographs could not be checked, an animation perhaps: a still one may go. */
    data object PictureUnchecked : PublishError

    /** The server has checked as many of this account's photographs today as it does in a day. */
    data object PicturesCheckedToday : PublishError

    /** A moderator took one of their lists down and kept them from publishing. Null for a ban with no end. */
    data class Banned(val untilMillis: Long?) : PublishError

    data object Offline : PublishError

    /** Play would not vouch for this installation. Retrying will not help. */
    data object NotVerified : PublishError

    /** The rules for public content were declined, or could not be shown. */
    data object RulesNotAccepted : PublishError

    data object Unknown : PublishError
}

class PublishRefused(
    val error: PublishError,
    /** With [PublishError.ChangedElsewhere] from an Update: the revision the list has now. */
    val revision: Long? = null,
    /** With [PublishError.ChangedElsewhere] or [PublishError.BaseUnknown]: the list as its author sees it now, to compare. */
    val published: PublishedVersion? = null,
) : Exception(error.toString())

/**
 * The published list as an Update's refusal shows it (Proxy, «An Update's
 * outcome»): ranked tiers and the cards in them, as a board. [waitingForReview]:
 * it is an Update of the author's still waiting for staff.
 */
data class PublishedVersion(
    val list: TierList,
    val revision: Long,
    val waitingForReview: Boolean = false,
)
