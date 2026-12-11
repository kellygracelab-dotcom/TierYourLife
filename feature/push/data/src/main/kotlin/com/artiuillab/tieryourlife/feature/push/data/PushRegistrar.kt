package com.artiuillab.tieryourlife.feature.push.data

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.repository.BeforeSignOut
import com.artiuillab.tieryourlife.feature.push.data.remote.ForgetTokenDto
import com.artiuillab.tieryourlife.feature.push.data.remote.PushApi
import com.artiuillab.tieryourlife.feature.push.data.remote.PushChannelsDto
import com.artiuillab.tieryourlife.feature.push.data.remote.PushTokenDto
import com.artiuillab.tieryourlife.feature.push.domain.PushChannel
import com.artiuillab.tieryourlife.feature.push.domain.PushState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tells the server which account this phone belongs to, and what it may be
 * sent: at start, with a new token, on every sign-in or switch, and when a
 * channel or the language changes. Lets go of the phone as an account signs
 * out, while its requests still go as that account.
 */
@Singleton
class PushRegistrar @Inject constructor(
    private val api: PushApi,
    private val tokens: PushTokens,
    private val accounts: AccountRepository,
    private val settings: AndroidPushSettings,
    private val channels: NotificationChannels,
    private val notifier: PushNotifier,
    private val preferences: AppPreferences,
) : BeforeSignOut {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sending = Mutex()

    /** What the server last heard, so coming back to the app sends nothing when nothing changed. */
    private var told: PushTokenDto? = null
    private var toldFor: String? = null

    fun start() {
        channels.ensureShared()
        scope.launch {
            combine(accounts.account.map { it.uid }.distinctUntilChanged(), settings.state) { uid, _ -> uid }
                .collect { uid ->
                    // Another account: whatever the last one was, its Admin goes until the server says otherwise.
                    if (uid != settings.ownerUidOrNull()) {
                        notifier.takeDownAdmin()
                        settings.ownerIs(null)
                    }
                    register()
                }
        }
    }

    /** The app came to the front: the system's switches and the language may have changed meanwhile. */
    fun onForeground() {
        settings.recheck()
        scope.launch { register() }
    }

    fun tokenChanged() {
        scope.launch { register(again = true) }
    }

    suspend fun register(again: Boolean = false) = sending.withLock {
        val token = tokens.current() ?: return@withLock
        val uid = accounts.current().uid
        val request = PushTokenDto(token = token, lang = pushLanguage(preferences.languageTag(), Locale.getDefault()), channels = settings.state.value.toDto())
        if (!again && request == told && uid == toldFor) return@withLock
        runSuspendCatching { api.register(request) }
            .onSuccess { answer ->
                told = request
                toldFor = uid
                // Changing the owner changes the Admin channel, which comes back here and tells the server.
                if (answer.admin != settings.state.value.owner) settings.ownerIs(if (answer.admin) uid else null)
            }
            .onFailure { Timber.i(it, "The phone is registered for pushes next time") }
    }

    override suspend fun run() {
        sending.withLock {
            tokens.current()?.let { token -> runSuspendCatching { api.forget(ForgetTokenDto(token)) } }
            told = null
            toldFor = null
        }
        notifier.takeDownAdmin()
        settings.ownerIs(null)
    }

    private fun PushState.toDto() = PushChannelsDto(
        admin = on(PushChannel.Admin),
        askedFor = on(PushChannel.AskedFor),
        news = on(PushChannel.News),
    )
}
