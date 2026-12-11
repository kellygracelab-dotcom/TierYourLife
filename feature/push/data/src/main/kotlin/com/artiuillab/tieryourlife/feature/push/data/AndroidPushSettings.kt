package com.artiuillab.tieryourlife.feature.push.data

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.push.domain.PushChannel
import com.artiuillab.tieryourlife.feature.push.domain.PushSettings
import com.artiuillab.tieryourlife.feature.push.domain.PushState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidPushSettings @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: PushPreferences,
    private val channels: NotificationChannels,
    private val accounts: AccountRepository,
) : PushSettings {

    private val current = MutableStateFlow(read())
    override val state: StateFlow<PushState> = current.asStateFlow()

    override fun choose(channel: PushChannel, on: Boolean) {
        prefs.choose(channel, on)
        recheck()
    }

    override fun recheck() {
        current.value = read()
    }

    override val adminAskDismissed: Boolean get() = prefs.adminAskDismissed

    override fun dismissAdminAsk() {
        prefs.adminAskDismissed = true
    }

    override val newsAskDismissed: Boolean get() = prefs.newsAskDismissed

    override fun dismissNewsAsk() {
        prefs.newsAskDismissed = true
    }

    /** The server's answer for the account signed in now: only the owner's phone gets an Admin channel. */
    fun ownerIs(uid: String?) {
        prefs.ownerUid = uid
        channels.ensureAdmin(owner = uid != null)
        recheck()
    }

    fun ownerUidOrNull(): String? = prefs.ownerUid

    /** The owner is the account the server named, and only while it is the one signed in. */
    fun ownerSignedIn(): Boolean = prefs.ownerUid?.let { it == accounts.current().uid } == true

    private fun read() = PushState(
        allowed = NotificationManagerCompat.from(context).areNotificationsEnabled(),
        owner = ownerSignedIn(),
        chosen = prefs.chosen(),
        blocked = PushChannel.entries.filter(channels::blocked).toSet(),
    )
}

internal val Account.uid: String? get() = (this as? Account.SignedIn)?.uid
