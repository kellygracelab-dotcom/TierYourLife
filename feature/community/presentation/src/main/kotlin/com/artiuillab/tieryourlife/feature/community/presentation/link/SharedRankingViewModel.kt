package com.artiuillab.tieryourlife.feature.community.presentation.link

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.core.theme.messages.UserMessages
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.LinkTurnedOff
import com.artiuillab.tieryourlife.feature.community.domain.model.NoSuchLink
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportReason
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportSubject
import com.artiuillab.tieryourlife.feature.community.domain.model.SharedRanking
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingDrafts
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinkUpkeep
import com.artiuillab.tieryourlife.feature.community.domain.repository.SharedRankings
import com.artiuillab.tieryourlife.feature.community.domain.repository.UnsavedRankings
import com.artiuillab.tieryourlife.feature.community.presentation.components.OnFiled
import com.artiuillab.tieryourlife.feature.community.presentation.components.reportFailure
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.sharedRankingRoute
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

/** What is kept on this device of the reader's own placings. */
class PlacingsHere @Inject constructor(
    private val boards: TierRepository,
    private val drafts: RankingDrafts,
    private val unsaved: UnsavedRankings,
) {
    /** [owner]'s placing of the list behind [ranking]; an account's saved ones are all here. */
    internal suspend fun of(ranking: SharedRanking, owner: String?): OwnPlacing? {
        val listId = ranking.list.summary.id
        val copy = boards.getCopiesOf(listId).maxByOrNull { it.editedAt ?: 0 }
        if (!ranking.listAvailable) return copy?.let { OwnPlacing.OnBoard(it.id) }
        val begun = copy != null || unsaved.read(listId, owner) != null || (drafts.read(listId, owner)?.placed ?: 0) > 0
        return OwnPlacing.OnTheList.takeIf { begun }
    }
}

@HiltViewModel
class SharedRankingViewModel @Inject constructor(
    private val links: SharedRankings,
    private val community: CommunityRepository,
    private val placings: PlacingsHere,
    private val accounts: AccountRepository,
    upkeep: RankingLinkUpkeep,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val code = savedStateHandle.sharedRankingRoute().code
    private val _state = MutableStateFlow<SharedRankingUiState>(SharedRankingUiState.Loading)
    val state: StateFlow<SharedRankingUiState> = _state.asStateFlow()

    private val messages = UserMessages()
    val userMessages: Flow<UserMessage> = messages.flow

    private var reading: Job? = null

    init {
        // Whose link it is depends on who asks, so another account asks again.
        viewModelScope.launch {
            accounts.account.filter { it != Account.Unknown }.map { ownerOf(it) }.distinctUntilChanged().collect { read() }
        }
        viewModelScope.launch { upkeep.said.collect { if (mine()?.list?.summary?.id == it) read() } }
    }

    fun retry() {
        _state.value = SharedRankingUiState.Loading
        read()
    }

    /** Back from changing one's own placing: the link may say another one now. */
    fun returned() {
        if (mine() != null) read()
    }

    private fun mine(): SharedRanking? = (_state.value as? SharedRankingUiState.Shown)?.ranking?.takeIf { it.mine }

    private fun ownerOf(account: Account): String? = (account as? Account.SignedIn)?.recordKey

    private fun read() {
        reading?.cancel()
        reading = viewModelScope.launch {
            links.open(code).fold(
                onSuccess = { ranking ->
                    val own = if (ranking.mine) placings.of(ranking, ownerOf(accounts.current())) else null
                    _state.value = SharedRankingUiState.Shown(ranking, own)
                },
                onFailure = { error ->
                    when (error) {
                        is LinkTurnedOff -> _state.value = SharedRankingUiState.TurnedOff(error.listId)
                        is NoSuchLink -> _state.value = SharedRankingUiState.Missing
                        else -> if (_state.value !is SharedRankingUiState.Shown) _state.value = SharedRankingUiState.Failed
                    }
                },
            )
        }
    }

    fun report(reason: ReportReason, note: String?, onFiled: OnFiled) {
        viewModelScope.launch {
            community.report(ReportSubject.Link(code), reason, note).onSuccess { onFiled(true) }.onFailure {
                Timber.w(it, "Could not file the report about a link's cards")
                messages.send(reportFailure(it))
                onFiled(false)
            }
        }
    }
}
