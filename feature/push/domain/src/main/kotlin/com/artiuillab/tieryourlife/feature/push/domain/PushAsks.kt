package com.artiuillab.tieryourlife.feature.push.domain

/** The two places the app asks for notifications on its own (Design's brief of 12.12, moments 2 and 3). */
enum class AskMoment {
    /** «Your list is live». */
    Published,

    /** A game's «Your ranking is ready». */
    Result,
}

/** What the cards have seen on this phone so far. */
data class AskRecord(
    /** «Not now» to either card, or no in the system's dialog after Turn on. */
    val dismissed: Boolean = false,
    /** The day either card last stood, counted in days since 1970. */
    val lastShownDay: Long? = null,
    /** Games played to their result and boards ranked by hand to the last card. */
    val finished: Int = 0,
    val installDay: Long = 0,
)

/**
 * When our own card may ask: only on Android 13 and later, and only while the
 * permission is missing; never after «Not now» or a refusal; at most one card
 * a day. A result asks from the second finished list, or from the first one
 * on any day after the install day. The person's own «Notify me» is never held back.
 */
interface PushAsks {
    /** A game reached its result, or a list was finished by hand: once a visit, by the review card's rule. */
    fun listFinished()

    /** True when the card may stand at [moment] now; it then counts as today's card. */
    fun take(moment: AskMoment): Boolean

    fun dismiss()

    object None : PushAsks {
        override fun listFinished() = Unit

        override fun take(moment: AskMoment) = false

        override fun dismiss() = Unit
    }

    companion object {
        private const val ENOUGH_FINISHED = 2

        fun offered(moment: AskMoment, record: AskRecord, today: Long, systemMayAsk: Boolean): Boolean =
            systemMayAsk &&
                !record.dismissed &&
                record.lastShownDay != today &&
                (
                    moment == AskMoment.Published ||
                        record.finished >= ENOUGH_FINISHED ||
                        (record.finished >= 1 && today > record.installDay)
                    )
    }
}
