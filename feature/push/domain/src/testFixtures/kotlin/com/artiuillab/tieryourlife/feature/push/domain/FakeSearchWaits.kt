package com.artiuillab.tieryourlife.feature.push.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class FakeSearchWaits(var answer: WaitAnswer = WaitAnswer.Waiting) : SearchWaits {
    private val keys = MutableStateFlow(emptySet<String>())
    override val waiting: StateFlow<Set<String>> = keys
    val asked = mutableListOf<String>()

    override suspend fun load() = Unit

    override suspend fun wait(query: String): WaitAnswer {
        asked += query
        if (answer == WaitAnswer.Waiting) keys.value += SearchWaits.key(query)
        return answer
    }

    override suspend fun cancel(query: String): Boolean {
        keys.value -= SearchWaits.key(query)
        return true
    }
}
