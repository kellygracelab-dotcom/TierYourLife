package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.core.settings.notePublished
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.core.theme.messages.UserMessages
import com.artiuillab.tieryourlife.core.theme.messages.guard
import com.artiuillab.tieryourlife.core.theme.messages.picturesDroppedMessage
import com.artiuillab.tieryourlife.core.usage.Usage
import com.artiuillab.tieryourlife.core.usage.UsageStep
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishRefused
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateReview
import com.artiuillab.tieryourlife.feature.community.domain.repository.Carrying
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.repository.InlinePublishCarrier
import com.artiuillab.tieryourlife.feature.community.domain.repository.PublishCarrier
import com.artiuillab.tieryourlife.feature.community.domain.repository.Published
import com.artiuillab.tieryourlife.feature.community.domain.repository.PublishedNotes
import com.artiuillab.tieryourlife.feature.community.domain.repository.RecordPublished
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.UpdateDone
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.everyCardPlaced
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.withoutNotes
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components.BoardPublicationController
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components.BoardThoughts
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components.PublishSheetController
import com.artiuillab.tieryourlife.feature.tier.presentation.trash.publishedByAnotherAccount
import com.artiuillab.tieryourlife.feature.tier.presentation.trash.withListSent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import java.io.IOException

/**
 * Everything one board does about being out in the community: the publish
 * button's state, the sheet, the carrier, what staff said, and taking it down.
 * The board itself stays the screen's; this reads it through [shown] and
 * writes what being out changes through [edit].
 */
