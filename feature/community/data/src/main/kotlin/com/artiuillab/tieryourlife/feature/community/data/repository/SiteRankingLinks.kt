package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.core.network.ExpectedUser
import com.artiuillab.tieryourlife.core.settings.AppLinks
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.community.data.cache.KeptRankingLink
import com.artiuillab.tieryourlife.feature.community.data.cache.KeptRankingLinks
import com.artiuillab.tieryourlife.feature.community.data.remote.api.CommunityApi
import com.artiuillab.tieryourlife.feature.community.data.remote.api.RankingLinksApi
import com.artiuillab.tieryourlife.feature.community.data.remote.api.SharedCardsApi
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.ClaimTokenDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.LinkBodyDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.OwnCardsDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.SharedCardDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.SharedCardsDto
import com.artiuillab.tieryourlife.feature.community.data.remote.proxyCode
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishRefused
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinkRefusal
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinkRefused
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinks
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.sync.OwnPictures
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/** How long the site asks a second save within its two seconds to wait (429 BUSY). */
private const val BUSY_WAIT_MS = 2_000L

@Singleton
internal class SiteRankingLinks @Inject constructor(
    private val links: RankingLinksApi,
    private val sharedCards: SharedCardsApi,
    private val lists: CommunityApi,
    private val pictures: OwnPictures,
    private val kept: KeptRankingLinks,
    private val accounts: AccountRepository,
) : RankingLinks {

    private val oneAtATime = Mutex()

    private class Person(account: Account) {
        private val signedIn = account as? Account.SignedIn
        val key: String? = signedIn?.recordKey
        val isGuest: Boolean = signedIn == null

        /** The account the calls are for: one signed in meanwhile does not send them. */
        val expected: ExpectedUser? = signedIn?.uid?.let(::ExpectedUser)
    }

    override suspend fun has(listId: String): Boolean = known(listId, Person(accounts.current())) != null

    /** One's own link, or the one made here before signing in, which waits for its owner to claim it. */
    private suspend fun known(listId: String, person: Person): KeptRankingLink? =
        kept.read(listId, person.key) ?: kept.read(listId, null)?.takeIf { it.claimToken != null }

    override suspend fun share(board: TierList, listId: String): Result<String> = answering("Sharing a ranking's link") {
        val person = Person(accounts.current())
        val source = lists.open(listId)
        if (board.originVersion != null && board.originVersion != source.updatedAt) throw RankingLinkRefused(RankingLinkRefusal.ListChanged)
        val linked = board.linkedTo(source)
        val code = try {
            save(listId, linked.withCardsKept(listId, person), person)
        } catch (refused: HttpException) {
            // Another phone kept its own set in between: once more with ours.
            if (refused.proxyCode() != "OWN_CARDS_GONE") throw refused
            save(listId, linked.withCardsKept(listId, person), person)
        }
        "${AppLinks.SITE}/r/$code"
    }

    private suspend fun LinkedBoard.withCardsKept(listId: String, person: Person): LinkBodyDto =
        if (ownCards.isEmpty()) body else body.copy(ownCards = keepCards(listId, ownCards, person))

    private suspend fun keepCards(listId: String, cards: Map<String, TierItem>, person: Person): OwnCardsDto {
        if (person.isGuest) throw RankingLinkRefused(RankingLinkRefusal.SignInForOwnCards)
        if (cards.size > MAX_ADDED_CARDS) throw PublishRefused(PublishError.TooLarge)
        val sent = cards.values.toList().sent(pictures).zip(cards.keys) { card, key ->
            SharedCardDto(key, card.title.ifBlank { null }, card.imageUrl, card.pictureId, card.attribution, card.credit)
        }
        return OwnCardsDto(sharedCards.keep(listId, SharedCardsDto(sent), person.expected).revision, sent.map { it.key })
    }

    private suspend fun save(listId: String, body: LinkBodyDto, person: Person): String {
        val link = known(listId, person)?.let { if (it.owner == person.key) it else claimed(it, person) }
        if (link != null && changed(link, body, person)) return link.code
        val made = onceMoreWhenBusy { links.make(body.copy(listId = listId), person.expected) }
        kept.keep(KeptRankingLink(listId, person.key, made.code, made.claimToken.takeIf { person.isGuest }))
        return made.code
    }

    /** False when that link is not there to change any more, or not this person's: a new one is made then. */
    private suspend fun changed(link: KeptRankingLink, body: LinkBodyDto, person: Person): Boolean = try {
        onceMoreWhenBusy { links.change(link.code, body, person.expected) }
        true
    } catch (refused: HttpException) {
        if (!refused.isNoLinkOfTheirs()) throw refused
        false
    }

    /** The guest's link as the account's; null when it can't be had, and the account makes its own. */
    private suspend fun claimed(guests: KeptRankingLink, person: Person): KeptRankingLink? = try {
        links.claim(guests.code, ClaimTokenDto(guests.claimToken), person.expected)
        guests.copy(owner = person.key, claimToken = null).also {
            kept.keep(it)
            kept.forget(guests)
        }
    } catch (refused: HttpException) {
        Timber.i(refused, "A guest's link was not claimed")
        null
    }

    override suspend fun turnOff(listId: String): Result<Unit> = answering("Turning a ranking's link off") {
        val person = Person(accounts.current())
        val link = known(listId, person)
        if (link != null) {
            try {
                links.turnOff(link.code, ClaimTokenDto(link.claimToken), person.expected)
            } catch (refused: HttpException) {
                if (!refused.isGone()) throw refused
            }
            kept.forget(link)
        }
    }

    private suspend fun <T> answering(what: String, action: suspend () -> T): Result<T> = runSuspendCatching {
        Result.success(oneAtATime.withLock { action() })
    }.getOrElse { error ->
        Timber.w(error, "%s failed", what)
        Result.failure(error as? RankingLinkRefused ?: RankingLinkRefused(error.linkRefusal()))
    }
}

private suspend fun <T> onceMoreWhenBusy(send: suspend () -> T): T = try {
    send()
} catch (refused: HttpException) {
    if (refused.proxyCode() != "BUSY") throw refused
    delay(BUSY_WAIT_MS)
    send()
}

private fun HttpException.isGone(): Boolean = proxyCode() in setOf("NOT_FOUND", "LINK_OFF")

private fun HttpException.isNoLinkOfTheirs(): Boolean = isGone() || proxyCode() == "NOT_YOURS"

internal fun Throwable.linkRefusal(): RankingLinkRefusal = when (proxyCode()) {
    "LIST_CHANGED" -> RankingLinkRefusal.ListChanged
    "DAILY_CEILING", "TOO_MANY" -> RankingLinkRefusal.Limit
    else -> when (val error = boardRankingError()) {
        // Said of a request the site did not take: nothing the person could put right.
        PublishError.Unknown, PublishError.RankInstead -> RankingLinkRefusal.Failed
        else -> RankingLinkRefusal.AsPublishing(error)
    }
}
