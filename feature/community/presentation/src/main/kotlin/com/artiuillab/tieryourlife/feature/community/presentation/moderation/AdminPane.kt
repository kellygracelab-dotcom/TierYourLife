package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import com.artiuillab.tieryourlife.feature.community.domain.model.AdminCounts

/**
 * The website's admin panes, in its order (useAdminRole's PANES), as many as
 * the phone has so far; the rest follow them here in the same order.
 */
enum class AdminPane(val ownerOnly: Boolean = false) {
    Approvals,
    Reports,
    Proposals,
    Moderators(ownerOnly = true),
    ;

    /** What waits in this pane, as the server counts it; zero for a pane that is not a queue. */
    fun waiting(counts: AdminCounts?): Int = when (this) {
        Approvals -> counts?.awaitingApproval
        Reports -> counts?.let { it.reports + it.subjectReports }
        Proposals -> counts?.proposals
        Moderators -> null
    } ?: 0
}
