package com.artiuillab.tieryourlife.feature.community.domain.repository

import com.artiuillab.tieryourlife.feature.community.domain.model.CommunityPage
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.Section

/** Community's first screen as anybody sees it: nobody's follows, nobody's own lists. */
data class FirstScreen(
    val sections: List<Section>,
    val fresh: List<PublishedListSummary>,
    val popular: CommunityPage,
    val atMillis: Long,
)

/**
 * The first screen for a phone that has kept nothing yet. It needs no App Check and no account, so it is here
 * while those are still being fetched (Danylo, 24.12: five seconds of grey on the first launch).
 */
interface FirstScreens {
    /** Asked for once however many wait for it; null when it could not be had. */
    suspend fun get(): FirstScreen?

    /** The one already here, without waiting. */
    val ready: FirstScreen?
}
