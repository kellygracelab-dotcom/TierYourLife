package com.artiuillab.tieryourlife.feature.push.data

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.artiuillab.tieryourlife.feature.community.domain.repository.AdminWaiting
import com.artiuillab.tieryourlife.feature.push.domain.PushChannel
import com.artiuillab.tieryourlife.feature.push.domain.PushMessage
import com.artiuillab.tieryourlife.feature.push.domain.PushOpen
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Draws a push in the phone's language. «Waiting for you» is one notification
 * under one tag, shown only to the owner signed in now, and is asked about
 * again before it shows: the server chose the phone, this is the second check.
 */
@Singleton
class PushNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: AndroidPushSettings,
    private val waiting: AdminWaiting,
) {
    private val manager get() = NotificationManagerCompat.from(context)

    suspend fun show(message: PushMessage) {
        when (message) {
            is PushMessage.AdminSummary -> summary(message)
            is PushMessage.FromUs -> post(
                tag = "news:${message.id}",
                channel = PushChannel.News,
                title = message.title,
                body = message.body,
                opens = message.opens,
            )
            is PushMessage.SearchReady -> post(
                tag = "made:${message.listId}",
                channel = PushChannel.AskedFor,
                title = message.title ?: context.getString(R.string.push_made_title, message.listTitle),
                body = message.body ?: context.getString(R.string.push_made_body),
                opens = PushOpen.PublishedList(message.listId),
            )
        }
    }

    fun takeDownAdmin() = manager.cancel(ADMIN_TAG, ADMIN_ID)

    private suspend fun summary(message: PushMessage.AdminSummary) {
        if (message.total == 0) return takeDownAdmin()
        if (!settings.ownerSignedIn()) return
        // The badge moves with the push; and if the server now says this is not the owner, nothing shows.
        val answer = waiting.refresh()
        if (answer.isSuccess && answer.getOrNull()?.owner != true) return
        val parts = listOf(
            R.plurals.push_waiting_approve to message.approval,
            R.plurals.push_waiting_updates to message.updates,
            R.plurals.push_waiting_reports to message.reports,
            R.plurals.push_waiting_proposals to message.proposals,
        ).filter { it.second > 0 }.map { (res, n) -> context.resources.getQuantityString(res, n, n) }
        post(
            tag = ADMIN_TAG,
            id = ADMIN_ID,
            channel = PushChannel.Admin,
            title = context.getString(R.string.push_waiting_title),
            body = parts.joinToString(" · "),
            opens = PushOpen.Admin(message.firstPane),
            quiet = true,
        )
    }

    private fun post(
        tag: String,
        channel: PushChannel,
        title: String,
        body: String,
        opens: PushOpen,
        id: Int = NOTIFICATION_ID,
        quiet: Boolean = false,
    ) {
        // Android 13 asks; before it, a phone with notifications off drops them by itself.
        val refused = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (refused) return
        val notification = NotificationCompat.Builder(context, channel.id)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.push_accent))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            // A growing number replaces the last without ringing again for each.
            .setOnlyAlertOnce(quiet)
            .setContentIntent(opening(tag, opens))
            .build()
        manager.notify(tag, id, notification)
    }

    private fun opening(tag: String, opens: PushOpen): PendingIntent? {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        opens.toExtras().forEach { (key, value) -> launch.putExtra(key, value) }
        return PendingIntent.getActivity(context, tag.hashCode(), launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private companion object {
        const val ADMIN_TAG = "admin-summary"
        const val ADMIN_ID = 1
        const val NOTIFICATION_ID = 2
    }
}
