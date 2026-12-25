package com.artiuillab.tieryourlife.feature.push.data

import android.content.Context
import android.content.Intent
import com.artiuillab.tieryourlife.feature.push.domain.PushOpen

/**
 * Brings the app forward, or starts it, and tells it where to go. As the
 * launcher starts it, so its icon afterwards returns to this same task.
 */
fun PushOpen.launchIntent(context: Context): Intent? {
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    toExtras().forEach { (key, value) -> launch.putExtra(key, value) }
    return launch
}
