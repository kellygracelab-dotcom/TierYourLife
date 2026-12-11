package com.artiuillab.tieryourlife.feature.community.domain.repository

import com.artiuillab.tieryourlife.feature.community.domain.model.HeldUpdate
import com.artiuillab.tieryourlife.feature.community.domain.model.HeldVersions
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateDecision

/** Staff's queue of held Updates. */
interface HeldUpdates {
    /** The longest waiting first. */
    suspend fun queue(): Result<List<HeldUpdate>>

    suspend fun versions(id: String): Result<HeldVersions>

    suspend fun approve(id: String, revision: Long): UpdateDecision

    /** [reason] reaches the author; 1 to [REASON_LIMIT] characters. */
    suspend fun refuse(id: String, reason: String, revision: Long): UpdateDecision

    companion object {
        const val REASON_LIMIT = 500
    }
}
