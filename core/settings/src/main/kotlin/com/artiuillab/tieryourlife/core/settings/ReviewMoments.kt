package com.artiuillab.tieryourlife.core.settings

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.receiveAsFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * When to ask for Play's review card (Danylo 18.11, option B; the moment is Danylo's, 31.12): the first list
 * finished to the end, one's own or someone else's, from five cards; never in the first three minutes after
 * installing, once per install, and only where the screen changes, never from a button. Since 12.12 also
 * one ask a session with the notifications card, and none after a failed save or publish (SessionAsks).
 * A list put together card by card is finished when the person goes back from it (ListFinishing, 01.01).
 */
interface ReviewMoments {
    /** A list was just finished: by hand, as ListFinishing tells it, or a game's result closed back to the board. */
    fun listFinished(cards: Int)

    /** Whether [listFinished] would ask now: the notifications card gives way to it on the same list. */
    fun wouldAsk(cards: Int): Boolean = false

    /** Each item is the moment to ask; the activity asks Play. */
    val asks: Flow<Unit>

    object None : ReviewMoments {
        override fun listFinished(cards: Int) = Unit

        override val asks: Flow<Unit> = emptyFlow()
    }

    companion object {
        /** After the last card lands, a moment for the board's own "done" before Play's card. */
        const val FINISHED_PAUSE_MS = 1_000L
    }
}

@Singleton
class OnceReviewMoments internal constructor(
    private val preferences: AppPreferences,
    private val installedAt: () -> Long,
    private val now: () -> Long,
    private val offered: Boolean,
    private val session: SessionAsks = SessionAsks.None,
) : ReviewMoments {

    @Inject
    constructor(preferences: AppPreferences, @ApplicationContext context: Context, session: SessionAsks) : this(
        preferences = preferences,
        installedAt = { installTime(context) },
        now = System::currentTimeMillis,
        offered = Features.REVIEW_CARD_OFFERED,
        session = session,
    )

    private val pending = Channel<Unit>(Channel.CONFLATED)

    override val asks: Flow<Unit> = pending.receiveAsFlow()

    override fun listFinished(cards: Int) {
        if (!wouldAsk(cards)) return
        preferences.markReviewAsked()
        session.asked()
        pending.trySend(Unit)
    }

    override fun wouldAsk(cards: Int): Boolean =
        offered && cards >= MIN_CARDS && !preferences.reviewAsked() && momentCame()

    // Too soon is not "asked": the next finished list after the first three minutes counts. Nor after
    // something went wrong, nor twice in one sitting: then the next finished list on another day.
    private fun momentCame(): Boolean = now() - installedAt() >= FIRST_MINUTES_MS &&
        session.calm() &&
        session.mayAsk()

    companion object {
        const val MIN_CARDS = 5
        const val FIRST_MINUTES_MS = 3 * 60 * 1000L

        private fun installTime(context: Context): Long = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
        }.getOrDefault(0L)
    }
}
