package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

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
 * «Turn on notifications?» in «Your list is live» (П5): offered while news
 * from TierYourLife cannot reach the phone, until the person answers it.
 */
@HiltViewModel
class NewsAskViewModel @Inject constructor(private val push: PushSettings) : ViewModel() {

    private val answered = MutableStateFlow(push.newsAskDismissed)

    val asking: StateFlow<Boolean> = combine(push.state, answered, ::asks)
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Switches news on in the app; true when the system still stands in the way. */
    fun turnOn(): Boolean {
        push.choose(PushChannel.News, true)
        answer()
        val state = push.state.value
        return !state.allowed || PushChannel.News in state.blocked
    }

    fun notNow() = answer()

    fun recheck() = push.recheck()

    private fun answer() {
        push.dismissNewsAsk()
        answered.value = true
    }

    companion object {
        fun asks(state: PushState, answered: Boolean): Boolean = !answered && !state.on(PushChannel.News)
    }
}
