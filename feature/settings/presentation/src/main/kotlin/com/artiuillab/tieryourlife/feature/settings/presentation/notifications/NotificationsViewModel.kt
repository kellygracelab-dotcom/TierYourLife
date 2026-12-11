package com.artiuillab.tieryourlife.feature.settings.presentation.notifications

import androidx.lifecycle.ViewModel
import com.artiuillab.tieryourlife.feature.push.domain.PushChannel
import com.artiuillab.tieryourlife.feature.push.domain.PushSettings
import com.artiuillab.tieryourlife.feature.push.domain.PushState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class NotificationsViewModel @Inject constructor(private val push: PushSettings) : ViewModel() {
    val state: StateFlow<PushState> = push.state

    fun choose(channel: PushChannel, on: Boolean) = push.choose(channel, on)

    /** Back from the system's settings, where the switches that matter most live. */
    fun recheck() = push.recheck()
}
