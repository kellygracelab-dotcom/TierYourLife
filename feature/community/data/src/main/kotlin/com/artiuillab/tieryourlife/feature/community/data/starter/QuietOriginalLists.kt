package com.artiuillab.tieryourlife.feature.community.data.starter

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.feature.community.data.remote.api.CommunityApi
import com.artiuillab.tieryourlife.feature.community.data.repository.toDomain
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.repository.OpenedLists
import com.artiuillab.tieryourlife.feature.community.domain.repository.OriginalLists
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject

class QuietOriginalLists @Inject constructor(
    private val api: CommunityApi,
    private val opened: OpenedLists,
) : OriginalLists {

    override suspend fun now(id: String): PublishedList? = runSuspendCatching {
        withContext(Dispatchers.Default) { api.starter(id).toDomain() }
    }.onFailure { Timber.i(it, "Reading a copy's original failed") }.getOrNull()

    override suspend fun lastSeen(id: String): PublishedList? = withContext(Dispatchers.Default) { opened.read(id) }
}
