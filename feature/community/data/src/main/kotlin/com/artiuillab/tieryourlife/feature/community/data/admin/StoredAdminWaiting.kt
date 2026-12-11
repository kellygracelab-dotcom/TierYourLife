package com.artiuillab.tieryourlife.feature.community.data.admin

import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.feature.community.domain.model.AdminCounts
import com.artiuillab.tieryourlife.feature.community.domain.repository.AdminWaiting
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The counts in memory, and whether this device's account is staff on disk:
 * the total is remembered so the Admin row and the badge are there from the
 * first frame, and so a launch knows whether asking is worth a request.
 */
@Singleton
class StoredAdminWaiting @Inject constructor(
    private val community: CommunityRepository,
    private val preferences: AppPreferences,
) : AdminWaiting {

    private val known = MutableStateFlow(preferences.lastKnownPendingReports()?.let { AdminCounts.remembered(it) })
    override val counts: StateFlow<AdminCounts?> = known.asStateFlow()

    override suspend fun refresh(): Result<AdminCounts?> =
        community.adminCounts().onSuccess { counts ->
            preferences.setLastKnownPendingReports(counts?.total)
            known.value = counts
        }

    override suspend fun refreshIfStaff() {
        if (known.value != null) refresh()
    }

    override fun forget() {
        preferences.setLastKnownPendingReports(null)
        known.value = null
    }
}
