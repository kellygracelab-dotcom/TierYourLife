package com.artiuillab.tieryourlife.feature.community.domain.model

/**
 * What waits for staff, as the server counts it for the website's pill too
 * (GET lists/admin/counts): one number for both, and one per queue.
 */
data class AdminCounts(
    /** Open complaints about lists, each one, not each list. */
    val reports: Int = 0,
    /** Section proposals waiting. */
    val proposals: Int = 0,
    val awaitingApproval: Int = 0,
    val updatesAwaiting: Int = 0,
    /** Complaints about rankings, people and their photos. */
    val subjectReports: Int = 0,
    /** The server's word on who is asking: only the owner is told of it in a push. */
    val owner: Boolean = false,
) {
    val total: Int get() = reports + proposals + awaitingApproval + updatesAwaiting + subjectReports

    companion object {
        /** The total remembered from last time, before the server has said how it splits: counted as approvals until then. */
        fun remembered(total: Int) = AdminCounts(awaitingApproval = total)
    }
}
