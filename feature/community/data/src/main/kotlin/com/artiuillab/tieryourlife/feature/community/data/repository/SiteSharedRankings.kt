package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.community.data.cache.KeptRankingLinks
import com.artiuillab.tieryourlife.feature.community.data.remote.api.RankingLinksApi
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedListDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.SharedRankingDto
import com.artiuillab.tieryourlife.feature.community.data.remote.proxyListId
import com.artiuillab.tieryourlife.feature.community.domain.model.LinkTurnedOff
import com.artiuillab.tieryourlife.feature.community.domain.model.NoSuchLink
import com.artiuillab.tieryourlife.feature.community.domain.model.SharedRanking
import com.artiuillab.tieryourlife.feature.community.domain.repository.SharedRankings
import retrofit2.HttpException
import timber.log.Timber
import java.net.HttpURLConnection.HTTP_GONE
import java.net.HttpURLConnection.HTTP_NOT_FOUND
import javax.inject.Inject

internal class SiteSharedRankings @Inject constructor(
    private val links: RankingLinksApi,
    private val kept: KeptRankingLinks,
    private val accounts: AccountRepository,
) : SharedRankings {

    override suspend fun open(code: String): Result<SharedRanking> {
        val answer = runSuspendCatching {
            val owner = (accounts.current() as? Account.SignedIn)?.recordKey
            links.open(code).let { it.toDomain(code, mine = it.yours || kept.holds(code, owner)) }
        }
        val refused = answer.exceptionOrNull() as? HttpException ?: return answer
        return Result.failure(refused.asLinkTrouble())
    }

    private fun HttpException.asLinkTrouble(): Throwable = when (code()) {
        HTTP_GONE -> LinkTurnedOff(proxyListId())
        HTTP_NOT_FOUND -> NoSuchLink()
        else -> also { Timber.w(it, "Opening a shared ranking failed") }
    }
}

internal fun SharedRankingDto.toDomain(code: String, mine: Boolean): SharedRanking {
    val list = PublishedListDto(
        id = listId,
        title = snapshot.title,
        authorName = snapshot.authorName,
        anonymous = snapshot.editorial,
        category = snapshot.category,
        itemCount = snapshot.items.size,
        tiers = snapshot.tiers,
        items = snapshot.items,
        translations = snapshot.translations,
        names = snapshot.names,
        language = snapshot.language,
    ).toDomain()
    val seen = mutableSetOf<Int>()
    fun once(places: List<Int>) = places.filter { it in list.items.indices && seen.add(it) }
    val placed = List(list.tiers.size) { once(rows.getOrNull(it).orEmpty()) }
    return SharedRanking(
        code = code,
        list = list,
        author = snapshot.authorName.takeUnless { snapshot.editorial },
        listAvailable = listAvailable,
        rows = placed,
        pool = once(poolOrder) + list.items.indices.filterNot { it in seen },
        hasOwnCards = ownCards > 0,
        mine = mine,
    )
}
