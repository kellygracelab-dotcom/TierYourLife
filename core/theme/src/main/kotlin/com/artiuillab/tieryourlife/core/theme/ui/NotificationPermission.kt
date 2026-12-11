package com.artiuillab.tieryourlife.core.theme.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit

/**
 * Turning notifications on from inside the app: Android 13 asks once in its
 * own dialog; refused, or on an older phone, the system's page for the app
 * is the only way, and the app opens it. [onDone] runs after either.
 */
@Composable
fun rememberTurnOnNotifications(onDone: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) context.openNotificationSettings(null)
        onDone()
    }
    return {
        if (context.needsAsking()) {
            context.markAsked()
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            context.openNotificationSettings(null)
            onDone()
        }
    }
}

/**
 * Asks Android 13 for notifications where it has not been asked yet, and
 * tells [onResult] whether the app may notify now; an older phone, or one
 * that already answered, is not asked again. [onAsked] runs as the system's dialog is called.
 */
@Composable
fun rememberNotificationPermission(onAsked: () -> Unit = {}, onResult: (Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onResult(granted && NotificationManagerCompat.from(context).areNotificationsEnabled())
    }
    return {
        if (context.needsAsking()) {
            context.markAsked()
            onAsked()
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onResult(NotificationManagerCompat.from(context).areNotificationsEnabled())
        }
    }
}

/** How the system answered our own card's Turn on. */
enum class NotificationAnswer {
    Granted,
    Refused,

    /** Refused twice before, the system shows no dialog any more: its settings page was opened instead. */
    Settings,
}

/**
 * Turn on in our own card (Design's brief of 12.12): Android 13's dialog while
 * it will still show; once it is refused for good, the system's page for the app.
 */
@Composable
fun rememberAskNotifications(onAnswer: (NotificationAnswer) -> Unit): () -> Unit {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onAnswer(if (granted) NotificationAnswer.Granted else NotificationAnswer.Refused)
    }
    return {
        when {
            !context.needsAsking() -> onAnswer(NotificationAnswer.Granted)
            context.refusedForGood() -> {
                context.openNotificationSettings(null)
                onAnswer(NotificationAnswer.Settings)
            }
            else -> {
                context.markAsked()
                ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
private fun Context.needsAsking(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
    ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

private fun Context.askedBefore(): Boolean = getSharedPreferences(PERMISSION_PREFS, Context.MODE_PRIVATE).getBoolean(ASKED, false)

private fun Context.markAsked() = getSharedPreferences(PERMISSION_PREFS, Context.MODE_PRIVATE).edit { putBoolean(ASKED, true) }

/** Asked before, and the system no longer explains first: a second no, after which its dialog does not show. */
private fun Context.refusedForGood(): Boolean {
    val activity = findActivity() ?: return false
    return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        askedBefore() &&
        !activity.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private const val PERMISSION_PREFS = "notification_permission"
private const val ASKED = "asked"

/** The system's page for the app's notifications, or for one channel of them. */
fun Context.openNotificationSettings(channelId: String?) {
    val intent = if (channelId != null) {
        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
    } else {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
    }
    runCatching { startActivity(intent.putExtra(Settings.EXTRA_APP_PACKAGE, packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
