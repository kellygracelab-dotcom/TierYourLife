package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.feature.community.domain.model.HeldUpdate
import com.artiuillab.tieryourlife.feature.community.domain.model.HeldVersions
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateDecision
import com.artiuillab.tieryourlife.feature.community.domain.repository.AdminWaiting
import com.artiuillab.tieryourlife.feature.community.domain.repository.HeldUpdates
import com.artiuillab.tieryourlife.feature.community.presentation.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface UpdatesState {
    data object Loading : UpdatesState
    data object Failed : UpdatesState

    /** [acting] is the list whose decision is on its way; [failed], the one that did not go through. */
    data class Ready(
        val updates: List<HeldUpdate>,
        val acting: String? = null,
        val failed: FailedDecision? = null,
    ) : UpdatesState
}

/** Kept so Try again sends it again, reason and all; no reason is Approve. */
data class FailedDecision(val id: String, val reason: String? = null)

sealed interface VersionsState {
    data object Loading : VersionsState
    data object Failed : VersionsState
    data class Ready(val versions: HeldVersions) : VersionsState
}

/**
 * Updates to check (the website's UpdatesPane): an Update with words or a
 * picture worth a look waits here, and everybody sees the list as it was until
 * staff decide. Approve lets it out; Refuse drops it and tells its author why.
 */
@HiltViewModel
class UpdatesViewModel @Inject constructor(
    private val held: HeldUpdates,
    private val waiting: AdminWaiting,
) : ViewModel() {
    private val said = Channel<Int>(Channel.BUFFERED)

    /** What a decision came to, said once in a snackbar, in the website's words. */
    val news: Flow<Int> = said.receiveAsFlow()

    private val mutable = MutableStateFlow<UpdatesState>(UpdatesState.Loading)
    val state: StateFlow<UpdatesState> = mutable.asStateFlow()

    private val versions = MutableStateFlow<Map<String, VersionsState>>(emptyMap())

    /** Both versions read whole, per list, once asked for. */
    val compared: StateFlow<Map<String, VersionsState>> = versions.asStateFlow()

    private var reading: Job? = null
    private val comparing = mutableMapOf<String, Job>()

    init {
        load()
    }

    fun load() {
        if (reading?.isActive == true) return
        mutable.value = UpdatesState.Loading
        // An Update sent meanwhile has other words: what was read is read again.
        comparing.values.forEach { it.cancel() }
        comparing.clear()
        versions.value = emptyMap()
        reading = viewModelScope.launch {
            mutable.value = held.queue().fold({ UpdatesState.Ready(it) }, { UpdatesState.Failed })
        }
    }

    fun approve(update: HeldUpdate) =
        decide(update, FailedDecision(update.id), R.string.admin_update_approved) { held.approve(update.id, update.revision) }

    fun refuse(update: HeldUpdate, reason: String) {
        val why = reason.trim().take(HeldUpdates.REASON_LIMIT)
        if (why.isEmpty()) return
        decide(update, FailedDecision(update.id, why), R.string.admin_update_refused) { held.refuse(update.id, why, update.revision) }
    }

    /** What did not go through, sent again. */
    fun again(update: HeldUpdate) {
        val failed = (mutable.value as? UpdatesState.Ready)?.failed?.takeIf { it.id == update.id } ?: return
        failed.reason?.let { refuse(update, it) } ?: approve(update)
    }

    fun compare(id: String) {
        if (versions.value[id].let { it is VersionsState.Ready || it is VersionsState.Loading }) return
        versions.update { it + (id to VersionsState.Loading) }
        comparing[id] = viewModelScope.launch {
            val read = held.versions(id).fold({ VersionsState.Ready(it) }, { VersionsState.Failed })
            versions.update { it + (id to read) }
        }
    }

    private fun decide(update: HeldUpdate, decision: FailedDecision, done: Int, act: suspend () -> UpdateDecision) {
        val ready = mutable.value as? UpdatesState.Ready ?: return
        if (ready.acting != null || ready.updates.none { it.id == update.id }) return
        mutable.value = ready.copy(acting = update.id, failed = null)
        viewModelScope.launch {
            when (act()) {
                UpdateDecision.Done -> {
                    mutable.value = UpdatesState.Ready(ready.updates.filterNot { it.id == update.id })
                    said.send(done)
                    waiting.refresh()
                }
                // The author sent a newer one meanwhile: read the queue again, nothing decided.
                UpdateDecision.Changed -> {
                    said.send(R.string.admin_update_changed)
                    load()
                }
                UpdateDecision.Failed -> mutable.value = ready.copy(acting = null, failed = decision)
            }
        }
    }
}

/** The Updates pane's state and what it does, handed to Admin's content beside its other queues. */
data class UpdatesQueue(
    val state: UpdatesState,
    val compared: Map<String, VersionsState>,
    val news: Flow<Int>,
    val onApprove: (HeldUpdate) -> Unit,
    val onRefuse: (HeldUpdate, String) -> Unit,
    val onAgain: (HeldUpdate) -> Unit,
    val onCompare: (String) -> Unit,
    val onRetry: () -> Unit,
) {
    companion object {
        val None = UpdatesQueue(UpdatesState.Loading, emptyMap(), emptyFlow(), {}, { _, _ -> }, {}, {}, {})
    }
}
