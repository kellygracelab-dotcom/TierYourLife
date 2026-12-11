package com.artiuillab.tieryourlife.feature.push.data

import android.content.Context
import androidx.core.content.edit
import com.artiuillab.tieryourlife.feature.push.domain.PushChannel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** The app's own switches, and whose account the server last called the owner's on this phone. */
@Singleton
class PushPreferences @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("push", Context.MODE_PRIVATE)

    fun chosen(): Set<PushChannel> = PushChannel.entries.filter { prefs.getBoolean(it.key, true) }.toSet()

    fun choose(channel: PushChannel, on: Boolean) = prefs.edit { putBoolean(channel.key, on) }

    var ownerUid: String?
        get() = prefs.getString(OWNER, null)
        set(value) = prefs.edit { putString(OWNER, value) }

    var adminAskDismissed: Boolean
        get() = prefs.getBoolean(ADMIN_ASK, false)
        set(value) = prefs.edit { putBoolean(ADMIN_ASK, value) }

    /** Kept under the key of 11.12's line in «Your list is live»: a «Not now» there still counts. */
    var asksDismissed: Boolean
        get() = prefs.getBoolean(NEWS_ASK, false)
        set(value) = prefs.edit { putBoolean(NEWS_ASK, value) }

    var askShownDay: Long?
        get() = prefs.getLong(ASK_DAY, -1).takeIf { it >= 0 }
        set(value) = prefs.edit { putLong(ASK_DAY, value ?: -1) }

    var listsFinished: Int
        get() = prefs.getInt(FINISHED, 0)
        set(value) = prefs.edit { putInt(FINISHED, value) }

    private val PushChannel.key get() = "on.$id"

    private companion object {
        const val OWNER = "owner"
        const val ADMIN_ASK = "adminAskDismissed"
        const val NEWS_ASK = "newsAskDismissed"
        const val ASK_DAY = "askShownDay"
        const val FINISHED = "listsFinished"
    }
}
