package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.BanLength
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.repository.AdminWaiting
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.community.presentation.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ListApprovalState {
    data object Loading : ListApprovalState
    data object Failed : ListApprovalState

    /** [refreshing]: asked again with these still shown. */
    data class Ready(val lists: List<PublishedListSummary>, val busy: String? = null, val refreshing: Boolean = false) : ListApprovalState
}

@HiltViewModel
class ListApprovalsViewModel @Inject constructor(
    private val community: CommunityRepository,
    private val accounts: AccountRepository,
    private val waiting: AdminWaiting,
) : ViewModel() {
    private val said = Channel<Int>(Channel.BUFFERED)

    /** What a decision came to, said once in a snackbar, in the website's words. */
    val news: Flow<Int> = said.receiveAsFlow()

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

    /** Asked again with what is shown kept up: on opening the pane and on a pull (QA A4, 17.12). */
    fun refresh() {
        val uid = account
        val ready = mutable.value as? ListApprovalState.Ready
        when {
            uid == null || ready == null -> load()
            request?.isActive == true || ready.busy != null -> Unit
            else -> refreshShown(uid, ready)
        }
    }

    private fun refreshShown(uid: String, ready: ListApprovalState.Ready) {
        mutable.value = ready.copy(refreshing = true)
        request = viewModelScope.launch {
            val answer = community.pendingLists(uid)
            if (isCurrent(uid)) mutable.value = answer.fold({ ListApprovalState.Ready(it) }, { ready })
        }
    }

    fun approve(id: String) = decide(id, R.string.approvals_approved) { uid -> community.approveList(id, uid) }

    /** «Approve, not for the home page»: in its section, topic, search and profile, never on the home page. */
    fun approveOffHome(id: String) = decide(id, R.string.approvals_approved_off_home) { uid -> community.approveListOffHome(id, uid) }

    /** Remove, as on the website: the list comes down, with the ban the sheet chose. */
    fun takeDown(id: String, ban: BanLength?) = decide(id, R.string.moderation_taken_down) { community.takeDown(id, ban) }

    private fun decide(id: String, done: Int, act: suspend (uid: String) -> Result<Unit>) {
        val uid = account ?: return
        val ready = mutable.value as? ListApprovalState.Ready ?: return
        val idle = ready.busy == null && !ready.refreshing
        if (!idle || !isCurrent(uid) || ready.lists.none { it.id == id }) return
        mutable.value = ready.copy(busy = id)
        request = viewModelScope.launch {
            val result = act(uid)
            if (!isCurrent(uid)) return@launch
            if (result.isSuccess) {
                mutable.value = ListApprovalState.Ready(ready.lists.filterNot { it.id == id })
                said.send(done)
                waiting.refresh()
            } else {
                mutable.value = ready
                said.send(R.string.admin_action_failed)
            }
        }
    }

    private fun isCurrent(uid: String): Boolean = (accounts.current() as? Account.SignedIn)?.uid == uid
}
