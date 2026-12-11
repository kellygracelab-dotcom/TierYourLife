package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.feature.push.domain.PushChannel
import com.artiuillab.tieryourlife.feature.push.domain.PushSettings
import com.artiuillab.tieryourlife.feature.push.domain.PushState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * The owner's card in Admin, «Get notified when lists wait for you» (П5):
 * shown while «Waiting for you» cannot reach this phone, until it can or
 * until «Not now». Never anyone else's: only the owner is sent it.
 */
@HiltViewModel
class AdminAskViewModel @Inject constructor(private val push: PushSettings) : ViewModel() {

    private val dismissed = MutableStateFlow(push.adminAskDismissed)

    val asking: StateFlow<Boolean> = combine(push.state, dismissed, ::asks)
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Switches Admin on in the app; true when the system still stands in the way, which only the system can change. */
    fun turnOn(): Boolean {
        push.choose(PushChannel.Admin, true)
        val state = push.state.value
        return !state.allowed || PushChannel.Admin in state.blocked
    }

    /** The system lets the app notify, but this one channel was turned off there. */
    fun blockedHere(): Boolean = push.state.value.let { it.allowed && PushChannel.Admin in it.blocked }

    fun notNow() {
        push.dismissAdminAsk()
        dismissed.value = true
    }

    fun recheck() = push.recheck()

    companion object {
        fun asks(state: PushState, notNow: Boolean): Boolean = state.owner && !notNow && !state.on(PushChannel.Admin)
    }
}
