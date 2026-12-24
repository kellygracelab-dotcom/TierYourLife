package com.artiuillab.tieryourlife.feature.community.data.warmup

import com.artiuillab.tieryourlife.feature.community.domain.model.FeedKeys
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityFeedCache
import com.artiuillab.tieryourlife.feature.community.domain.repository.FirstScreens
import com.artiuillab.tieryourlife.feature.community.domain.repository.SectionCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Community made ready when the app starts, while nobody is waiting. The
 * sections list, which every screen that names a section draws from, fetches
 * the App Check token and wakes the function. A phone that has kept no lists
 * also asks for the first screen, which waits for neither.
 */
@Singleton
class CommunityWarmUp @Inject constructor(
    private val sections: SectionCatalog,
    private val feeds: CommunityFeedCache,
    private val first: FirstScreens,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun start() {
        scope.launch {
            if (feeds.read(FeedKeys.EXPLORE) == null) first.get()
        }
        scope.launch {
            sections.refresh().onFailure { Timber.i(it, "Warming the community up failed") }
        }
    }
}