internal class BoardPublishing(
    private val tierListId: Long,
    private val repository: TierRepository,
    private val community: CommunityRepository,
    private val accounts: AccountRepository,
    private val preferences: AppPreferences,
    private val usage: Usage,
    private val scope: CoroutineScope,
    private val screen: MutableStateFlow<TierDetailScreenState>,
    private val messages: UserMessages,
    givenCarrier: PublishCarrier?,
    private val shown: () -> TierList?,
    private val edit: ((TierList) -> TierList) -> Unit,
    private val reload: suspend () -> Unit,
    private val notes: PublishedNotes = PublishedNotes.None,
    /** A board with the words as they are typed, which the one on screen may not have yet. */
    private val typed: (TierList) -> TierList = { it },
) {
    private var publishing: Boolean
        get() = screen.value.publish.publishing
        set(value) = update { it.copy(publishing = value) }
    private var publishError: PublishError?
        get() = screen.value.publish.error
        set(value) = update { it.copy(error = value) }
    private var categoryWanted: Boolean
        get() = screen.value.publish.categoryWanted
        set(value) = update { it.copy(categoryWanted = value) }

    private fun update(change: (PublishState) -> PublishState) = screen.update { it.copy(publish = change(it.publish)) }

    private val record = RecordPublished(repository, community, goesOver = { uid, over -> preferences.setUpdateGoesOver(uid, over) }, standing = ::storeStanding, notes = notes)

    private val moments = UpdateMoments(scope, community, repository) { done ->
        update { it.copy(done = done, changedElsewhere = it.changedElsewhere && done == null) }
    }

    /** With none given, a publish lives as long as this screen does. */
    val carrier: PublishCarrier = givenCarrier ?: InlinePublishCarrier(scope, community, record)

    private fun storeStanding(published: Published) {
        preferences.notePublished(published.id, published.awaitingApproval, published.updateUnderReview)
    }

    // The publish button's state, from the checks before a publish and from the carrier after.
    private var checking = false
    private var checkingPending: Boolean? = null
    private var carrying: Carrying? = null
    private var tripEnd: Job? = null

    // A trip of this board seen on its way, and whether its ending was shown. The carrier says the ending
    // before the trip leaves [PublishCarrier.going], but the two come to this screen apart: leaving first
    // would stop the switch pending while the board still showed it unpublished, back for a frame.
    private var onItsWay = false
    private var endingShown = false
    private var endingWait: Job? = null

    private fun showSending() {
        // Read now, not as last collected: the checks hand on and stop being busy in one step.
        val going = carrier.going.value[tierListId]
        val sending = endingUnshown(going) || going != null
        update {
            it.copy(
                publishing = checking || sending,
                publicPending = checkingPending ?: true.takeIf { sending },
                waitingForConnection = going?.offline == true,
            )
        }
        // A trip can end before the collector below saw it start, and then it hears nothing: Updating would stay.
        if (going != null && tripEnd?.isActive != true) {
            tripEnd = scope.launch {
                carrier.going.first { tierListId !in it }
                showSending()
            }
        }
    }

    /** Whether this board's trip has left but its ending is not on the screen yet: until it is, it is still on its way. */
    private fun endingUnshown(going: Carrying?): Boolean {
        if (going != null) {
            if (!onItsWay) endingShown = false
            onItsWay = true
            return false
        }
        val unshown = onItsWay && !endingShown
        if (!unshown) onItsWay = false else if (endingWait?.isActive != true) waitForEnding()
        return unshown
    }

    /** A trip stopped or left with its account says no ending: the switch lets go after a while all the same. */
    private fun waitForEnding() {
        endingWait = scope.launch {
            delay(ENDING_WAIT_MS)
            if (tierListId !in carrier.going.value) endingHeard()
        }
    }

    private fun endingHeard() {
        endingShown = true
        showSending()
    }

    /** On its way: the sheet's work is done; past a minute, said once. */
    private fun carryingNow(now: Carrying?) {
        val was = carrying
        carrying = now
        if (now != null && was == null) sheet.close()
        if (now?.slow == true && was?.slow != true) scope.launch { messages.send(UserMessage.StillUpdating) }
        showSending()
    }

    val publication = BoardPublicationController(
        repository, community, accounts, scope,
        current = shown,
        busy = { value, pending ->
            checking = value
            checkingPending = pending
            showSending()
        },
        error = { reason ->
            publishError = reason
            if (reason == PublishError.TopicUnavailable) forgetTopic()
            if (reason == PublishError.ListGone || reason == PublishError.NotYours) forgetPublished()
        },
        wantsCategory = { categoryWanted = true },
        takeDown = ::takeDown,
        recorded = ::recordPublished,
        reload = reload,
        carrier = carrier,
        couldNotUpdate = { messages.send(UserMessage.CouldNotUpdate) },
        couldNotCheck = { messages.send(UserMessage.CouldNotCheck) },
        words = { list -> thoughts.toSend(typed(list), first = sheet.state.value?.showThoughts) },
    )

    val thoughts: BoardThoughts = BoardThoughts(
        notes, scope,
        board = { shown()?.let(typed) },
        owner = { (accounts.current() as? Account.SignedIn)?.recordKey },
        update = { setPublic(true) },
        onChosenElsewhere = { scope.launch { messages.send(UserMessage.ThoughtsChosenElsewhere) } },
    )

    val sheet = PublishSheetController(
        repository, community, scope,
        current = shown,
        reload = reload,
        publish = { setPublic(true) },
    )

    fun start() {
        scope.launch { carrier.going.map { it[tierListId] }.distinctUntilChanged().collect(::carryingNow) }
        scope.launch {
            carrier.ended.collect {
                publication.carried(it)
                if (it.boardId == tierListId) endingHeard()
            }
        }
    }

    /** From the publish buttons, which say beforehand what will happen: no panel to confirm. */
    fun setPublic(public: Boolean) {
        val go = { publication.setPublic(public, direct = true) }
        if (public && !publishing) thoughts.gate(go) else go()
    }

    /** A copy of someone's list goes out as this person's ranking of it, at once. */
    fun shareRanking() = publication.setPublic(public = true, asRanking = true, direct = true)

    /** Closed by hand: what it said of a refusal goes with it, rather than opening the settings after. */
    fun closeSheet() {
        sheet.close()
        if (!publishing) publication.dismissError()
    }

    /** The comparison closed by any of its ways: the dot says the rest. */
    fun keepEditing() {
        publication.comparison.close()
        readStanding(shown())
    }

    /** As the last check of what is published said; a run of sync asks again. */
    fun readStanding(list: TierList?) {
        val id = list?.publishedId
        update {
            it.copy(
                changedElsewhere = id != null && preferences.updateGoesOver(list.uid),
                awaitingApproval = id != null && id in preferences.awaitingApproval(),
                updateReview = id?.let { out -> UpdateReview.of(out in preferences.updatesUnderReview(), preferences.refusedUpdates()[out]) },
            )
        }
    }

    /** The board as just read, before it is shown. */
    fun read(list: TierList) {
        dropSettledError(list)
        readStanding(list)
        list.topicId?.takeIf { list.topicName == null && list.newTopicName == null }?.let(::learnTopicName)
    }

    private var topicNameAsked: String? = null

    /**
     * A board restored from the account knows its topic by id alone: the
     * account keeps no name, and List settings said None (QA 16.12). Asked
     * once a screen, quietly: the board stands without it.
     */
    private fun learnTopicName(topicId: String) {
        if (topicNameAsked == topicId) return
        topicNameAsked = topicId
        scope.launch {
            val name = runSuspendCatching { community.topic(topicId).getOrThrow().name }
                .onFailure { Timber.w(it, "Reading the topic's name failed") }
                .getOrNull()?.takeIf { it.isNotBlank() } ?: return@launch
            val board = shown()?.takeIf { it.topicId == topicId && it.topicName == null && it.newTopicName == null } ?: return@launch
            runSuspendCatching { repository.setTopic(tierListId, topicId, name, null) }
                .onFailure { Timber.w(it, "Keeping the topic's name failed") }
                .onSuccess { edit { if (it.topicId == board.topicId) it.copy(topicName = name) else it } }
        }
    }

    /** The board as just shown, for the controller's offers and the Update's base. */
    fun shown(list: TierList, owner: String?, byGame: Boolean) {
        if (list.publishedId != null) refreshStanding(list)
        thoughts.seen()
        publication.loaded(list, byGame)
        moments.learnBase(list, owner, list.id in carrier.going.value)
    }

    /** Finishes the publish that asked for it: a tap becoming two is smaller than a tap that only refuses. */
    fun setCategory(category: String) {
        val publishNext = categoryWanted
        categoryWanted = false
        scope.launch {
            messages.guard("Setting the category") { repository.setCategory(tierListId, category) }
            reload()
            if (publishNext) setPublic(true)
        }
    }

    fun categoryNotChosen() {
        categoryWanted = false
    }

    /**
     * Into the trash from List settings, as Delete does in Your lists: a list out in
     * the community comes down first, or stays here, out, and says so. One out under
     * another account is that account's to take down. [onGone] once it is in the trash.
     */
    fun delete(onGone: () -> Unit) {
        scope.launch {
            val answered = carrier.stop(tierListId)
            // Read after the stop: a first publish that ended meanwhile wrote its id onto the board, not onto the screen's copy.
            val found = repository.getTierListById(tierListId) ?: return@launch
            val list = community.withListSent(found, answered).getOrElse {
                messages.send(UserMessage.PublishedListStillPublic)
                return@launch
            }
            val somebodyElses = publishedByAnotherAccount(accounts, preferences)
            val out = list.rankingOf != null || list.publishedId != null
            if (out && list.publishedId !in somebodyElses) {
                if (takeDown(list).isFailure) {
                    messages.send(UserMessage.PublishedListStillPublic)
                    return@launch
                }
                messages.guard("Recording the list taken down") {
                    repository.setPublished(tierListId, null, null)
                    repository.setRankingOf(tierListId, null)
                }
            }
            if (messages.guard("Deleting the list") { repository.deleteTierLists(listOf(tierListId)) }) onGone()
        }
    }

    private var comparing: Job? = null

    /** Until the answer comes the button stays as it was; an answer for a board moved on since is dropped, as that one is read and asked about too. */
    private fun refreshStanding(list: TierList) {
        comparing?.cancel()
        comparing = scope.launch {
            val behind = runSuspendCatching { repository.isKnownBehind(list) }
                .onFailure { Timber.w(it, "Comparing the published copy failed") }
                .getOrNull()
            if (shown()?.tiers?.withoutNotes() != list.tiers.withoutNotes()) return@launch
            update { it.copy(publishedIsBehind = behind ?: it.publishedIsBehind, updateFilled = everyCardPlaced(list)) }
        }
    }

    /** A ranking comes down from the list it sits beside; a list of its own comes down by its id. */
    private suspend fun takeDown(list: TierList): Result<Published?> {
        val rankingOf = list.rankingOf
        val publishedId = list.publishedId
        return when {
            rankingOf != null -> community.withdrawRanking(rankingOf).map { null }
            publishedId != null -> community.unpublish(publishedId).map { null }.onSuccess { notes.forget(publishedId) }
            else -> Result.success(null)
        }
    }

    /** Out or down. Out, the carrier has written it onto the board already: this is what the screen shows of it. */
    private suspend fun recordPublished(list: TierList, published: Published?) {
        // Asked of the copy this one replaces; the board is read again after.
        comparing?.cancel()
        if (published == null) {
            // Taken down: a trip stopped for it ends with nothing to say.
            endingShown = true
            val recorded = messages.guard("Recording the list taken down") {
                repository.setPublished(tierListId, null, null)
                repository.setRankingOf(tierListId, null)
            }
            if (recorded) showPublished(null, null)
            update { it.copy(awaitingApproval = false, updateReview = null) }
            return
        }
        // Before anything waits: reading the list back would land after the
        // switch stops showing it as pending, and spring it back for a frame.
        showPublished(published, list.newTopicName?.takeIf { published.topicId != null && list.topicId == null })
        update {
            it.copy(
                awaitingApproval = !published.ranking && published.awaitingApproval,
                updateReview = UpdateReview.Waiting.takeIf { published.updateUnderReview },
                // As sent; the reading after says whether the board changed meanwhile.
                publishedIsBehind = false,
                updateFilled = everyCardPlaced(list),
            )
        }
        thoughts.answeredFor()
        if (published.notes == null && !published.ranking) thoughts.refresh()
        // Out on the screen: the switch may stop pending now, not after the board is read back.
        endingHeard()
        announcePublished(list, published)
    }

    /**
     * Out: the sheet has done its work, and the snackbar says the rest. An
     * Update says it on its button (Designer 14.12): ✓ Updated, or Up to date
     * when the list said so already; only pictures left out still need words.
     */
    private suspend fun announcePublished(list: TierList, published: Published) {
        val wasOut = list.publishedId != null || list.rankingOf != null
        if (!wasOut) usage.step(UsageStep.Published)
        if (list.publishedId != null && !published.ranking) {
            moments.done(if (published.unchanged) UpdateDone.UpToDate else UpdateDone.Updated)
            picturesDroppedMessage(published.droppedPictures)?.let { messages.send(it) }
            return
        }
        messages.send(publishedMessage(published, wasOut = wasOut))
    }

    private fun showPublished(published: Published?, waiting: String?) = edit { list ->
        val out = list.copy(
            publishedId = published?.takeUnless { it.ranking }?.id,
            rankingOf = published?.takeIf { it.ranking }?.id,
        )
        val topicId = published?.topicId
        when {
            topicId != null -> out.copy(
                topicId = topicId,
                topicName = list.topicName ?: list.newTopicName ?: published.topicName,
                newTopicName = waiting,
                topicTakenOff = false,
            )
            published != null -> out.copy(topicTakenOff = false)
            else -> out
        }
    }

    /** The list it was out as is not there to replace: the board is private again, and Public makes a new one. */
    private fun forgetPublished() {
        scope.launch {
            val recorded = messages.guard("Forgetting a list that is gone") { repository.setPublished(tierListId, null, null) }
            if (recorded) edit { it.copy(publishedId = null, publishedFingerprint = null) }
        }
    }

    /** A topic the server will not take any more is no topic: the next attempt goes without it. */
    private fun forgetTopic() {
        scope.launch {
            val recorded = messages.guard("Forgetting a refused topic") { repository.setTopic(tierListId, null, null, null) }
            if (recorded) edit { it.copy(topicId = null, topicName = null, newTopicName = null) }
        }
    }

    /** Only the message the list itself can answer is dropped; a server refusal stands until the next attempt. */
    private fun dropSettledError(list: TierList) {
        val settled = publishError == PublishError.NothingToPublish &&
            list.tiers.any { it.items.isNotEmpty() }
        if (settled) publishError = null
    }
}

/** Taking a list down fails in words of its own: "could not publish" would say the opposite of what was asked. */
internal fun publishErrorOf(failure: Throwable, public: Boolean): PublishError = when {
    failure is PublishRefused -> failure.error
    public -> PublishError.Unknown
    failure is IOException -> PublishError.Offline
    else -> PublishError.NotTakenDown
}

/** Held for a moderator says more than where the copy went, and has nothing to view yet. */
private fun publishedMessage(published: Published, wasOut: Boolean): UserMessage = when {
    published.underReview -> picturesDroppedMessage(published.droppedPictures) ?: UserMessage.PublishedUnderReview
    else -> UserMessage.Published(
        updated = wasOut,
        ranking = published.ranking,
        droppedPictures = published.droppedPictures,
        awaitingApproval = published.awaitingApproval,
        updateUnderReview = published.updateUnderReview,
    )
}

/** Longer than any screen takes to show an ending the carrier said; only a trip that said none waits it out. */
private const val ENDING_WAIT_MS = 3_000L
