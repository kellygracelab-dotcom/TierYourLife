package com.artiuillab.tieryourlife.feature.push.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class FakePushSettings(initial: PushState = PushState(allowed = true)) : PushSettings {
    val states = MutableStateFlow(initial)
    override val state: StateFlow<PushState> = states
    var rechecked = 0
        private set
    override var adminAskDismissed = false
        private set

    override fun choose(channel: PushChannel, on: Boolean) {
        states.value = states.value.copy(chosen = if (on) states.value.chosen + channel else states.value.chosen - channel)
    }

    override fun recheck() {
        rechecked++
    }

    override fun dismissAdminAsk() {
        adminAskDismissed = true
    }

    override var newsAskDismissed = false
        private set

    override fun dismissNewsAsk() {
        newsAskDismissed = true
    }
}
