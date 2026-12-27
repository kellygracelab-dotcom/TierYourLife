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
import com.artiuillab.tieryourlife.feature.community.data.remote.proxyOwnCards
import com.artiuillab.tieryourlife.feature.community.domain.model.PlacingVersion
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishRefused
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinkRefusal
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinkRefused
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinks
import com.artiuillab.tieryourlife.feature.tier.domain.lists.mainCopy
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.sync.OwnPictures
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import retrofit2.HttpException
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

/** How long the site asks a second save within its two seconds to wait (429 BUSY). */
private val BUSY_WAIT = 2.seconds
private const val MAX_BUSY_WAIT_S = 30L

private const val OWN_CARDS_GONE = "OWN_CARDS_GONE"

@Singleton
internal class SiteRankingLinks @Inject constructor(
    private val links: RankingLinksApi,
    private val sharedCards: SharedCardsApi,
    private val lists: CommunityApi,
    private val pictures: OwnPictures,
    private val kept: KeptRankingLinks,
    private val accounts: AccountRepository,
    private val boards: TierRepository,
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

    /** One made before versions were kept is, of several copies, the main one's. */
    private suspend fun KeptRankingLink.goesWith(changed: PlacingVersion): Boolean =
        follows(changed) && (version != null || changed !is PlacingVersion.Copy || boards.getCopiesOf(listId).mainCopy()?.let { it.uid == changed.uid } != false)

    override suspend fun sharedFrom(listId: String): PlacingVersion? = known(listId, Person(accounts.current()))?.version

    override suspend fun share(board: TierList, listId: String, from: PlacingVersion): Result<String> = answering("Sharing a ranking's link") {
        val person = Person(accounts.current())
        val linked = linked(board, listId)
        if (person.isGuest && linked.ownCards.isNotEmpty()) throw RankingLinkRefused(RankingLinkRefusal.SignInForOwnCards)
        if (linked.ownCards.size > MAX_ADDED_CARDS) throw PublishRefused(PublishError.TooLarge)
        val cards = linked.ownCards.values.toList().sent(pictures).zip(linked.ownCards.keys) { card, key ->
            SharedCardDto(key, card.title.ifBlank { null }, card.imageUrl, card.pictureId, card.attribution, card.credit)
        }
        val link = ownLink(listId, person)
        val code = say(listId, linked.body, cards, link?.sharedFrom(from), person)
            ?: say(listId, linked.body, cards, madeElsewhere(listId, person, link?.code)?.sharedFrom(from), person)
            ?: make(listId, linked.body, cards, person).also { kept.keep(it.sharedFrom(from)) }.code
        "${AppLinks.SITE}/r/$code"
    }

    /**
     * The account's link to its placing of this list, made on the website or on another phone: one placing has one link,
     * and one set of own cards that the last press replaces. [gone] is the one known here that was just turned off.
     */
    private suspend fun madeElsewhere(listId: String, person: Person, gone: String?): KeptRankingLink? {
        if (person.isGuest) return null
        val made = links.mine(person.expected).rankings.firstOrNull { it.listId == listId && it.code != gone }
        return made?.let { KeptRankingLink(listId, person.key, it.code) }
    }

    override suspend fun refresh(board: TierList, listId: String, from: PlacingVersion): Result<Unit> = answering("Bringing a ranking's link up to date") {
        val person = Person(accounts.current())
        if (known(listId, person)?.goesWith(from) != true) return@answering
        val linked = linked(board, listId)
        val link = ownLink(listId, person) ?: return@answering
        repeated(link.sharedFrom(from), linked, person)
    }

    /** Those of the cards the link has that are on this board, each once. */
    private fun KeptOwnCards.over(linked: LinkedBoard): KeptOwnCards? {
        // Another device's `card17` is a card of its own, not the one here.
        val now = if (elsewhere) this else copy(names = names + cards.mapNotNull { card -> linked.nowCalled(nameOf(card))?.let { card.key to it } })
        return now.copy(cards = cards.filter { now.nameOf(it) in linked.ownCards }.distinctBy { now.nameOf(it) }).takeIf { it.cards.isNotEmpty() }
    }

    /**
     * What a change made without a press sends: one's own cards as they were kept, and never kept anew. Shared from
     * another device in between, those of them on this board go once more under that keeping.
     */
    private suspend fun repeated(link: KeptRankingLink, linked: LinkedBoard, person: Person, again: Boolean = false) {
        val own = link.own?.over(linked)
        val cards = own?.cards.orEmpty()
        val body = linked.withOnly(cards.map { own?.nameOf(it).orEmpty() })
        // What is placed may be new cards alone: the link keeps what it showed last.
        if (body.rows.all { it.isEmpty() } || link.said == saidBy(body, cards)) {
            kept.keep(link.copy(unsent = false))
            return
        }
        val whole = (if (own == null) body else body.naming(own)).copy(knownRevision = link.own?.let { JsonPrimitive(it.revision) } ?: JsonNull)
        try {
            onceMoreWhenBusy { links.change(link.code, whole, person.expected) }
            kept.keep(link.copy(said = saidBy(body, cards), own = if (own?.elsewhere == true) link.own else own, unsent = false))
        } catch (refused: HttpException) {
            when {
                refused.isNoLinkOfTheirs() -> kept.forget(link)
                refused.proxyCode() == OWN_CARDS_GONE -> {
                    // What it says now is the other device's.
                    val now = link.copy(own = refused.proxyOwnCards()?.kept(link.own?.names.orEmpty()), said = null, unsent = true)
                    kept.keep(now)
                    if (again) throw refused
                    repeated(now, linked, person, again = true)
                }
                else -> throw refused
            }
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
    private suspend fun say(listId: String, body: LinkBodyDto, cards: List<SharedCardDto>, link: KeptRankingLink?, person: Person): String? {
        if (link == null) return null
        val there = link.own?.takeIf { it.cards == cards && !it.elsewhere }
        return try {
            val own = withCards(listId, body, cards, there, person) { links.change(link.code, it, person.expected) }.first
            kept.keep(link.copy(said = saidBy(body, cards), own = own, unsent = false))
            link.code
        } catch (refused: HttpException) {
            if (!refused.isNoLinkOfTheirs()) throw refused
            null
        }
    }

    private suspend fun make(listId: String, body: LinkBodyDto, cards: List<SharedCardDto>, person: Person): KeptRankingLink {
        val (own, made) = withCards(listId, body.copy(listId = listId), cards, null, person) { links.make(it, person.expected) }
        return KeptRankingLink(listId, person.key, made.code, made.claimToken.takeIf { person.isGuest }, saidBy(body, cards), own)
    }

    /** One's own cards first, as [there] when the link shows these already, then what names them. */
    private suspend fun <T> withCards(
        listId: String, body: LinkBodyDto, cards: List<SharedCardDto>, there: KeptOwnCards?, person: Person, send: suspend (LinkBodyDto) -> T,
    ): Pair<KeptOwnCards?, T> {
        if (cards.isEmpty()) return null to onceMoreWhenBusy { send(body) }
        suspend fun keep() = KeptOwnCards(sharedCards.keep(listId, SharedCardsDto(cards), person.expected).revision, cards)
        suspend fun name(own: KeptOwnCards) = own to onceMoreWhenBusy { send(body.naming(own)) }
        return try {
            name(there ?: keep())
        } catch (refused: HttpException) {
            // Another phone kept its own set in between: once more with ours.
            if (refused.proxyCode() != OWN_CARDS_GONE) throw refused
            name(keep())
        }
    }

    override suspend fun noteUnsent(listId: String, from: PlacingVersion) = oneAtATime.withLock {
        known(listId, Person(accounts.current()))?.takeIf { !it.unsent && it.goesWith(from) }?.let { kept.keep(it.copy(unsent = true)) } ?: Unit
    }

    override suspend fun hasUnsent(listId: String, from: PlacingVersion): Boolean =
        known(listId, Person(accounts.current()))?.let { it.unsent && it.goesWith(from) } == true

    override suspend fun follows(listId: String, version: PlacingVersion): Boolean = known(listId, Person(accounts.current()))?.goesWith(version) == true

    override suspend fun saved(listId: String, draft: PlacingVersion.Draft, uid: String) = oneAtATime.withLock {
        val link = known(listId, Person(accounts.current()))?.takeIf { it.follows(draft) } ?: return@withLock
        kept.keep(link.sharedFrom(PlacingVersion.Copy(uid)))
    }

    override suspend fun adopt(listId: String, code: String, uid: String) = oneAtATime.withLock {
        val person = Person(accounts.current())
        if (person.isGuest || known(listId, person) != null) return@withLock
        kept.keep(KeptRankingLink(listId, person.key, code).sharedFrom(PlacingVersion.Copy(uid)))
    }

    override suspend fun renamed(listId: String, before: TierItem, now: TierItem) = oneAtATime.withLock {
        val link = known(listId, Person(accounts.current())) ?: return@withLock
        val own = link.own ?: return@withLock
        val sent = own.sentAs(before) ?: return@withLock
        kept.keep(link.copy(own = own.copy(names = own.names + (sent.key to now.linkKey))))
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

private fun KeptOwnCards.nameOf(card: SharedCardDto): String = names[card.key] ?: card.key

/** [card] among those the link has, by the name it had here last, or by the one it went under. */
private fun KeptOwnCards.sentAs(card: TierItem): SharedCardDto? {
    val called = if (elsewhere) setOf(card.linkKey) else setOf(card.linkKey, card.formerLinkKey)
    return cards.firstOrNull { nameOf(it) in called } ?: cards.firstOrNull { it.key in called }
}

/** As another device kept them, by the [names] they have here. */
private fun OwnCardsDto.kept(names: Map<String, String>) = KeptOwnCards(revision, keys.map { SharedCardDto(it) }, names, elsewhere = true)

private fun LinkBodyDto.naming(own: KeptOwnCards) = copy(ownCards = OwnCardsDto(own.revision, own.cards.map { it.key }))

private suspend fun <T> onceMoreWhenBusy(send: suspend () -> T): T = try {
    send()
} catch (refused: HttpException) {
    if (refused.proxyCode() != "BUSY") throw refused
    val asked = refused.response()?.headers()?.get("Retry-After")?.trim()?.toLongOrNull()?.takeIf { it in 0..MAX_BUSY_WAIT_S }
    delay(asked?.seconds ?: BUSY_WAIT)
    send()
}

private fun HttpException.isGone(): Boolean = proxyCode() in setOf("NOT_FOUND", "LINK_OFF")

private fun HttpException.isNoLinkOfTheirs(): Boolean = isGone() || proxyCode() == "NOT_YOURS"

internal fun Throwable.linkRefusal(): RankingLinkRefusal = when (proxyCode()) {
    "LIST_CHANGED" -> RankingLinkRefusal.ListChanged
    "DAILY_CEILING", "TOO_MANY" -> RankingLinkRefusal.Limit
    "LIST_GONE" -> RankingLinkRefusal.AsPublishing(PublishError.OriginalGone)
    else -> when (val error = boardRankingError()) {
        // Said of a request the site did not take: nothing the person could put right.
        PublishError.Unknown, PublishError.RankInstead -> RankingLinkRefusal.Failed
        else -> RankingLinkRefusal.AsPublishing(error)
    }
}
