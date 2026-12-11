package com.artiuillab.tieryourlife.feature.community.domain

import com.artiuillab.tieryourlife.feature.community.domain.model.HeldUpdate
import com.artiuillab.tieryourlife.feature.community.domain.model.HeldVersions
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateDecision
import com.artiuillab.tieryourlife.feature.community.domain.repository.HeldUpdates

class FakeHeldUpdates(var waiting: List<HeldUpdate> = emptyList()) : HeldUpdates {
    var failQueue = false
    var answer = UpdateDecision.Done
    var versions: Result<HeldVersions> = Result.failure(IllegalStateException("no versions"))
    val approved = mutableListOf<Pair<String, Long>>()
    val refused = mutableListOf<Triple<String, String, Long>>()
    var reads = 0
        private set

    override suspend fun queue(): Result<List<HeldUpdate>> {
        reads++
        return if (failQueue) Result.failure(IllegalStateException("offline")) else Result.success(waiting)
    }

    override suspend fun versions(id: String): Result<HeldVersions> = versions

    override suspend fun approve(id: String, revision: Long): UpdateDecision {
        approved += id to revision
        return answer
    }

    override suspend fun refuse(id: String, reason: String, revision: Long): UpdateDecision {
        refused += Triple(id, reason, revision)
        return answer
    }
}
