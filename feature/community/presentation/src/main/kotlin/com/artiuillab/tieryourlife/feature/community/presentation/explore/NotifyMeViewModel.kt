package com.artiuillab.tieryourlife.feature.community.presentation.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.core.usage.PushAskMoment
import com.artiuillab.tieryourlife.core.usage.PushAskStep
import com.artiuillab.tieryourlife.core.usage.Usage
import com.artiuillab.tieryourlife.core.usage.UsageFeature
import com.artiuillab.tieryourlife.feature.push.domain.PushChannel
import com.artiuillab.tieryourlife.feature.push.domain.PushSettings
import com.artiuillab.tieryourlife.feature.push.domain.SearchWaits
import com.artiuillab.tieryourlife.feature.push.domain.WaitAnswer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What went wrong with the last «Notify me», and for which search. */
data class NotifyProblem(val query: String, val kind: Kind) {
    enum class Kind { Off, TooMany, NotKept, Failed }
}

/**
 * «Notify me when it's made» under an empty search (П4). The person's own
 * press is the consent: it switches «Lists you asked for» on in the app; the
 * system's switch is asked for right there, and a refusal is said plainly.
 */
@HiltViewModel
class NotifyMeViewModel @Inject constructor(
    private val waits: SearchWaits,
    private val push: PushSettings,
    private val usage: Usage = Usage.None,
) : ViewModel() {

    /** The system's dialog is up: its answer is counted as this moment's yes or no. */
    private var dialogUp = false

    val waiting: StateFlow<Set<String>> = waits.waiting

    private val _problem = MutableStateFlow<NotifyProblem?>(null)
    val problem: StateFlow<NotifyProblem?> = _problem.asStateFlow()

    init {
        viewModelScope.launch { waits.load() }
    }

    /** «Notify me» pressed: the moment's Turn on, in Backend's names of 12.12. */
    fun pressed() = count(PushAskStep.TurnOn)

    /** The system's dialog was called. */
    fun asked() {
        dialogUp = true
        count(PushAskStep.Shown)
    }

    /** After the system's answer: [allowed] is whether the app may notify now. */
    fun notify(query: String, allowed: Boolean) {
        if (dialogUp) {
            dialogUp = false
            count(if (allowed) PushAskStep.Granted else PushAskStep.NotNow)
        }
        push.recheck()
        if (!allowed || PushChannel.AskedFor in push.state.value.blocked) {
            _problem.value = NotifyProblem(query, NotifyProblem.Kind.Off)
            return
        }
        if (PushChannel.AskedFor !in push.state.value.chosen) push.choose(PushChannel.AskedFor, true)
        _problem.value = null
        viewModelScope.launch {
            _problem.value = when (waits.wait(query)) {
                WaitAnswer.Waiting -> null
                WaitAnswer.TooMany -> NotifyProblem(query, NotifyProblem.Kind.TooMany)
                WaitAnswer.NotKept -> NotifyProblem(query, NotifyProblem.Kind.NotKept)
                WaitAnswer.Failed -> NotifyProblem(query, NotifyProblem.Kind.Failed)
            }
        }
    }

    fun cancel(query: String) {
        viewModelScope.launch {
            _problem.value = if (waits.cancel(query)) null else NotifyProblem(query, NotifyProblem.Kind.Failed)
        }
    }

    private fun count(step: PushAskStep) = usage.count(UsageFeature.pushAsk(PushAskMoment.Search, step))

    /** Off for the one channel in the system's settings: its own page rather than the app's. */
    fun blockedChannel(): String? = PushChannel.AskedFor.id.takeIf { push.state.value.allowed && PushChannel.AskedFor in push.state.value.blocked }
}
