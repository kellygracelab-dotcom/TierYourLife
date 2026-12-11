package com.artiuillab.tieryourlife.feature.push.domain

import kotlinx.coroutines.flow.StateFlow

/** How this phone takes notifications now: the system's word, and each channel as the person left it. */
data class PushState(
    /** The system lets the app notify at all (Android 13 asks; earlier ones can be turned off). */
    val allowed: Boolean = false,
    /** The server said this phone's account is the owner's: only then is there an Admin channel. */
    val owner: Boolean = false,
    /** Switched on in the app's own settings. */
    val chosen: Set<PushChannel> = PushChannel.entries.toSet(),
    /** Turned off for this channel in the system's settings. */
    val blocked: Set<PushChannel> = emptySet(),
) {
    /** What the server is told: on only when the app, the channel and the system all let it through. */
    fun on(channel: PushChannel): Boolean =
        allowed && channel in chosen && channel !in blocked && (channel != PushChannel.Admin || owner)
}

interface PushSettings {
    val state: StateFlow<PushState>

    fun choose(channel: PushChannel, on: Boolean)

    /** Reads the system's switches again: they change outside the app. */
    fun recheck()

    /** The owner said «Not now» to being asked in Admin: Admin asks no more. */
    val adminAskDismissed: Boolean
    fun dismissAdminAsk()

    /** «Not now» to the line in «Your list is live»: it is not offered again. */
    val newsAskDismissed: Boolean
    fun dismissNewsAsk()
}
