package com.artiuillab.tieryourlife.feature.tier.presentation.tierlists

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * From a sign-in until the account has answered with its lists: an empty Your
 * lists is then "not here yet", not "none", and the newcomer's screen would
 * tell somebody their lists are gone. Never for good: past [GIVE_UP_MS]
 * without an answer, [onGivenUp] ends it.
 */
internal class FirstLists(private val scope: CoroutineScope, private val onGivenUp: suspend (account: String) -> Unit) {

    private var expectedOf: String? = null
    private var givingUp: Job? = null

    fun expect(account: String) {
        expectedOf = account
        givingUp?.cancel()
        givingUp = scope.launch {
            delay(GIVE_UP_MS)
            if (expected(account)) onGivenUp(account)
        }
    }

    fun expected(account: String?): Boolean = account != null && account == expectedOf

    fun over() {
        expectedOf = null
    }

    internal companion object {
        const val GIVE_UP_MS = 20_000L
    }
}
