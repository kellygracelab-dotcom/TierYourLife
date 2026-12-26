package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.core.network.ExpectedUser
import com.artiuillab.tieryourlife.core.settings.AppLinks
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.community.data.cache.KeptOwnCards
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
import kotlinx.serialization.json.Json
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
    private val json = Json { encodeDefaults = false }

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
        val linked = linked(board, listId)
        if (person.isGuest && linked.ownCards.isNotEmpty()) throw RankingLinkRefused(RankingLinkRefusal.SignInForOwnCards)
        if (linked.ownCards.size > MAX_ADDED_CARDS) throw PublishRefused(PublishError.TooLarge)
        val cards = linked.ownCards.values.toList().sent(pictures).zip(linked.ownCards.keys) { card, key ->
            SharedCardDto(key, card.title.ifBlank { null }, card.imageUrl, card.pictureId, card.attribution, card.credit)
        }
        val link = ownLink(listId, person)
        "${AppLinks.SITE}/r/${say(listId, linked.body, cards, link, person, emptyMap()) ?: make(listId, linked.body, cards, person)}"
    }

    override suspend fun refresh(board: TierList, listId: String): Result<Unit> = answering("Bringing a ranking's link up to date") {
        val person = Person(accounts.current())
        if (known(listId, person) == null) return@answering
        val linked = linked(board, listId)
        val link = ownLink(listId, person) ?: return@answering
        val names = link.own?.names.orEmpty()
        val cards = link.own?.cards.orEmpty().filter { (names[it.key] ?: it.key) in linked.ownCards }
        val body = linked.withOnly(cards.map { names[it.key] ?: it.key })
        // What is placed may be new cards alone: the link keeps what it showed last.
        if (body.rows.all { it.isEmpty() } || link.said == saidBy(body, cards)) {
            kept.keep(link.copy(unsent = false))
        } else if (say(listId, body, cards, link, person, names) == null) {
            kept.forget(link)
        }
    }

    /** Read for its cards alone: nobody opens the list by it. */
    private suspend fun linked(board: TierList, listId: String): LinkedBoard {
        val source = lists.starter(listId)
        if (board.originVersion != null && board.originVersion != source.updatedAt) throw RankingLinkRefused(RankingLinkRefusal.ListChanged)
        return board.linkedTo(source)
    }

    private fun saidBy(body: LinkBodyDto, cards: List<SharedCardDto>): String = json.encodeToString(body) + json.encodeToString(cards)

    private suspend fun ownLink(listId: String, person: Person): KeptRankingLink? =
        known(listId, person)?.let { if (it.owner == person.key) it else claimed(it, person) }

    /** The link says it, and keeps its address; null when it is not there to change any more, or not this person's. */
    private suspend fun say(
        listId: String, body: LinkBodyDto, cards: List<SharedCardDto>, link: KeptRankingLink?, person: Person, names: Map<String, String>,
    ): String? {
        if (link == null) return null
        val there = link.own?.takeIf { it.cards == cards }
        return try {
            val own = withCards(listId, body, cards, there, person) { links.change(link.code, it, person.expected) }.first
            kept.keep(link.copy(said = saidBy(body, cards), own = own?.copy(names = names), unsent = false))
            link.code
        } catch (refused: HttpException) {
            if (!refused.isNoLinkOfTheirs()) throw refused
            null
        }
    }

    private suspend fun make(listId: String, body: LinkBodyDto, cards: List<SharedCardDto>, person: Person): String {
        val (own, made) = withCards(listId, body.copy(listId = listId), cards, null, person) { links.make(it, person.expected) }
        kept.keep(KeptRankingLink(listId, person.key, made.code, made.claimToken.takeIf { person.isGuest }, saidBy(body, cards), own))
        return made.code
    }

    /** One's own cards first, as [there] when the link shows these already, then what names them. */
    private suspend fun <T> withCards(
        listId: String, body: LinkBodyDto, cards: List<SharedCardDto>, there: KeptOwnCards?, person: Person, send: suspend (LinkBodyDto) -> T,
    ): Pair<KeptOwnCards?, T> {
        if (cards.isEmpty()) return null to onceMoreWhenBusy { send(body) }
        suspend fun keep() = KeptOwnCards(sharedCards.keep(listId, SharedCardsDto(cards), person.expected).revision, cards)
        suspend fun name(own: KeptOwnCards) = own to onceMoreWhenBusy { send(body.copy(ownCards = OwnCardsDto(own.revision, cards.map { it.key }))) }
        return try {
            name(there ?: keep())
        } catch (refused: HttpException) {
            // Another phone kept its own set in between: once more with ours.
            if (refused.proxyCode() != "OWN_CARDS_GONE") throw refused
            name(keep())
        }
    }

    override suspend fun noteUnsent(listId: String) = oneAtATime.withLock {
        known(listId, Person(accounts.current()))?.takeUnless { it.unsent }?.let { kept.keep(it.copy(unsent = true)) } ?: Unit
    }

    override suspend fun hasUnsent(listId: String): Boolean = known(listId, Person(accounts.current()))?.unsent == true

    override suspend fun renamed(listId: String, before: TierItem, now: TierItem) = oneAtATime.withLock {
        val link = known(listId, Person(accounts.current())) ?: return@withLock
        val own = link.own?.takeIf { sent -> sent.cards.any { it.key == before.linkKey } } ?: return@withLock
        kept.keep(link.copy(own = own.copy(names = own.names + (before.linkKey to now.linkKey))))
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
