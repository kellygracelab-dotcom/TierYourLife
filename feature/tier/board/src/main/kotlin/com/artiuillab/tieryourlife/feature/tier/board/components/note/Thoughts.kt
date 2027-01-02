package com.artiuillab.tieryourlife.feature.tier.board.components.note

import androidx.compose.runtime.Immutable
import com.artiuillab.tieryourlife.feature.community.domain.model.ListNotes
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem

/** Who reads the words on one's own published list, and what is on its way to change that. */
@Immutable
data class ThoughtsState(
    /** As the server last said; null while the list is not out, or nobody could ask yet. */
    val notes: ListNotes? = null,
    /** The words alone give Update something to send. */
    val behind: Boolean = false,
    /** What the switch is being turned to, until the server says so. */
    val turning: Boolean? = null,
    val trouble: ThoughtsTrouble? = null,
    val card: CardChange? = null,
    val ask: ThoughtsAsk? = null,
)

enum class ThoughtsTrouble {
    NotSaved,

    /** Turning it off failed: others still read them. */
    StillShown,

    /** Another device chose meanwhile; what stands now is that. */
    ChangedElsewhere,
}

/** One card being hidden or shown again; [trouble] once that did not work. */
@Immutable
data class CardChange(val card: String, val hiding: Boolean, val trouble: ThoughtsTrouble? = null)

/** The question before an Update that would show words nobody has read yet. */
@Immutable
data class ThoughtsAsk(
    val kind: Kind,
    val cards: List<TierItem>,
    val busy: Boolean = false,
    val failed: Boolean = false,
) {
    enum class Kind {
        /** Shown already, and some are new. */
        New,

        /** Out with words on its cards, and never asked before. */
        First,

        /** Show to others, on a card's own page: nobody has tapped Update, so it says that the list updates. */
        FromCard,
    }
}

interface ThoughtsCalls {
    fun turn(on: Boolean)
    fun hide(card: TierItem)
    fun showAgain(card: TierItem)

    /** Asks first: it is for the whole list, and updates it. */
    fun showOthers(card: TierItem)
    fun answer(show: Boolean)
    fun closeAsk()
}

/** What the screens of one's own board are given of it. */
@Immutable
class Thoughts(val state: ThoughtsState, val calls: ThoughtsCalls)
