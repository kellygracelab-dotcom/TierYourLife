package com.artiuillab.tieryourlife.feature.community.domain

import com.artiuillab.tieryourlife.feature.community.domain.model.AdminCounts
import com.artiuillab.tieryourlife.feature.community.domain.repository.AdminWaiting
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** [answer] is what the server says on each ask: counts, null for "not staff", or a failure that changes nothing. */
class FakeAdminWaiting(
    initial: AdminCounts? = null,
    var answer: Result<AdminCounts?> = Result.success(initial),
) : AdminWaiting {

    private val known = MutableStateFlow(initial)
    override val counts: StateFlow<AdminCounts?> = known

    var asked = 0
        private set

    override suspend fun refresh(): Result<AdminCounts?> {
        asked++
        return answer.onSuccess { known.value = it }
    }

    override suspend fun refreshIfStaff() {
        if (known.value != null) refresh()
    }

    override fun forget() {
        known.value = null
    }
}
