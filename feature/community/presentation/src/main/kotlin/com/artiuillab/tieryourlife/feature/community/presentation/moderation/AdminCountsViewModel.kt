package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.AdminCounts
import com.artiuillab.tieryourlife.feature.community.domain.repository.AdminWaiting
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The counts for whoever shows them: the badge over the whole app, and the
 * Admin screen's queues. Another account forgets the last one's at once and
 * asks for its own; coming back asks again, but only for staff.
 */
@HiltViewModel
class AdminCountsViewModel @Inject constructor(
    private val waiting: AdminWaiting,
    accounts: AccountRepository,
) : ViewModel() {

    val counts: StateFlow<AdminCounts?> = waiting.counts

    init {
        // The launch's account is the one the remembered counts are for; coming back asks for those.
        var last = accounts.current().uid
        viewModelScope.launch {
            accounts.account.map { it.uid }.distinctUntilChanged().collect { uid ->
                if (uid != last) {
                    last = uid
                    waiting.forget()
                    if (uid != null) waiting.refresh()
                }
            }
        }
    }

    /** Opening and coming back. */
    fun onResume() {
        viewModelScope.launch { waiting.refreshIfStaff() }
    }

    /** The Admin screen asks whatever it knows: opening it is how a new moderator finds out. */
    fun refresh() {
        viewModelScope.launch { waiting.refresh() }
    }
}

private val Account.uid: String? get() = (this as? Account.SignedIn)?.uid
