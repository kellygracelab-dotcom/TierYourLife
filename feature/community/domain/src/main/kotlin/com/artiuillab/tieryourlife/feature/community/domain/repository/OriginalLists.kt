package com.artiuillab.tieryourlife.feature.community.domain.repository

import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList

/** The lists copies were taken from, read for their words alone: nobody opens them by it. */
interface OriginalLists {

    /** As the server has it now; null when it is gone or cannot be reached. */
    suspend fun now(id: String): PublishedList?

    /** As this phone last saw it, with no request. */
    suspend fun lastSeen(id: String): PublishedList?
}
