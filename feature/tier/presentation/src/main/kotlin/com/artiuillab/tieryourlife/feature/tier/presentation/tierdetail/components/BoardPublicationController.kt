package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.ListGone
import com.artiuillab.tieryourlife.feature.community.domain.model.PublicationKind
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishRefused
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedVersion
import com.artiuillab.tieryourlife.feature.community.domain.repository.Carried
import com.artiuillab.tieryourlife.feature.community.domain.repository.CarryRequest
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.repository.PublishCarrier
import com.artiuillab.tieryourlife.feature.community.domain.repository.Published
import com.artiuillab.tieryourlife.feature.tier.board.components.compare.CompareWindow
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.fixedInSettings
import com.artiuillab.tieryourlife.feature.tier.domain.model.NameAndPicture
import com.artiuillab.tieryourlife.feature.tier.domain.model.RankingChoice
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.compareLists
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.BoardPublicationState
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.PublicationPreview
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.RankingOffer
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.publishErrorOf
import com.artiuillab.tieryourlife.feature.tier.presentation.trash.withListSent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/** A server decision belongs to one immutable board snapshot and one account, never to the next edit. */
internal class BoardPublicationController(
    private val repository: TierRepository,
    private val community: CommunityRepository,
    private val accounts: AccountRepository,
    private val scope: CoroutineScope,
    private val current: () -> TierList?,
    private val busy: (Boolean, Boolean?) -> Unit,
    private val error: (PublishError?) -> Unit,
    private val wantsCategory: () -> Unit,
    private val takeDown: suspend (TierList) -> Result<Published?>,
    private val recorded: suspend (TierList, Published?) -> Unit,
    private val reload: suspend () -> Unit,
    private val carrier: PublishCarrier,
    /** An Update the server turned down for no reason a screen can name: said in one line, with Try again. */
    private val couldNotUpdate: suspend () -> Unit = {},
    /** An Update that could not reach the server: nothing went, and the board is as it was. */
    private val couldNotCheck: suspend () -> Unit = {},
    /** Where the comparison is worked out: once, off the main thread. */
    private val compute: CoroutineDispatcher = Dispatchers.Default,
) {
    /** The version the comparison shows, which Replace goes over. */
    private var shown: PublishedVersion? = null

    private val mutable = MutableStateFlow(BoardPublicationState())
    val state = mutable.asStateFlow()
    private var generation = 0
    private var offerJob: Job? = null
    private var actionJob: Job? = null
    private var checked: TierList? = null

    private fun owner(): String? = (accounts.current() as? Account.SignedIn)?.recordKey
    private fun same(left: TierList, right: TierList): Boolean =
        left.copy(rankingChoice = null, editedAt = null, favouritedAt = null) == right.copy(rankingChoice = null, editedAt = null, favouritedAt = null)
    private fun present(list: TierList, who: String?): Boolean = who == owner() && current()?.let { same(it, list) } == true

    fun accountChanged() {
        generation++
        offerJob?.cancel()
        actionJob?.cancel()
        checked = null
        error(null)
        shown = null
        mutable.value = BoardPublicationState()
        busy(false, null)
    }

    /** Offered once: with every card placed, or straight after a game with anything placed. */
    fun loaded(list: TierList, afterGame: Boolean = false) {
        if (mutable.value.preview?.let { !same(it.list, list) } == true) dismissPreview()
        if (mutable.value.offer?.let { !same(it.list, list) } == true) dismissOffer()
        if (!canOffer(list)) return
        val total = total(list)
        val placed = placed(list)
        if (placed == 0 || (placed < total && !afterGame)) return
        offerJob?.cancel()
        val who = owner()
        val ticket = generation
        offerJob = scope.launch {
            runSuspendCatching { offer(list, who, ticket, placed, total) }
                .onFailure { if (active(ticket, who)) checked = null }
        }
    }

    private fun canOffer(list: TierList): Boolean {
        if (list.takenFrom == null || list.isPublic || list.rankingChoice != null) return false
        if (mutable.value.busy || accounts.current() == Account.Unknown) return false
        return checked?.let { same(it, list) } != true
    }

    private fun active(ticket: Int, who: String?): Boolean = ticket == generation && owner() == who
    private fun total(list: TierList): Int = list.tiers.sumOf { it.items.size }
    private fun placed(list: TierList): Int = list.tiers.filterNot { it.isPool }.sumOf { it.items.size }

    /** What a copy can go out as: a ranking of its list, with the cards the reader added when it has any (SPEC list-flow К3–К4). */
    private fun rankingOf(kind: PublicationKind, list: TierList): PublicationKind.Ranking? = when (kind) {
        is PublicationKind.Ranking -> kind
        is PublicationKind.NewList -> {
            val listId = list.takenFrom ?: kind.basedOn?.id
            val version = list.originVersion ?: kind.sourceVersion
            if (kind.basedOn == null || listId == null || version == null) null else PublicationKind.Ranking(listId, version, ownCards = true)
        }
    }

    private suspend fun offer(list: TierList, who: String?, ticket: Int, placed: Int, total: Int) {
        val kind = community.classifyPublication(list).getOrNull() ?: return
        if (!active(ticket, who) || !present(list, who)) return
        checked = list
        rankingOf(kind, list)?.let { rememberOffer(list, it, who, ticket, placed, total) }
    }

    private suspend fun rememberOffer(list: TierList, kind: PublicationKind.Ranking, who: String?, ticket: Int, placed: Int, total: Int) {
        if (list.originVersion == null) repository.setRankingOrigin(list.id, kind.version)
        repository.setRankingChoice(list.id, RankingChoice.Offered)
        if (!active(ticket, who)) return
        val saved = repository.getTierListById(list.id) ?: return
        val unchanged = same(saved, list.copy(originVersion = kind.version))
        if (active(ticket, who) && unchanged && present(list, who)) {
            mutable.value = mutable.value.copy(offer = RankingOffer(saved, kind, who, placed, total))
            reload()
        }
    }

    /**
     * [direct]: the publish buttons, which say beforehand what will happen and
     * so go at once, with no panel to confirm. [asRanking]: a copy goes out as
     * a ranking of its list rather than being refused as a second list first.
     */
    fun setPublic(public: Boolean, asRanking: Boolean = false, direct: Boolean = false) {
        val list = current() ?: return
        if (mutable.value.busy || (public && list.id in carrier.going.value)) return
        error(null)
        offerJob?.cancel()
        mutable.value = BoardPublicationState()
        val refusal = when {
            public && list.tiers.none { it.items.isNotEmpty() } -> PublishError.NothingToPublish
            accounts.current() !is Account.SignedIn -> PublishError.NotSignedIn
            else -> null
        }
        when {
            refusal != null -> fail(refusal)
            !public || list.publishedId != null -> {
                val who = owner()
                action(pending = public) { perform(list, public, null, who, it) }
            }
            else -> review(list, refuse = !asRanking, direct = direct)
        }
    }

    /** Somebody else's list never goes out as a separate one; what it can do instead is offered: Show in Rankings. */
    private fun review(list: TierList, refuse: Boolean = true, direct: Boolean = false) {
        val who = owner()
        action {
            val result = community.classifyPublication(list).getOrThrow()
            if (!active(it, who) || !present(list, who)) return@action
            val ranking = (result as? PublicationKind.NewList)?.takeIf { it.basedOn != null }?.let { rankingOf(it, list) }
            when {
                result is PublicationKind.NewList && result.basedOn != null && direct && !refuse && ranking != null ->
                    perform(list, true, ranking, who, it)
                result is PublicationKind.NewList && result.basedOn != null -> {
                    if (refuse) fail(PublishError.RankInstead)
                    ranking?.let { offered ->
                        mutable.value = mutable.value.copy(offer = RankingOffer(list, offered, who, placed(list), total(list)))
                    }
                }
                direct && result is PublicationKind.NewList && list.category == null -> wantsCategory()
                direct -> perform(list, true, result, who, it)
                else -> mutable.value = mutable.value.copy(preview = PublicationPreview(list, result, who))
            }
        }
    }

    fun dismissPreview() {
        generation++
        actionJob?.cancel()
        mutable.value = mutable.value.copy(preview = null, busy = false)
        busy(false, null)
    }
    fun dismissError() {
        error(null)
        mutable.value = mutable.value.copy(error = null)
    }

    /** The dialog's Update: the one way an Update goes over the version another device sent. */
    fun updateOverElsewhere() {
        val list = current() ?: return
        if (mutable.value.busy || list.publishedId == null || list.id in carrier.going.value) return
        dismissError()
        val who = owner()
        action(pending = true) { perform(list, true, null, who, it) }
    }

    /**
     * «Replace published version»: the board as it is now, over the version
     * the author was shown and nothing newer. The window stays until the
     * answer: closed when it went, shown again when the list moved on since.
     */
    fun replacePublished() {
        val version = shown ?: return
        val window = mutable.value.compare ?: return
        val list = current() ?: return
        val who = owner() ?: return
        if (window.replacing || list.id in carrier.going.value) return
        mutable.value = mutable.value.copy(compare = window.copy(replacing = true))
        carrier.send(CarryRequest(list, who, replacing = version.revision))
    }

    /** Closed, by any of its ways: nothing is decided and nothing sent. The dot on Update stays. */
    fun keepEditing() {
        shown = null
        mutable.value = mutable.value.copy(compare = null)
    }

    private suspend fun compare(version: PublishedVersion, sent: TierList?, unknownBase: Boolean, again: Boolean) {
        val yours = current() ?: sent ?: return
        val comparison = withContext(compute) { compareLists(version.list, yours, NameAndPicture()) }
        shown = version
        mutable.value = mutable.value.copy(
            compare = CompareWindow(
                comparison = comparison,
                publishedTitle = version.list.title,
                yourTitle = yours.title,
                unknownBase = unknownBase,
                changedAgain = again,
                waitingForReview = version.waitingForReview,
            ),
        )
    }

    fun dismissOffer() {
        mutable.value = mutable.value.copy(offer = null)
    }

    fun shareOffer(onSignIn: () -> Unit) {
        val offer = mutable.value.offer ?: return
        if (mutable.value.busy) return
        action { ticket ->
            if (!present(offer.list, offer.owner)) {
                dismissOffer()
                return@action
            }
            repository.setRankingChoice(offer.list.id, RankingChoice.Ranking)
            if (!active(ticket, offer.owner)) return@action
            dismissOffer()
            if (accounts.current() !is Account.SignedIn) {
                reload()
                if (active(ticket, offer.owner)) onSignIn()
            } else {
                perform(offer.list, true, offer.kind, offer.owner, ticket)
            }
        }
    }

    fun confirmPreview() {
        val preview = mutable.value.preview ?: return
        if (mutable.value.busy) return
        mutable.value = mutable.value.copy(preview = null)
        action { ticket ->
            val fresh = repository.getTierListById(preview.list.id)
            if (!active(ticket, preview.owner)) return@action
            if (fresh == null || !present(preview.list, preview.owner) || !same(fresh, preview.list)) {
                reload()
                if (active(ticket, preview.owner)) current()?.let(::review)
                return@action
            }
            if (preview.kind is PublicationKind.NewList && fresh.category == null) wantsCategory()
            else perform(fresh, true, preview.kind, preview.owner, ticket)
        }
    }

    /**
     * QA A-D1: an original that is gone answered every check as changed, and
     * the same question came back each time. Gone is said once, with no way on.
     */
    fun recheckOriginal() {
        val list = current() ?: return
        val sourceId = list.takenFrom ?: return
        if (mutable.value.busy) return
        val who = owner()
        mutable.value = BoardPublicationState()
        action(refusal = PublishError.SourceChanged) { ticket ->
            val original = community.open(sourceId).getOrElse { throw asRecheckRefusal(it) }
            if (!active(ticket, who) || !present(list, who)) return@action
            if (original.summary.id != sourceId) return@action
            repository.setRankingOrigin(list.id, original.summary.updatedAtMillis)
            if (!active(ticket, who)) return@action
            error(null)
            reload()
            if (active(ticket, who)) current()?.let(::review)
        }
    }

    private fun asRecheckRefusal(failure: Throwable): Throwable = when (failure) {
        is ListGone -> PublishRefused(PublishError.OriginalGone)
        is IOException -> PublishRefused(PublishError.Offline)
        else -> failure
    }

    /** One cancellable operation owns each busy state and its error, even across an account round trip. */
    private fun action(pending: Boolean? = null, refusal: PublishError? = null, block: suspend (Int) -> Unit) {
        val ticket = ++generation
        val who = owner()
        mutable.value = mutable.value.copy(busy = true, error = null)
        busy(true, pending)
        actionJob = scope.launch {
            try {
                if (active(ticket, who)) runSuspendCatching { block(ticket) }.onFailure {
                    if (active(ticket, who)) fail((it as? PublishRefused)?.error ?: refusal ?: publishErrorOf(it, pending != false))
                }
            } finally {
                finish(ticket)
            }
        }
    }

    private suspend fun perform(list: TierList, public: Boolean, kind: PublicationKind?, who: String?, ticket: Int) {
        if (!present(list, who)) return
        val fresh = repository.getTierListById(list.id)
        if (!active(ticket, who)) return
        if (fresh != null && same(fresh, list) && present(list, who)) send(list, public, kind, who, ticket)
        else reload()
    }

    private suspend fun send(list: TierList, public: Boolean, kind: PublicationKind?, who: String?, ticket: Int) {
        if (!public && list.rankingOf != null) repository.setRankingChoice(list.id, RankingChoice.Ranking)
        if (!active(ticket, who) || !present(list, who)) return
        when {
            !public -> bringDown(list, who, ticket)
            kind is PublicationKind.Ranking && kind.ownCards -> showWithOwnCards(list, kind, requireNotNull(who), ticket)
            // Handed on: the board stays open and editable, and the slot follows the carrier from here.
            else -> carrier.send(carryRequest(list, kind, requireNotNull(who)))
        }
    }

    /** Take it down: an Update on its way is waited for, one not yet gone never goes. */
    private suspend fun bringDown(shown: TierList, who: String?, ticket: Int) {
        val answered = carrier.stop(shown.id)
        if (!active(ticket, who)) return
        // Read after the stop: a first publish that ended meanwhile wrote its id onto the board.
        val list = community.withListSent(repository.getTierListById(shown.id) ?: shown, answered).getOrThrow()
        takeDown(list).getOrThrow()
        if (active(ticket, who)) {
            recorded(list, null)
            finish(ticket)
            if (active(ticket, who)) reload()
        }
    }

    /** How a publish ended, for the board on screen; the board itself was written by the carrier. */
    suspend fun carried(event: Carried) {
        if (event.boardId != current()?.id) return
        when (event) {
            is Carried.Out -> {
                keepEditing()
                recorded(event.sent, event.published)
                reload()
            }
            is Carried.Refused -> refused(event)
        }
    }

    private suspend fun refused(event: Carried.Refused) {
        val version = event.published
        val elsewhere = event.reason == PublishError.ChangedElsewhere || event.reason == PublishError.BaseUnknown
        when {
            elsewhere && version != null ->
                compare(version, event.sent, unknownBase = event.reason == PublishError.BaseUnknown, again = event.replacing)
            event.update && event.reason == PublishError.Offline -> {
                keepEditing()
                couldNotCheck()
            }
            event.update && event.reason == PublishError.Unknown -> {
                keepEditing()
                couldNotUpdate()
            }
            else -> {
                keepEditing()
                fail(event.reason)
            }
        }
    }

    /** Not a list: the reader's version in the list's Rankings, with the cards they added (SPEC list-flow К3). */
    private suspend fun showWithOwnCards(list: TierList, kind: PublicationKind.Ranking, who: String, ticket: Int) {
        community.showBoardInRankings(list, kind.listId, who).getOrThrow()
        if (!active(ticket, who)) return
        repository.setRankingOf(list.id, kind.listId)
        repository.setRankingChoice(list.id, RankingChoice.Ranking)
        if (!active(ticket, who)) return
        finish(ticket)
        reload()
    }

    private fun carryRequest(list: TierList, kind: PublicationKind?, who: String): CarryRequest = when (kind) {
        is PublicationKind.Ranking -> CarryRequest(list, who, originVersion = kind.version, categoryIfNone = "other")
        is PublicationKind.NewList -> CarryRequest(list, who, originVersion = kind.sourceVersion)
        null -> CarryRequest(list, who)
    }

    private fun finish(ticket: Int) {
        if (ticket == generation) {
            // The screen first: a publish just handed on must already show as on its way once the checks say they are done.
            busy(false, null)
            mutable.value = mutable.value.copy(busy = false)
        }
    }
    private fun fail(reason: PublishError) {
        error(reason)
        // Settings open on the Publication row and say it there; a dialog over them would say it twice.
        if (!reason.fixedInSettings()) mutable.value = mutable.value.copy(error = reason)
    }
}
