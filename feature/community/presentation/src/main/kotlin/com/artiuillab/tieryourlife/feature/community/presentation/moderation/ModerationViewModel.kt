package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.feature.community.domain.model.BanLength
import com.artiuillab.tieryourlife.feature.community.domain.model.ModerationReport
import com.artiuillab.tieryourlife.feature.community.domain.model.TargetIsStaff
import com.artiuillab.tieryourlife.feature.community.domain.repository.AdminWaiting
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

sealed interface ModerationUiState {
    data object Loading : ModerationUiState

    data class Ready(
        val reports: List<ModerationReport>,
        val settling: String? = null,
        val pendingTakeDown: PendingTakeDown? = null,
    ) : ModerationUiState

    data object Failed : ModerationUiState
}

/** Out of the queue and not yet sent: the server deletes for good, so not sending is the only undo. */
data class PendingTakeDown(
    val report: ModerationReport,
    val position: Int,
    val ban: BanLength?,
)

/** What did not happen, said after the fact: "Taken down" was on screen before anything was sent. */
enum class ModerationFailure { NotTakenDown, NotKept, NotMoved, MovedNotDismissed, TargetIsStaff }

@HiltViewModel
class ModerationViewModel @Inject constructor(
    private val community: CommunityRepository,
    private val waiting: AdminWaiting,
) : ViewModel() {

    private val _state = MutableStateFlow<ModerationUiState>(ModerationUiState.Loading)
    val state: StateFlow<ModerationUiState> = _state.asStateFlow()

    private val failures = Channel<ModerationFailure>(Channel.BUFFERED)
    val failed: Flow<ModerationFailure> = failures.receiveAsFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = community.reports().fold(
                onSuccess = { ModerationUiState.Ready(it) },
                onFailure = { error ->
                    Timber.w(error, "Reading the report queue failed")
                    ModerationUiState.Failed
                },
            )
        }
    }

    /** Takes the row out and sends nothing yet; the screen calls [confirmTakeDown] or [undoTakeDown] once the moment has passed. */
    fun takeDown(listId: String, ban: BanLength? = null) {
        val shown = readyToAct() ?: return
        val position = shown.reports.indexOfFirst { it.listId == listId }
        if (position < 0) return
        _state.value = shown.copy(
            reports = shown.reports.filterIndexed { index, _ -> index != position },
            pendingTakeDown = PendingTakeDown(shown.reports[position], position, ban),
        )
    }

    fun undoTakeDown() {
        val shown = _state.value as? ModerationUiState.Ready ?: return
        val pending = shown.pendingTakeDown ?: return
        _state.value = shown.copy(reports = shown.reports.putBack(pending), pendingTakeDown = null)
    }

    /** One call: no moment in which the list is gone and nobody has answered for it. */
    fun confirmTakeDown() {
        val shown = _state.value as? ModerationUiState.Ready ?: return
        val pending = shown.pendingTakeDown ?: return
        val listId = pending.report.listId
        // Stays out of sight while it is sent; a failure puts it back where it was.
        settle(
            listId = listId,
            shown = shown.copy(reports = shown.reports.putBack(pending), pendingTakeDown = null),
            failure = ModerationFailure.NotTakenDown,
            whileSettling = shown.copy(pendingTakeDown = null),
        ) { community.takeDown(listId, pending.ban) }
    }

    fun dismiss(listId: String) {
        val shown = readyToAct() ?: return
        settle(listId, shown, ModerationFailure.NotKept) { community.dismissReports(listId) }
    }

    /** Into another section, with no topic: the word it carried belonged to the place it is leaving. The complaints close with the move. */
    fun move(listId: String, category: String) {
        val shown = readyToAct() ?: return
        settle(listId, shown, ModerationFailure.NotMoved) {
            community.moveList(listId, category, topicId = null).mapCatching {
                community.dismissReports(listId).getOrElse { throw MovedNotDismissed(it) }
            }
        }
    }

    private fun readyToAct(): ModerationUiState.Ready? =
        (_state.value as? ModerationUiState.Ready)?.takeIf { it.settling == null && it.pendingTakeDown == null }

    /** Both endings close every complaint about the list. Failing leaves them all: a queue that quietly loses entries is worse than one that will not budge. */
    private fun settle(
        listId: String,
        shown: ModerationUiState.Ready,
        failure: ModerationFailure,
        whileSettling: ModerationUiState.Ready = shown,
        act: suspend () -> Result<Unit>,
    ) {
        _state.value = whileSettling.copy(settling = listId)
        viewModelScope.launch {
            act().fold(
                onSuccess = {
                    _state.value = ModerationUiState.Ready(shown.reports.filterNot { it.listId == listId })
                    waiting.refresh()
                },
                onFailure = { error ->
                    Timber.w(error, "Settling reports about $listId failed")
                    _state.value = shown.copy(settling = null)
                    failures.send(
                        when (error) {
                            is TargetIsStaff -> ModerationFailure.TargetIsStaff
                            is MovedNotDismissed -> ModerationFailure.MovedNotDismissed
                            else -> failure
                        },
                    )
                },
            )
        }
    }
}

/** The list is in its new section; only closing the complaints about it failed. */
private class MovedNotDismissed(cause: Throwable) : Exception(cause)

private fun List<ModerationReport>.putBack(pending: PendingTakeDown): List<ModerationReport> =
    toMutableList().apply { add(pending.position.coerceAtMost(size), pending.report) }
