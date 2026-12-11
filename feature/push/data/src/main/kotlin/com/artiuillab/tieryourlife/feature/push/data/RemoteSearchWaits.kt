package com.artiuillab.tieryourlife.feature.push.data

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.feature.push.data.remote.PushApi
import com.artiuillab.tieryourlife.feature.push.data.remote.SearchCancelDto
import com.artiuillab.tieryourlife.feature.push.data.remote.SearchWaitDto
import com.artiuillab.tieryourlife.feature.push.domain.SearchWaits
import com.artiuillab.tieryourlife.feature.push.domain.WaitAnswer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import retrofit2.HttpException
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RemoteSearchWaits @Inject constructor(
    private val api: PushApi,
    private val preferences: AppPreferences,
) : SearchWaits {

    private val keys = MutableStateFlow(emptySet<String>())
    override val waiting: StateFlow<Set<String>> = keys.asStateFlow()
    private var loaded = false

    override suspend fun load() {
        if (loaded) return
        runSuspendCatching { api.waits() }.onSuccess { answer ->
            loaded = true
            keys.value = answer.waiting.map { SearchWaits.key(it.q) }.toSet()
        }
    }

    override suspend fun wait(query: String): WaitAnswer {
        val lang = pushLanguage(preferences.languageTag(), Locale.getDefault())
        return runSuspendCatching { api.waitFor(SearchWaitDto(q = query.trim(), lang = lang)) }.fold(
            onSuccess = {
                keys.value += SearchWaits.key(query)
                WaitAnswer.Waiting
            },
            onFailure = { refused ->
                when ((refused as? HttpException)?.code()) {
                    HTTP_TOO_MANY -> WaitAnswer.TooMany
                    HTTP_BAD_REQUEST -> WaitAnswer.NotKept
                    else -> WaitAnswer.Failed
                }
            },
        )
    }

    override suspend fun cancel(query: String): Boolean {
        val answer = runSuspendCatching { api.stopWaiting(SearchCancelDto(query.trim())) }
        // None to cancel is what was wanted.
        val gone = answer.isSuccess || (answer.exceptionOrNull() as? HttpException)?.code() == HTTP_NOT_FOUND
        if (gone) keys.value -= SearchWaits.key(query)
        return gone
    }

    private companion object {
        const val HTTP_BAD_REQUEST = 400
        const val HTTP_NOT_FOUND = 404
        const val HTTP_TOO_MANY = 429
    }
}
