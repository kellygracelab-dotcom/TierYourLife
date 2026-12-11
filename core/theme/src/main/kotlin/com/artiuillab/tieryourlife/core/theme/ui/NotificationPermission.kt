package com.artiuillab.tieryourlife.core.theme.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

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
        val needsAsking = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsAsking) {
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
 * that already answered, is not asked again.
 */
@Composable
fun rememberNotificationPermission(onResult: (Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onResult(granted && NotificationManagerCompat.from(context).areNotificationsEnabled())
    }
    return {
        val needsAsking = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsAsking) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else onResult(NotificationManagerCompat.from(context).areNotificationsEnabled())
    }
}

/** The system's page for the app's notifications, or for one channel of them. */
fun Context.openNotificationSettings(channelId: String?) {
    val intent = if (channelId != null) {
        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
    } else {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
    }
    runCatching { startActivity(intent.putExtra(Settings.EXTRA_APP_PACKAGE, packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
