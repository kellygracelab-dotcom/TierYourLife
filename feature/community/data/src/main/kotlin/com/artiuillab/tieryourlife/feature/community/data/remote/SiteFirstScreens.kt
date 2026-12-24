package com.artiuillab.tieryourlife.feature.community.data.remote

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.core.network.ProxyAddress
import com.artiuillab.tieryourlife.core.network.networkJson
import com.artiuillab.tieryourlife.core.settings.AppLinks
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedFeedDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedListSummaryDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.SectionDto
import com.artiuillab.tieryourlife.feature.community.data.repository.sectionsFrom
import com.artiuillab.tieryourlife.feature.community.data.repository.toSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.CommunityPage
import com.artiuillab.tieryourlife.feature.community.domain.model.SectionOrder
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityClock
import com.artiuillab.tieryourlife.feature.community.domain.repository.FirstScreen
import com.artiuillab.tieryourlife.feature.community.domain.repository.FirstScreens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The site's own first screen (TierYourLifeWeb homeFirst.ts), the same for every visitor and asked for with nothing
 * about this phone or person: the client is the pictures' one, never the proxy's, which carries both tokens.
 */
@Singleton
class SiteFirstScreens internal constructor(
    client: OkHttpClient,
    private val clock: CommunityClock,
    private val address: String?,
) : FirstScreens {

    // A checkout with no proxy, and the tests on the emulators, have no site to ask either.
    @Inject
    constructor(client: OkHttpClient, clock: CommunityClock) : this(client, clock, (AppLinks.SITE + PATH).takeIf { ProxyAddress.isConfigured })

    private val client = client.newBuilder().callTimeout(WAIT_SECONDS, TimeUnit.SECONDS).build()
    private val asking = Mutex()

    @Volatile
    private var kept: Pair<FirstScreen, Long>? = null

    override val ready: FirstScreen?
        get() = kept?.takeIf { (_, at) -> clock.nowMillis() - at < FRESH_FOR_MILLIS }?.first

    override suspend fun get(): FirstScreen? {
        if (address == null) return null
        return asking.withLock {
            ready ?: runSuspendCatching { ask(address) }
                .onFailure { Timber.i(it, "The first screen did not come") }
                .getOrNull()
                ?.also { kept = it to clock.nowMillis() }
        }
    }

    private suspend fun ask(address: String): FirstScreen = runInterruptible(Dispatchers.IO) {
        client.newCall(Request.Builder().url(address).build()).execute().use { answer ->
            if (!answer.isSuccessful) throw IOException("The first screen answered ${answer.code}")
            val body = answer.body?.string() ?: throw IOException("The first screen came empty")
            networkJson.decodeFromString(FirstScreenDto.serializer(), body).toDomain()
        }
    }

    private companion object {
        const val PATH = "/api/home"
        const val WAIT_SECONDS = 15L

        /** Older, and the tab asks again rather than open on lists that may be gone. */
        const val FRESH_FOR_MILLIS = 10 * 60 * 1000L
    }
}

@Serializable
internal data class FirstScreenDto(
    val sections: List<SectionDto> = emptyList(),
    val fresh: List<PublishedListSummaryDto> = emptyList(),
    val popular: PublishedFeedDto,
    val at: Long = 0L,
)

/** The sections come unordered; the site orders them by the same rule before it draws them. */
internal fun FirstScreenDto.toDomain() = FirstScreen(
    sections = SectionOrder.arrange(sectionsFrom(sections)),
    fresh = fresh.map { it.toSummary() },
    popular = CommunityPage(lists = popular.lists.map { it.toSummary() }, nextCursor = popular.nextCursor),
    atMillis = at,
)
