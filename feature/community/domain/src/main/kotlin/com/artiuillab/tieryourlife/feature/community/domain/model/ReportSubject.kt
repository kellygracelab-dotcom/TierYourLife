package com.artiuillab.tieryourlife.feature.community.domain.model

/** A person, or a thing of theirs other than a list, as a report addresses it (Proxy CONTRACT.md, "Reports addressed to a person"). */
sealed interface ReportSubject {
    /** [uid]'s ranking of the list [listId]. */
    data class RankingOf(val listId: String, val uid: String) : ReportSubject

    /** The person: their name and profile. */
    data class Author(val uid: String) : ReportSubject

    /** The person's own cards on the link [code]. */
    data class Link(val code: String) : ReportSubject
}
