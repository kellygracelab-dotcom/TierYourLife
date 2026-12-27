package com.artiuillab.tieryourlife.feature.tier.board.share

import com.artiuillab.tieryourlife.feature.community.domain.model.PlacingVersion
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinkRefusal
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinkRefused
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinks
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What Share shows of the link to one's own placing. */
data class OwnLinkState(
    val making: Boolean = false,
    val turningOff: Boolean = false,
    /** Made before and still open to whoever has it. */
    val exists: Boolean = false,
    /** It shows another of this person's placings of the list, until this one is shared. */
    val showsAnother: Boolean = false,
    val turnedOff: Boolean = false,
    val refusal: RankingLinkRefusal? = null,
) {
    val busy: Boolean get() = making || turningOff
}

/** The link to one's own placing, while Share is open on [listId]: made or brought up to date at a tap, and turned off. */
class OwnRankingLink(private val links: RankingLinks, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow(OwnLinkState())
    val state: StateFlow<OwnLinkState> = _state.asStateFlow()

    private val ready = Channel<String>(Channel.CONFLATED)

    /** The address once it opens the placing as it is now, for the system's share sheet. */
    val made: Flow<String> = ready.receiveAsFlow()

    /** Share is open: nobody who closed it is met by a share sheet later. */
    private var wanted = false

    fun opened(listId: String, version: PlacingVersion) {
        wanted = true
        _state.update { OwnLinkState(making = it.making, turningOff = it.turningOff) }
        scope.launch {
            val exists = links.has(listId)
            val another = exists && !links.follows(listId, version)
            _state.update { it.copy(exists = exists, showsAnother = another) }
        }
    }

    fun closed() {
        wanted = false
        ready.tryReceive()
    }

    /** [withBoard] lends the placing for as long as it is being sent. */
    fun share(
        listId: String,
        from: PlacingVersion,
        withBoard: suspend (suspend (TierList) -> Result<String>) -> Result<String>,
    ) = whenFree(OwnLinkState(making = true)) {
        withBoard { board -> links.share(board, listId, from) }.fold(
            onSuccess = { address ->
                _state.value = OwnLinkState(exists = true)
                if (wanted) ready.send(address)
            },
            onFailure = ::refused,
        )
    }

    fun turnOff(listId: String) = whenFree(OwnLinkState(turningOff = true)) {
        links.turnOff(listId).fold(onSuccess = { _state.value = OwnLinkState(turnedOff = true) }, onFailure = ::refused)
    }

    private fun whenFree(busy: OwnLinkState, action: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.update { busy.copy(exists = it.exists, showsAnother = it.showsAnother) }
        scope.launch { action() }
    }

    private fun refused(error: Throwable) =
        _state.update { OwnLinkState(exists = it.exists, showsAnother = it.showsAnother, refusal = (error as? RankingLinkRefused)?.reason ?: RankingLinkRefusal.Failed) }
}

/** [link] as one screen's Share uses it. */
class OwnLinkActions(
    val link: OwnRankingLink,
    val signedIn: Boolean,
    val onOpened: () -> Unit,
    val onShare: () -> Unit,
    val onTurnOff: () -> Unit,
    val onSignIn: () -> Unit,
)
