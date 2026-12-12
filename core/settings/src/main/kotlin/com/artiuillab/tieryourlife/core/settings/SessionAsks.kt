package com.artiuillab.tieryourlife.core.settings

import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * One ask a session (Marketing, 12.12): Play's review card or the notifications card after a publish or a
 * game, never both in one sitting; the other waits for a finished list on another day. Counted when asked:
 * the app never learns whether Play showed its card. A save or a publish that failed in this session asks
 * for no review at all.
 */
interface SessionAsks {
    /** Nothing asked in this session, nor earlier today. */
    fun mayAsk(): Boolean

    fun asked()

    /** A save or a publish failed: no review in this session. */
    fun troubled()

    /** No save or publish failed in this session. */
    fun calm(): Boolean

    object None : SessionAsks {
        override fun mayAsk() = true

        override fun asked() = Unit

        override fun troubled() = Unit

        override fun calm() = true
    }
}

@Singleton
class DailySessionAsks(
    private val preferences: AppPreferences,
    private val today: () -> Long,
) : SessionAsks {

    @Inject
    constructor(preferences: AppPreferences) : this(preferences, { LocalDate.now().toEpochDay() })

    @Volatile
    private var askedNow = false

    @Volatile
    private var trouble = false

    override fun mayAsk(): Boolean = !askedNow && preferences.lastAskDay() != today()

    override fun asked() {
        askedNow = true
        preferences.setLastAskDay(today())
    }

    override fun troubled() {
        trouble = true
    }

    override fun calm(): Boolean = !trouble
}
