package com.artiuillab.tieryourlife.feature.push.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.content.getSystemService
import com.artiuillab.tieryourlife.feature.push.domain.PushChannel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The channels the system lists under the app. Lists you asked for and From
 * TierYourLife are everybody's; Admin exists only while the owner is signed in.
 */
@Singleton
class NotificationChannels @Inject constructor(@ApplicationContext private val context: Context) {

    private val manager get() = context.getSystemService<NotificationManager>()

    fun ensureShared() {
        manager?.createNotificationChannels(listOf(channel(PushChannel.AskedFor), channel(PushChannel.News)))
    }

    fun ensureAdmin(owner: Boolean) {
        if (owner) manager?.createNotificationChannel(channel(PushChannel.Admin)) else manager?.deleteNotificationChannel(PushChannel.Admin.id)
    }

    /** Turned off for this one channel in the system's settings. */
    fun blocked(channel: PushChannel): Boolean {
        val found = manager?.getNotificationChannel(channel.id) ?: return false
        return found.importance == NotificationManager.IMPORTANCE_NONE
    }

    private fun channel(channel: PushChannel) = NotificationChannel(
        channel.id,
        context.getString(channel.nameRes),
        NotificationManager.IMPORTANCE_DEFAULT,
    ).apply { description = context.getString(channel.aboutRes) }
}

internal val PushChannel.nameRes: Int
    get() = when (this) {
        PushChannel.Admin -> R.string.push_channel_admin
        PushChannel.AskedFor -> R.string.push_channel_asked_for
        PushChannel.News -> R.string.push_channel_news
    }

internal val PushChannel.aboutRes: Int
    get() = when (this) {
        PushChannel.Admin -> R.string.push_channel_admin_about
        PushChannel.AskedFor -> R.string.push_channel_asked_for_about
        PushChannel.News -> R.string.push_channel_news_about
    }
