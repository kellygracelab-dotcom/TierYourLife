package com.artiuillab.tieryourlife.feature.push.data

import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/** This phone's FCM token; null while Play services cannot give one. */
fun interface PushTokens {
    suspend fun current(): String?
}

class FirebasePushTokens @Inject constructor() : PushTokens {
    override suspend fun current(): String? = runCatching { FirebaseMessaging.getInstance().token.await() }.getOrNull()
}
