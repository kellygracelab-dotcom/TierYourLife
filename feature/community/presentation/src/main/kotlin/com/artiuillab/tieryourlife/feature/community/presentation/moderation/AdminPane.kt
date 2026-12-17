package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import com.artiuillab.tieryourlife.feature.community.domain.model.AdminCounts

/**
 * The website's admin panes, in its order (useAdminRole's PANES), as many as
 * the phone has so far; the rest follow them here in the same order.
 */
enum class AdminPane(val ownerOnly: Boolean = false) {
    Approvals,
    Updates,
    Reports,
    Proposals,
    Community,
    Moderators(ownerOnly = true),
    ;

    companion object {
        /** The server's name for a queue; anything else opens on the list. */
        fun named(pane: String?): AdminPane? = when (pane) {
            "approval" -> Approvals
            "updates" -> Updates
            "reports" -> Reports
            "proposals" -> Proposals
            "community" -> Community
            else -> null
        }
    }

    /** What waits in this pane, as the server counts it; zero for a pane that is not a queue. */
    fun waiting(counts: AdminCounts?): Int = when (this) {
        Approvals -> counts?.awaitingApproval
        Updates -> counts?.updatesAwaiting
        Reports -> counts?.let { it.reports + it.subjectReports }
        Proposals -> counts?.proposals
        Community, Moderators -> null
    } ?: 0
}
