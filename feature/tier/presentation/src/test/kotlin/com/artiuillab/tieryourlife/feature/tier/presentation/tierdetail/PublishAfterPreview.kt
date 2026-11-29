package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import com.artiuillab.tieryourlife.core.testing.firstWithin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A new publication is sent only after the server's preview has been explicitly accepted. */
internal suspend fun TierDetailViewModel.publishAfterPreview() {
    // On the main thread, as the screen calls it: from the test's thread its
    // writes raced the main thread's and now and then lost "busy".
    withContext(Dispatchers.Main) { setPublic(true) }
    publicationState.firstWithin { !it.busy }
    if (publicationState.value.preview != null) {
        withContext(Dispatchers.Main) { confirmPublication() }
        publicationState.firstWithin { !it.busy }
    }
}
