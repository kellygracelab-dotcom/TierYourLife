package com.artiuillab.tieryourlife.feature.push.data

import com.artiuillab.tieryourlife.feature.push.domain.PushMessage
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/** Every push is data only: nothing shows unless the app draws it. */
@AndroidEntryPoint
class TierYourLifeMessaging : FirebaseMessagingService() {

    @Inject
    lateinit var registrar: PushRegistrar

    @Inject
    lateinit var notifier: PushNotifier

    override fun onNewToken(token: String) {
        registrar.tokenChanged()
    }

    // Already off the main thread, with a few seconds to finish: the owner check may ask the server.
    override fun onMessageReceived(message: RemoteMessage) {
        val push = PushMessage.of(message.data) ?: return
        runBlocking { withTimeoutOrNull(SHOWING_MILLIS) { notifier.show(push) } }
    }

    private companion object {
        const val SHOWING_MILLIS = 8_000L
    }
}
