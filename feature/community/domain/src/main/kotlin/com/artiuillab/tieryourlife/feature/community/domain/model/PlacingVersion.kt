package com.artiuillab.tieryourlife.feature.community.domain.model

/** Which of one's own placings of a list: a link follows the one it was last shared from, and no other. */
sealed interface PlacingVersion {

    /** A copy among one's lists, by its board's uid, wherever it is shown. */
    data class Copy(val uid: String) : PlacingVersion

    /**
     * Placed on the list's own page and not saved. One begun anew has another [id]: its first move would otherwise
     * take the place of what was shared. [besideCopy]: there is a saved copy as well.
     */
    data class Draft(val id: String = "", val besideCopy: Boolean = false) : PlacingVersion
}
