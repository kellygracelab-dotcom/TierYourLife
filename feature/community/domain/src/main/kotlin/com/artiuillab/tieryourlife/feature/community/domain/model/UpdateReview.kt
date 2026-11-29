package com.artiuillab.tieryourlife.feature.community.domain.model

/**
 * What staff make of the author's last Update of a list people already see,
 * told to its author alone. Everybody else sees the approved list meanwhile.
 */
sealed interface UpdateReview {
    /** The Update waits for staff. */
    data object Waiting : UpdateReview

    /** Staff refused it, for [reason]; until the author publishes again. */
    data class Refused(val reason: String) : UpdateReview

    companion object {
        /** As the server says it: a blank reason still says the Update was refused. */
        fun of(waiting: Boolean, refusedFor: String?): UpdateReview? = when {
            waiting -> Waiting
            refusedFor != null -> Refused(refusedFor.trim())
            else -> null
        }
    }
}
