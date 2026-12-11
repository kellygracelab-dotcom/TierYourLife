package com.artiuillab.tieryourlife.feature.push.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** How the system answered Turn on. */
enum class SystemAnswer {
    Granted,
    Refused,

    /** It no longer shows its dialog, so its settings page was opened instead. */
    Settings,
}

/** One step of a card, for the Usage counts. */
enum class AskStep {
    Shown,
    TurnOn,
    Granted,
    NotNow,
}

/**
 * One card asking for notifications, from being offered to its answer. Turn on
 * switches «New lists and updates» on in the app; the screen then asks the system.
 */
class AskCard(
    private val moment: AskMoment,
    private val asks: PushAsks,
    private val push: PushSettings,
    private val count: (AskStep) -> Unit,
) {
    private val shown = MutableStateFlow(false)
    val showing: StateFlow<Boolean> = shown.asStateFlow()

    private val granted = MutableStateFlow(0)

    /** Grows by one each time the permission came from this card: the screen says «Notifications on». */
    val grants: StateFlow<Int> = granted.asStateFlow()

    private var inSettings = false

    /** The screen came up: the card stands when the rules let it. */
    fun offer() {
        if (!shown.value && asks.take(moment)) {
            shown.value = true
            count(AskStep.Shown)
        }
    }

    fun turnOn() {
        count(AskStep.TurnOn)
        push.choose(PushChannel.News, true)
        shown.value = false
    }

    fun notNow() {
        count(AskStep.NotNow)
        asks.dismiss()
        shown.value = false
    }

    fun answered(answer: SystemAnswer) {
        push.recheck()
        when (answer) {
            SystemAnswer.Granted -> grant()
            SystemAnswer.Refused -> asks.dismiss()
            SystemAnswer.Settings -> inSettings = true
        }
    }

    /** Back from the system's settings: a yes there counts as well. */
    fun resumed() {
        if (!inSettings) return
        push.recheck()
        if (push.state.value.allowed) {
            inSettings = false
            grant()
        }
    }

    private fun grant() {
        count(AskStep.Granted)
        granted.value++
    }
}
