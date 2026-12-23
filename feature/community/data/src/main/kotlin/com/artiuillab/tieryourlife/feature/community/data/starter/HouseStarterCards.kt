package com.artiuillab.tieryourlife.feature.community.data.starter

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.feature.community.data.cache.FeedCacheDao
import com.artiuillab.tieryourlife.feature.community.data.cache.FeedCacheEntity
import com.artiuillab.tieryourlife.feature.community.data.cache.decodeOpened
import com.artiuillab.tieryourlife.feature.community.data.cache.encodeOpened
import com.artiuillab.tieryourlife.feature.community.data.remote.api.CommunityApi
import com.artiuillab.tieryourlife.feature.community.data.repository.toDomain
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.repository.StarterCards
import com.artiuillab.tieryourlife.feature.community.domain.repository.StarterLists
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import timber.log.Timber
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Kept for a day beside the feeds, under a key of its own: the list's page keeps what a reader opened. */
@Singleton
class HouseStarterCards internal constructor(
    private val api: CommunityApi,
    private val dao: FeedCacheDao,
    private val now: () -> Long,
) : StarterCards {

    @Inject
    constructor(api: CommunityApi, dao: FeedCacheDao) : this(api, dao, System::currentTimeMillis)

    override suspend fun listFor(section: String): PublishedList? {
        val id = StarterLists.idFor(section) ?: return null
        return withContext(Dispatchers.Default) { kept(keyOf(id)) ?: fetched(id) }
    }

    private suspend fun kept(key: String): PublishedList? = runSuspendCatching {
        dao.get(key)?.takeIf { now() - it.fetchedAt in 0 until DAY }?.let { decodeOpened(it.json, me = null) }
    }.onFailure { Timber.w(it, "Reading the kept popular cards failed") }.getOrNull()

    private suspend fun fetched(id: String): PublishedList? = runSuspendCatching {
        api.starter(id).toDomain().takeIf { it.items.isNotEmpty() }?.also { list ->
            val at = now()
            dao.put(FeedCacheEntity(key = keyOf(id), json = encodeOpened(list, keptBy = null), fetchedAt = at, openedAt = at))
        }
    }.onFailure {
        Timber.w(it, "Reading the popular cards failed")
        // Taken down: a copy must not outlive it.
        if ((it as? HttpException)?.code() == NOT_FOUND) runSuspendCatching { dao.drop(keyOf(id)) }
    }.getOrNull()

    private companion object {
        val DAY = TimeUnit.DAYS.toMillis(1)
        const val NOT_FOUND = 404

        fun keyOf(id: String) = "starter:$id"
    }
}
