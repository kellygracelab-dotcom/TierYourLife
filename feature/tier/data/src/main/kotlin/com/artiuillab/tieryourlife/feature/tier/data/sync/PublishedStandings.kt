package com.artiuillab.tieryourlife.feature.tier.data.sync

import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateReview

/** What staff make of this account's lists, as a check of what it published says: what its boards show till the next. */
internal fun AppPreferences.rememberStandings(published: List<PublishedListSummary>) {
    setAwaitingApproval(published.filter { it.awaitingApproval }.mapTo(mutableSetOf()) { it.id })
    setUpdatesUnderReview(published.filter { it.updateReview == UpdateReview.Waiting }.mapTo(mutableSetOf()) { it.id })
    setRefusedUpdates(published.mapNotNull { list -> (list.updateReview as? UpdateReview.Refused)?.let { list.id to it.reason } }.toMap())
}
