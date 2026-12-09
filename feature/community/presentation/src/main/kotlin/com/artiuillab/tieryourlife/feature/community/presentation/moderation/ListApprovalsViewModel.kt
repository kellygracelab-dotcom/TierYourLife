package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ListApprovalState {
    data object Loading : ListApprovalState
    data object Failed : ListApprovalState
    data class Ready(val lists: List<PublishedListSummary>, val busy: String? = null, val failed: String? = null) : ListApprovalState
}

@HiltViewModel
class ListApprovalsViewModel @Inject constructor(
    private val community: CommunityRepository,
    private val accounts: AccountRepository,
) : ViewModel() {
    private val mutable = MutableStateFlow<ListApprovalState>(ListApprovalState.Loading)
    val state = mutable.asStateFlow()
    private var account: String? = null
    private var request: Job? = null

    init {
        viewModelScope.launch {
            accounts.account.map { (it as? Account.SignedIn)?.uid }.distinctUntilChanged().collect { uid ->
                request?.cancel()
                request = null
                account = uid
                load()
            }
        }
    }

    fun load() {
        val uid = account
        if (uid == null) {
            mutable.value = ListApprovalState.Failed
            return
        }
        if (request?.isActive == true) return
        mutable.value = ListApprovalState.Loading
        request = viewModelScope.launch {
            val answer = community.pendingLists(uid)
            if (isCurrent(uid)) mutable.value = answer.fold({ ListApprovalState.Ready(it) }, { ListApprovalState.Failed })
        }
    }

    fun approve(id: String) {
        val uid = account ?: return
        val ready = mutable.value as? ListApprovalState.Ready ?: return
        if (ready.busy != null || !isCurrent(uid) || ready.lists.none { it.id == id }) return
        mutable.value = ready.copy(busy = id, failed = null)
        request = viewModelScope.launch {
            val result = community.approveList(id, uid)
            if (isCurrent(uid)) mutable.value = if (result.isSuccess) {
                ListApprovalState.Ready(ready.lists.filterNot { it.id == id })
            } else {
                ready.copy(failed = id)
            }
        }
    }

    private fun isCurrent(uid: String): Boolean = (accounts.current() as? Account.SignedIn)?.uid == uid
}
