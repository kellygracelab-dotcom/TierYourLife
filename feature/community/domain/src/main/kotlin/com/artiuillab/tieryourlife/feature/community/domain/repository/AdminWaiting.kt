package com.artiuillab.tieryourlife.feature.community.domain.repository

import com.artiuillab.tieryourlife.feature.community.domain.model.AdminCounts
import kotlinx.coroutines.flow.StateFlow

/**
 * How much waits for staff, kept for the whole app: the badge on Settings, the
 * Admin row and the queues read the same answer. Asked on opening and coming
 * back, after each decision and when a push says so; never on a timer.
 */
interface AdminWaiting {

    /** Null for everyone who is not staff, and until the server has said otherwise. */
    val counts: StateFlow<AdminCounts?>

    /** Asks the server, and says what it answered. A refusal means not staff; a failed request keeps the last answer. */
    suspend fun refresh(): Result<AdminCounts?>

    /** Asks only an account already known to be staff: everyone else would be turned away at every launch. */
    suspend fun refreshIfStaff()

    /** Another account, or none: nothing of the last one's queues stays on screen. */
    fun forget()
}
