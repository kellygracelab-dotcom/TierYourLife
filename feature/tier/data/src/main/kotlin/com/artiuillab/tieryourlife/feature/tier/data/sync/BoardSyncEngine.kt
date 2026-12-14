package com.artiuillab.tieryourlife.feature.tier.data.sync

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.core.network.ExpectedUser
import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.tier.data.local.dao.BoardSyncDao
import com.artiuillab.tieryourlife.feature.tier.data.local.dao.IncomingTier
import com.artiuillab.tieryourlife.feature.tier.data.local.dao.Library
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.BoardSyncEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierItemEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierListEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.image.TierImageStore
import com.artiuillab.tieryourlife.feature.tier.data.mapper.coverFocus
import com.artiuillab.tieryourlife.feature.tier.data.mapper.focus
import com.artiuillab.tieryourlife.feature.tier.data.mapper.toCoverImageUrls
import com.artiuillab.tieryourlife.feature.tier.data.mapper.toDomain
import com.artiuillab.tieryourlife.feature.tier.data.mapper.toStoredCoverImageUrls
import com.artiuillab.tieryourlife.feature.tier.data.remote.api.BoardRemoval
import com.artiuillab.tieryourlife.feature.tier.data.remote.api.BoardsApi
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.BoardConflictDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.CoverFocusDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeepBoardRequestDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptBoardDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptBoardRevisionDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptItemDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptOriginDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptTierDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.toDomain
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.toDto
import com.artiuillab.tieryourlife.feature.tier.data.repository.BoardOwnership
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardPicturePreviews
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import com.artiuillab.tieryourlife.feature.tier.domain.model.RankingChoice
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BackupRefusal
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BoardSync
import com.artiuillab.tieryourlife.feature.tier.domain.sync.LocalBoard
import com.artiuillab.tieryourlife.feature.tier.domain.sync.RemoteBoard
import com.artiuillab.tieryourlife.feature.tier.domain.sync.SyncReport
import com.artiuillab.tieryourlife.feature.tier.domain.sync.SyncStep
import com.artiuillab.tieryourlife.feature.tier.domain.sync.SyncedBoard
import com.artiuillab.tieryourlife.feature.tier.domain.sync.planSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import retrofit2.HttpException
import retrofit2.Response
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Carries out a sync run; the thinking is in [planSync], which is pure. A step
 * that throws is logged and the run carries on with the next board -- the next
 * run recomputes from the same lists, so nothing is remembered in between.
 */
@Singleton
class BoardSyncEngine @Inject constructor(
    private val dao: BoardSyncDao,
    private val api: BoardsApi,
    private val accounts: AccountRepository,
    private val json: Json,
    private val images: TierImageStore,
    private val pictures: PictureSync,
    private val preferences: AppPreferences,
    private val deviceName: DeviceName,
    private val community: CommunityRepository,
    private val ownership: BoardOwnership,
    private val lock: SyncLock,
    private val agreed: LastAgreedBoards,
) : BoardSync {

    private val agreements = Agreements(dao, images, agreed)
    private val behind = PublishedBehind(dao, images, community)

    /**
     * One run at a time. The list screen and a returning connection both start
     * one, at launch together; a run that read the boards before the other
     * restored one took the restore for an edit here and sent it back up.
     * Off the main thread whoever asks: a screen's viewModelScope starts runs too (Codex AD32).
     */
    override suspend fun sync(): SyncReport =
        withContext(Dispatchers.Default) { lock.withLock { run() } }.also { report -> runsFinished.tryEmit(report) }

    private val runsFinished = MutableSharedFlow<SyncReport>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    override val finished: Flow<SyncReport> = runsFinished.asSharedFlow()

    override suspend fun unsent(): Set<String> = withContext(Dispatchers.Default) {
        val account = ownership.current()
        if (account.isNullOrBlank() || ownership.holding || !preferences.backUpBoards(account)) return@withContext emptySet()
        val records = dao.syncRecordsOf(account).associateBy { it.listUid }
        val agreed = records.mapValues { it.value.fingerprint }
        val library = dao.libraryOf(account)
        val boards = library.boards
        val fingerprints = fingerprintsOf(library)
        val changed = boards.mapNotNull { board ->
            val now = fingerprints.getValue(board.uid)
            "${board.uid}:$now".takeIf { agreed[board.uid] != now }
        }
        val starred = boards.mapNotNull { board ->
            val record = records[board.uid] ?: return@mapNotNull null
            "${board.uid}:star:${board.star.changedAt}".takeIf { board.star.isNewerThan(record.favouriteChangedAt) }
        }
        val here = boards.mapTo(mutableSetOf()) { it.uid }
        (changed + starred + agreed.keys.filterNot { it in here }.map { "$it:gone" }).toSet()
    }

    /**
     * Only the signed-in account's own boards: another account's, or the ones
     * made without one, are never sent, whoever is signed in. Nothing while a
     * sign-in waits on the question of what becomes of the latter.
     */
    private suspend fun run(): SyncReport {
        val account = ownership.current()
        if (account.isNullOrBlank() || ownership.holding || !preferences.backUpBoards(account)) {
            return SyncReport(signedIn = false)
        }

        // A record without its board would be planned as a delete in the account.
        ownership.reclaim(account)
        var library = dao.libraryOf(account)
        var local = library.boards
        var fingerprints = fingerprintsOf(library)
        val (remote, stars) = readIndex(account)
        claimUnclaimed(account, fingerprints, remote)
        if (!preferences.coverIdsLearned(account)) {
            runSuspendCatching { learnCoverIds(account, remote, fingerprints) }
                .onFailure { failure -> Timber.w(failure, "Not every kept cover was read") }
            library = dao.libraryOf(account)
            local = library.boards
            fingerprints = fingerprintsOf(library)
        }
        val records = dao.syncRecordsOf(account)
        val recorded = records.associateBy { it.listUid }
        val steps = planSync(
            local = local.map { board -> LocalBoard(board.uid, fingerprints.getValue(board.uid), inTrash = board.deletedAt != null) },
            remote = remote.values.toList(),
            synced = records.map { SyncedBoard(it.listUid, it.revision, it.fingerprint, it.remoteFingerprint) },
        ).filterNot { step -> step is SyncStep.Remember && agreesAlready(account, step, fingerprints[step.uid], recorded[step.uid]) }
        agreements.seed(account, local, fingerprints, records)

        // Pictures before boards, so no board ever names a picture the other
        // phone cannot fetch yet.
        runSuspendCatching { pictures.push(account, stopped = { lock.stopAsked }) }
            .onFailure { failure -> Timber.w(failure, "Pictures did not go up") }

        val (carried, refusedBoards, refusedBoard) = carryAll(steps, fingerprints, account)
        val refused = refusedBoards + (if (lock.stopAsked) 0 else settleStars(account, stars)) + (if (lock.stopAsked) 0 else settleBases(account))
        // A run that failed only on the connection says nothing about a board refused before.
        when {
            refusedBoard != null -> preferences.setBoardRefusal(account, refusedBoard.encoded())
            refused == 0 -> preferences.setBoardRefusal(account, null)
        }
        if (!lock.stopAsked) afterTheBoards(account)
        agreements.keepOnly(account, dao.syncRecordsOf(account).map { it.listUid })

        // Only after a complete run: a partial one leaves the account behind,
        // which is what this timestamp is there to report.
        if (refused == 0) {
            preferences.setLastSyncedAtMs(System.currentTimeMillis())
        }

        return SyncReport(signedIn = true, carried = carried, refused = refused)
    }

    /** Written down as it stands: every unchanged board was remembered again on each run (Codex AD32). */
    private fun agreesAlready(account: String, step: SyncStep.Remember, fingerprint: String?, record: BoardSyncEntity?): Boolean =
        record != null &&
            fingerprint != null &&
            record.revision == step.revision &&
            record.fingerprint == fingerprint &&
            record.remoteFingerprint == fingerprint &&
            agreements.standsFor(account, step.uid)

    private data class Carried(val carried: Int, val refused: Int, val refusal: BackupRefusal?)

    /**
     * A Forget of a uid another owner holds here goes last: its record was
     * left when this account's copy came down beside that board, and the
     * copy's Create is what stands in for it in the account. With that Create
     * refused, the old uid stays there until a run gets the copy up.
     */
    private suspend fun carryAll(steps: List<SyncStep>, fingerprints: Map<String, String>, account: String): Carried {
        val othersHere = dao.allBoards().filter { it.ownerUid != account }.mapTo(mutableSetOf()) { it.uid }
        val (replaced, rest) = steps.partition { it is SyncStep.Forget && it.uid in othersHere }
        val ordered = rest + replaced
        var carried = 0
        var refused = 0
        var refusal: BackupRefusal? = null
        val createsFailed = mutableSetOf<String>()
        for ((index, step) in ordered.withIndex()) {
            // Planned from this account's rows; another one signed in since
            // would be handed them. Between steps is where a run can stop
            // for a sign-out without leaving a board half written.
            if (lock.stopAsked || signedInAs() != account) {
                refused += ordered.size - index
                break
            }
            if (step in replaced && waitsOnACreate(account, step.uid, createsFailed, fingerprints.keys)) {
                refused++
            } else {
                runSuspendCatching { carry(step, fingerprints, account) }
                    .onSuccess { carried++ }
                    .onFailure { failure ->
                        refused++
                        if (step is SyncStep.Create) createsFailed += step.uid
                        if (failure is RefusedByAccount) refusal = refusal ?: failure.refusal
                        Timber.w(failure, "Board sync: %s did not go through", step.uid)
                    }
            }
        }
        return Carried(carried, refused, refusal)
    }

    /** On its own copy; a copy from before copies were named after their uid cannot be told, so on any. */
    private fun waitsOnACreate(account: String, uid: String, createsFailed: Set<String>, boardsHere: Set<String>): Boolean {
        val standIn = standInFor(account, uid)
        return if (standIn in boardsHere) standIn in createsFailed else createsFailed.isNotEmpty()
    }

    private suspend fun afterTheBoards(account: String) {
        runSuspendCatching { pictures.pull(account, wantedPictures(account), wantedCovers(account), stopped = { lock.stopAsked }) }
            .onFailure { failure -> Timber.w(failure, "Pictures did not come down") }
        if (lock.stopAsked) return
        runSuspendCatching { forgetWhatIsNoLongerPublished() }
            .onFailure { failure -> Timber.w(failure, "Could not reconcile what is published") }
    }

    /**
     * Drops a published id the account no longer has: a snapshot can vanish
     * without this phone (taken down, or unpublished elsewhere), and a board
     * still claiming to be public hides the one switch that would fix it. Only
     * the account that published an id can drop it: signing into another one
     * must not wipe the first account's lists off its boards.
     */
    private suspend fun forgetWhatIsNoLongerPublished() {
        val account = signedInAs() ?: return
        val boards = dao.boardsOf(account)
        val claimed = boards.mapNotNullTo(mutableSetOf()) { it.publishedId }
        // A board was ever published only with a section chosen.
        val unlinked = boards
            .filter { it.publishedId == null && it.rankingOf == null && it.deletedAt == null && it.category != null }
            .mapTo(mutableSetOf()) { it.uid }
        val published = if (claimed.isEmpty() && unlinked.isEmpty()) {
            emptyList()
        } else {
            community.myPublished().getOrElse { return }
        }
        preferences.rememberStandings(published)
        val mine = published.associate { it.id to it.boardUid }
        val theirs = mine.keys
        relinkPublished(unlinked, mine, claimed).forEach { (uid, publishedId) ->
            Timber.i("A board that lost its published list has it back")
            dao.relinkPublished(account, uid, publishedId)
        }
        val reconciled = reconcilePublished(
            claimed = claimed,
            inAccount = theirs,
            account = account,
            lastAccount = preferences.lastPublishingAccount(),
            owners = preferences.publishedOwners(),
        )
        if (reconciled.forget.isNotEmpty()) {
            Timber.i("%d published list(s) are no longer in the account", reconciled.forget.size)
            dao.forgetPublished(account, reconciled.forget.toList())
        }
        preferences.setPublishedOwners(reconciled.owners)
        preferences.setLastPublishingAccount(account)
        behind.mark(account, boards, published)
    }

    private suspend fun signedInAs(): String? = (accounts.account.first() as? Account.SignedIn)?.recordKey

    /** Every board's fingerprint from one read of the library. */
    private fun fingerprintsOf(library: Library): Map<String, String> {
        val tiersByBoard = library.tiers.groupBy { it.tierListId }
        val boardOfTier = library.tiers.associate { it.id to it.tierListId }
        val itemsByBoard = library.items.groupBy { boardOfTier[it.tierId] }
        return library.boards.associate { board ->
            board.uid to BoardFingerprint.of(board, tiersByBoard[board.id].orEmpty(), itemsByBoard[board.id].orEmpty(), images::pictureIdOf)
        }
    }

    /**
     * QA A13: a build before `coverPictureId` read past it, so a board it took
     * from the account holds no cover here and a record saying the two agree.
     * Each kept board is read once more. One unchanged here takes the
     * account's version; one changed here takes only the cover, when it has
     * none of its own. Until every read has worked, boards go up without the
     * field, which keeps the account's cover (coverAsLearned).
     */
    private suspend fun learnCoverIds(account: String, remote: Map<String, RemoteBoard>, fingerprints: Map<String, String>) {
        val records = dao.syncRecordsOf(account).filter { it.listUid in fingerprints && remote[it.listUid]?.deleted == false }
        val gate = Semaphore(COVER_READS_AT_ONCE)
        val read = coroutineScope {
            records.map { record ->
                async { gate.withPermit { runSuspendCatching { api.board(record.listUid) }.getOrNull() } }
            }.awaitAll()
        }
        records.zip(read).forEach { (record, theirs) ->
            if (lock.stopAsked) return
            val incoming = theirs?.takeUnless { it.deleted } ?: return@forEach
            val pictureId = incoming.coverPictureId ?: return@forEach
            if (fingerprints[record.listUid] == record.fingerprint) {
                takeOver(account, incoming, planned = record.fingerprint)
            } else {
                dao.learnCover(record.listUid, images.pathFor(pictureId))
            }
        }
        if (null !in read) preferences.setCoverIdsLearned(account)
    }

    private suspend fun claimUnclaimed(
        account: String,
        fingerprints: Map<String, String>,
        remote: Map<String, RemoteBoard>,
    ) {
        // Rows for another owner's boards wait for that owner's first run.
        val othersBoards = dao.allBoards().filter { it.ownerUid != account }.mapTo(mutableSetOf()) { it.uid }
        val unclaimed = dao.syncRecordsOf(BoardSyncEntity.UNCLAIMED).filterNot { it.listUid in othersBoards }
        if (unclaimed.isEmpty()) return
        val claimed = claimable(unclaimed, fingerprints, remote)
        dao.claim(considered = unclaimed.map { it.listUid }, claimed = claimed.map { it.copy(account = account) })
        Timber.i("Claimed %d of %d unclaimed sync record(s)", claimed.size, unclaimed.size)
    }

    /** Read from the database each run, so a download that failed last week is tried again. */
    private suspend fun wantedPictures(account: String): Map<String, String> = dao.itemsOfBoardsOf(account)
        .mapNotNull { item ->
            val pictureId = images.pictureIdOf(item.imageUrl) ?: return@mapNotNull null
            item.uid to pictureId
        }
        .toMap()

    private suspend fun wantedCovers(account: String): Set<String> =
        dao.coverUrlsOf(account).mapNotNullTo(mutableSetOf(), images::pictureIdOf)

    private data class Index(val boards: Map<String, RemoteBoard>, val stars: Map<String, BoardStar>)

    private suspend fun readIndex(account: String): Index {
        val found = mutableMapOf<String, RemoteBoard>()
        val stars = mutableMapOf<String, BoardStar>()
        var after: String? = null
        do {
            val page = api.index(ExpectedUser(account), after)
            page.boards.forEach { summary ->
                found[summary.uid] = RemoteBoard(
                    uid = summary.uid,
                    revision = summary.revision,
                    deleted = summary.deleted,
                    fingerprint = summary.fingerprint,
                    forever = summary.deleted && summary.removal == BoardRemoval.FOREVER,
                )
                if (!summary.deleted) stars[summary.uid] = summary.star
            }
            after = page.next
        } while (after != null)
        return Index(found, stars)
    }

    /**
     * The star is in no fingerprint, so no step above carries a change of it
     * alone, and starring is never an edit to publish. Each side takes the
     * later change; one made here goes up with the board as agreed, which the
     * account takes for the star alone.
     */
    private suspend fun settleStars(account: String, stars: Map<String, BoardStar>): Int {
        val records = dao.syncRecordsOf(account).associateBy { it.listUid }
        var refused = 0
        val starred = dao.boardsOf(account).filter { it.uid in records && it.uid in stars }
        for (board in starred) {
            if (lock.stopAsked || signedInAs() != account) break
            runSuspendCatching { settleStar(account, board, records.getValue(board.uid), stars.getValue(board.uid)) }.onFailure { failure ->
                refused++
                Timber.w(failure, "Board sync: the star on %s did not go through", board.uid)
            }
        }
        return refused
    }

    private suspend fun settleStar(account: String, board: TierListEntity, record: BoardSyncEntity, there: BoardStar) {
        val here = board.star
        val star = laterStar(here, there)
        if (star != here) dao.replaceStar(board.id, star.at, star.changedAt, board.favouritedAt, board.favouriteChangedAt)
        val known = listOfNotNull(record.favouriteChangedAt, there.changedAt).maxOrNull()
        when {
            // An edit since goes up with its own step next run, the star with it.
            star.isNewerThan(known) && fingerprintOf(board) == record.fingerprint ->
                send(account, board.uid, basedOn = record.revision, starOnly = true)
            known != record.favouriteChangedAt -> dao.remember(record.copy(favouriteChangedAt = known))
        }
    }

    /**
     * An Update's base is in no fingerprint either: it moves when the list is
     * published, not when the board is edited. A newer one than the account
     * was given goes up alone, so another phone edits from it; a board with an
     * edit of its own takes it up with that edit.
     */
    private suspend fun settleBases(account: String): Int {
        val records = dao.syncRecordsOf(account).associateBy { it.listUid }
        var refused = 0
        val behind = dao.boardsOf(account).filter { board ->
            val base = board.publishedRevision?.takeIf { board.publishedId != null && board.deletedAt == null }
            board.uid in records && base != null && base != preferences.sentBase(account, board.uid)
        }
        for (board in behind) {
            if (lock.stopAsked || signedInAs() != account) break
            val record = records.getValue(board.uid)
            if (fingerprintOf(board) != record.fingerprint) continue
            runSuspendCatching { send(account, board.uid, basedOn = record.revision, starOnly = true) }.onFailure { failure ->
                refused++
                Timber.w(failure, "Board sync: the base of %s did not go through", board.uid)
            }
        }
        return refused
    }

    private suspend fun carry(step: SyncStep, fingerprints: Map<String, String>, account: String) {
        when (step) {
            is SyncStep.Create -> send(account, step.uid, basedOn = null)
            is SyncStep.Update -> send(account, step.uid, basedOn = step.basedOn)
            is SyncStep.Revive -> send(account, step.uid, basedOn = step.basedOn)
            is SyncStep.KeepBoth -> {
                // Theirs comes down first, so it is safe here even if the
                // write below never happens.
                val theirs = api.board(step.uid)
                if (agreements.isOurOwnLastWrite(account, theirs) || !agreements.merge(account, theirs, ::settleText)) keepBeside(account, theirs)
                send(account, step.uid, basedOn = theirs.revision)
            }
            is SyncStep.Restore -> takeOver(account, api.board(step.uid), planned = fingerprints[step.uid])
            is SyncStep.Adopt -> adopt(account, api.board(step.uid))
            is SyncStep.TrashLocal -> trashHere(account, step.uid, step.revision, planned = fingerprints[step.uid])
            is SyncStep.DeleteLocal -> deleteHere(account, step.uid, planned = fingerprints[step.uid])
            is SyncStep.Forget -> {
                api.forget(step.uid, BoardRemoval.FOREVER, ExpectedUser(account))
                dao.forget(account, step.uid)
            }
            is SyncStep.DropRecord -> dao.forget(account, step.uid)
            is SyncStep.Remember -> remember(account, step.uid, step.revision, fingerprints.getValue(step.uid))
        }
    }

    /**
     * Thrown away on another phone. Into the trash here and no further: only
     * the person empties it. The record moves on to the marker rather than
     * going, or the next run reads the marker as never agreed on and sends the
     * board back up. Not if it was edited since the plan: then the edit goes
     * up over the marker next run.
     */
    private suspend fun trashHere(account: String, uid: String, revision: Int, planned: String?) = dao.together {
        val board = dao.boardByUid(uid)
        if (board == null || (planned != null && fingerprintOf(board) != planned)) return@together
        if (board.deletedAt == null) dao.trashBoard(uid, System.currentTimeMillis())
        val trashed = dao.boardByUid(uid) ?: return@together
        remember(account, uid, revision, fingerprintOf(trashed))
    }

    /** Deleted for good elsewhere. Not if it was edited since the plan: the next run looks again. */
    private suspend fun deleteHere(account: String, uid: String, planned: String?) = dao.together {
        val board = dao.boardByUid(uid) ?: return@together
        if (planned != null && fingerprintOf(board) != planned) return@together
        dao.deleteBoardByUid(uid)
        dao.forget(account, uid)
    }

    /**
     * The account's version as a copy beside ours, and with it the record of
     * agreeing on that version: should our write then be refused for good, the
     * next run only sends ours again instead of bringing down another copy.
     * A marker is not a board, so there is nothing to keep beside; nor is our
     * own write whose answer never came (the network went, the app was stopped):
     * that is only agreed on, and the board here goes up over it.
     */
    private suspend fun keepBeside(account: String, theirs: KeptBoardDto) {
        if (theirs.deleted) return
        dao.together {
            if (!agreements.isOurOwnLastWrite(account, theirs)) adopt(account, theirs, asCopy = true)
            remember(account, theirs.uid, theirs.revision, theirs.fingerprint.orEmpty(), theirs.fingerprint, theirs.favouriteChangedAt, agreements.sideOf(theirs))
        }
    }

    /**
     * On a refused write the account's copy is kept beside ours under a new
     * uid, then ours goes up against the revision the refusal named. The
     * fingerprint is of what goes up, not of what the run started with: an
     * edit in between, recorded under the older one, went up again next run.
     */
    private suspend fun send(account: String, uid: String, basedOn: Int?, starOnly: Boolean = false, merged: Boolean = false) {
        val board = dao.boardByUid(uid)?.let { read ->
            settleText(read)
            dao.boardByUid(uid)
        } ?: return
        val tiers = dao.tiersOf(board.id)
        val items = dao.itemsOf(board.id)
        val fingerprint = BoardFingerprint.of(board, tiers, items, images::pictureIdOf)
        val learned = preferences.coverIdsLearned(account)
        val answer = api.keepAsSent(agreements, account, uid, request(board, tiers, items, fingerprint, basedOn).coverAsLearned(learned))

        if (answer.isSuccessful) {
            val kept = answer.body() ?: error("The account kept $uid but named no revision")
            remember(account, uid, kept.revision, fingerprint, accountStar = board.star.changedAt, side = BoardSide(board, tiers, items))
            baseSent(account, board)
            return sendCopies(account, kept, fingerprint, learned)
        }
        // Thrown rather than logged and returned: the run counts it as refused,
        // so the last-synced time stays put and the stuck banner can show.
        val refusal = refusalOf(answer)
        val theirs = refusal?.board?.takeIf { answer.code() == HTTP_CONFLICT } ?: throw refused(answer, refusal, board.title, tiers.size)

        // Our own board coming back: the last write's answer never arrived.
        // Same content, so take the missed number and stop -- otherwise a
        // kill at the wrong moment leaves a copy of your own board every time.
        // Or the same board with only the star moved on elsewhere.
        if (!theirs.deleted && theirs.fingerprint != null && theirs.fingerprint == fingerprint) {
            val again = request(board, tiers, items, fingerprint, basedOn = theirs.revision).coverAsLearned(learned)
            return keepTheLaterStar(account, board, theirs, fingerprint, again)
        }
        // Edited elsewhere since: the next run takes that first, and a star is no reason for a second board.
        if (starOnly) return
        if (!merged && agreements.merge(account, theirs, ::settleText)) return send(account, uid, basedOn = theirs.revision, merged = true)

        // Thrown away elsewhere meanwhile: ours was being sent because it
        // changed here, and that outweighs the delete.
        keepBeside(account, theirs)
        val second = api.keepAsSent(agreements, account, uid, request(board, tiers, items, fingerprint, basedOn = theirs.revision).coverAsLearned(learned))
        if (!second.isSuccessful) throw refused(second, refusalOf(second), board.title, tiers.size)
        second.body()?.let { kept ->
            remember(account, uid, kept.revision, fingerprint, accountStar = board.star.changedAt, side = BoardSide(board, tiers, items))
            baseSent(account, board)
            sendCopies(account, kept, fingerprint, learned)
        }
    }

    /** What the account holds now: the base a write carried. One that said none leaves the account's as it was. */
    private fun baseSent(account: String, board: TierListEntity) {
        board.publishedRevision?.takeIf { board.publishedId != null }?.let { preferences.setSentBase(account, board.uid, it) }
    }

    /** [board] and [theirs] agree but for the star: each takes the later one, and a later one here goes up again. */
    private suspend fun keepTheLaterStar(account: String, board: TierListEntity, theirs: KeptBoardDto, fingerprint: String, again: KeepBoardRequestDto) {
        val here = board.star
        val star = laterStar(here, theirs.star)
        if (star != here) {
            dao.replaceStar(board.id, star.at, star.changedAt, board.favouritedAt, board.favouriteChangedAt)
            return remember(account, board.uid, theirs.revision, fingerprint, accountStar = theirs.favouriteChangedAt)
        }
        if (!here.isNewerThan(theirs.favouriteChangedAt)) {
            return remember(account, board.uid, theirs.revision, fingerprint, accountStar = theirs.favouriteChangedAt)
        }
        val answer = api.keepAsSent(agreements, account, board.uid, again)
        if (!answer.isSuccessful) throw refused(answer, refusalOf(answer), board.title, again.tiers.size)
        val kept = answer.body() ?: error("The account kept ${board.uid} but named no revision")
        remember(account, board.uid, kept.revision, fingerprint, accountStar = here.changedAt)
        baseSent(account, board)
    }

    /**
     * The account now shows some of the board's catalogue pictures from its
     * own copies, without moving its revision or fingerprint. The board here
     * takes the same addresses and goes up again as an ordinary edit, so this
     * phone shows the copy and agrees with the account on what it holds. Not
     * if it was edited since it went up: that edit goes next run, and the
     * account names the copies again then.
     */
    private suspend fun sendCopies(account: String, first: KeptBoardRevisionDto, firstFingerprint: String, learned: Boolean) {
        var round: Pair<KeptBoardRevisionDto, String>? = first to firstFingerprint
        repeat(COPY_ROUNDS) {
            round = round?.let { (kept, sent) -> sendCopiesOnce(account, kept, sent, learned) }
        }
    }

    /** One round of [sendCopies]: what the account answered, and the fingerprint of what went up; null when nothing did. */
    private suspend fun sendCopiesOnce(account: String, kept: KeptBoardRevisionDto, sent: String, learned: Boolean): Pair<KeptBoardRevisionDto, String>? {
        val board = kept.takeIf { it.copies.isNotEmpty() && !lock.stopAsked }?.let { takeCopies(it.uid, it.copies, sent) } ?: return null
        val tiers = dao.tiersOf(board.id)
        val items = dao.itemsOf(board.id)
        val fingerprint = BoardFingerprint.of(board, tiers, items, images::pictureIdOf)
        val answer = api.keepAsSent(agreements, account, kept.uid, request(board, tiers, items, fingerprint, basedOn = kept.revision).coverAsLearned(learned))
        if (!answer.isSuccessful) throw refused(answer, refusalOf(answer), board.title, tiers.size)
        val next = answer.body() ?: error("The account kept ${kept.uid} but named no revision")
        remember(account, next.uid, next.revision, fingerprint, accountStar = board.star.changedAt, side = BoardSide(board, tiers, items))
        return next to fingerprint
    }

    /** The board with the copies in place, or null when it changed since [sent] or nothing on it moved. */
    private suspend fun takeCopies(uid: String, copies: Map<String, String>, sent: String): TierListEntity? {
        var taken: TierListEntity? = null
        dao.together {
            val board = dao.boardByUid(uid)?.takeIf { fingerprintOf(it) == sent } ?: return@together
            val moved = withCopies(board, dao.itemsOf(board.id), copies) ?: return@together
            if (moved.board != board) dao.updateBoard(moved.board)
            moved.items.forEach { dao.updateItem(it) }
            taken = dao.boardByUid(uid)
        }
        if (taken != null) copies.forEach { (catalogue, ours) -> CardPicturePreviews.copied(catalogue, ours) }
        return taken
    }

    private fun refusalOf(answer: Response<*>): BoardConflictDto? {
        val body = answer.errorBody()?.string() ?: return null
        return runSuspendCatching { json.decodeFromString<BoardConflictDto>(body) }.getOrNull()
    }

    /**
     * The account keeps text with whitespace collapsed and cut to its limits.
     * Written so here before it goes up, so this phone holds what every other
     * one will: otherwise the next pull rewrote what was typed here, and a lost
     * record of agreeing turned the difference into a second board.
     */
    private suspend fun settleText(board: TierListEntity) {
        KeptText.clean(board.title, KeptText.TITLE)?.takeIf { it != board.title }?.let { dao.settleBoardTitle(board.id, board.title, it) }
        dao.tiersOf(board.id).forEach { tier ->
            KeptText.clean(tier.label, KeptText.TITLE)?.takeIf { it != tier.label }?.let { dao.settleTierLabel(tier.id, tier.label, it) }
            tier.caption?.let { caption ->
                val clean = KeptText.clean(caption, KeptText.CAPTION)
                if (clean != caption) dao.settleTierCaption(tier.id, caption, clean)
            }
        }
        dao.itemsOf(board.id).forEach { item ->
            val kept = keptTitleOf(item)
            if (kept != item.title) dao.settleItemTitle(item.id, item.title, kept)
            item.credit?.let { credit ->
                val clean = KeptText.clean(credit, KeptText.CREDIT)
                if (clean != credit) dao.settleItemCredit(item.id, credit, clean)
            }
        }
    }

    /**
     * The account's copy replaces what is here, uid and all -- unless the
     * board was edited since the plan was made: that edit stays, and the next
     * run sees a change on both sides and keeps both. A marker in its place
     * means it was thrown away meanwhile.
     */
    private suspend fun takeOver(account: String, incoming: KeptBoardDto, planned: String?) {
        if (incoming.deleted) return trashHere(account, incoming.uid, incoming.revision, planned)
        // Gone since the plan: deleted for good here, and the next run forgets it.
        val existing = dao.boardByUid(incoming.uid) ?: return if (planned == null) adopt(account, incoming) else Unit
        dao.together {
            val now = dao.boardByUid(incoming.uid) ?: return@together
            if (planned != null && fingerprintOf(now) != planned) {
                Timber.i("A board edited during the run keeps its edit")
                return@together
            }
            dao.replaceContents(incoming.toEntity(existing.id, existing.uid, images::pathFor).keepingLocalFieldsOf(now), incoming.tiers(images::pathFor))
            incoming.publishedRevision?.let { preferences.setSentBase(account, incoming.uid, it) }
            val stored = dao.boardByUid(incoming.uid) ?: return@together
            remember(account, incoming.uid, incoming.revision, fingerprintOf(stored), incoming.fingerprint, incoming.favouriteChangedAt)
        }
    }

    /**
     * As itself when it is news from another device; as a copy with a new uid
     * when it lost to the board already here -- two boards a person can sort
     * out, a silent overwrite they cannot. A marker is not a board.
     */
    private suspend fun adopt(account: String, incoming: KeptBoardDto, asCopy: Boolean = false) {
        if (incoming.deleted) return
        val uid = if (asCopy) UUID.randomUUID().toString() else incoming.uid
        val fresh = if (asCopy) incoming.freshUids() else null
        var here: TierListEntity? = null
        dao.together {
            // Asked in the same write as the insert: a board that took the uid
            // since the plan is met here, not by a failed insert.
            here = if (asCopy) null else dao.boardByUid(uid)
            if (here != null) return@together
            val board = incoming.toEntity(id = 0, uid = uid, pathFor = images::pathFor)
            dao.addBoard(
                board = board.copy(
                    // Null rather than a placeholder: the wording belongs to the screen.
                    arrivedFrom = if (asCopy) incoming.deviceName else null,
                    // A copy is not the published list; two boards pointing at one
                    // published id would fight over it on the next publish.
                    publishedId = if (asCopy) null else incoming.publishedId,
                    ownerUid = account,
                    play = if (fresh == null) board.play else fresh.play(board.play),
                ),
                // Renamed: every uid is unique and the original board still holds them.
                tiers = incoming.tiers(images::pathFor, fresh),
            )
            if (asCopy) return@together
            incoming.publishedRevision?.let { preferences.setSentBase(account, uid, it) }
            val stored = dao.boardByUid(uid) ?: return@together
            remember(account, uid, incoming.revision, fingerprintOf(stored), incoming.fingerprint, incoming.favouriteChangedAt)
        }
        val taken = here ?: return
        if (taken.ownerUid == account && !taken.draft) {
            // This account's own, come down meanwhile: the next run plans from what is here.
            Timber.i("A board came down meanwhile and is not adopted twice")
            return
        }
        adoptBesideAnotherOwners(account, incoming)
    }

    /**
     * The uid is another owner's board here, which happens when one account's
     * boards were once sent into another. This account's copy comes down under
     * a new uid, and the record left for the old one makes the next run tell
     * the account it is gone from here; the new uid goes up in its place.
     */
    private suspend fun adoptBesideAnotherOwners(account: String, incoming: KeptBoardDto) = dao.together {
        val uid = standInFor(account, incoming.uid).takeIf { dao.boardByUid(it) == null } ?: UUID.randomUUID().toString()
        val fresh = incoming.freshUids()
        val board = incoming.toEntity(id = 0, uid = uid, pathFor = images::pathFor)
        dao.addBoardRemembering(
            board = board.copy(publishedId = null, ownerUid = account, play = fresh.play(board.play)),
            tiers = incoming.tiers(images::pathFor, fresh),
            record = BoardSyncEntity(
                account = account,
                listUid = incoming.uid,
                revision = incoming.revision,
                fingerprint = incoming.fingerprint.orEmpty(),
                remoteFingerprint = incoming.fingerprint,
                syncedAt = System.currentTimeMillis(),
                favouriteChangedAt = incoming.favouriteChangedAt,
            ),
        )
    }

    /**
     * [accountStar]: when the account's star last changed, if this write or read tells; otherwise the one heard before stays.
     * [side]: what was agreed on, when it is not the board here as it stands.
     */
    @Suppress("LongParameterList")
    private suspend fun remember(
        account: String,
        uid: String,
        revision: Int,
        fingerprint: String,
        remoteFingerprint: String? = fingerprint,
        accountStar: Long? = UNHEARD,
        side: BoardSide? = null,
    ) {
        dao.remember(
            BoardSyncEntity(
                account = account,
                listUid = uid,
                revision = revision,
                fingerprint = fingerprint,
                remoteFingerprint = remoteFingerprint,
                syncedAt = System.currentTimeMillis(),
                favouriteChangedAt = if (accountStar == UNHEARD) dao.syncRecordOf(account, uid)?.favouriteChangedAt else accountStar,
            ),
        )
        agreements.agreed(account, uid, fingerprint, side)
    }

    private suspend fun fingerprintOf(board: TierListEntity): String =
        BoardFingerprint.of(board, dao.tiersOf(board.id), dao.itemsOf(board.id), images::pictureIdOf)

    private fun request(
        board: TierListEntity,
        tiers: List<TierEntity>,
        items: List<TierItemEntity>,
        fingerprint: String,
        basedOn: Int?,
    ): KeepBoardRequestDto {
        val uidByTierId = tiers.associate { it.id to it.uid }
        val coverPictureId = images.pictureIdOf(board.coverImageUrl)
        val star = board.star
        return KeepBoardRequestDto(
            basedOn = basedOn,
            deviceName = deviceName.current(),
            fingerprint = fingerprint,
            title = board.title,
            displayMode = board.displayMode,
            category = board.category,
            coverImageUrl = board.coverImageUrl.takeIf { coverPictureId == null },
            coverImageUrls = board.coverImageUrls.toCoverImageUrls(),
            coverPictureId = coverPictureId?.let { JsonPrimitive(it) } ?: JsonNull,
            coverFocus = board.coverFocus()?.let { CoverFocusDto(it.x, it.y, it.zoom) },
            authorName = board.authorName,
            publishedId = board.publishedId,
            publishedRevision = board.publishedRevision?.takeIf { board.publishedId != null },
            topicId = board.topicId,
            takenFrom = board.takenFrom,
            origin = board.takenFrom?.let { listId -> board.originVersion?.let { KeptOriginDto(listId, it) } },
            rankingChoice = RankingChoice.fromWire(board.rankingChoice)?.wireName,
            deletedAt = board.deletedAt,
            anonymous = true.takeIf { board.anonymous },
            play = keptPlay(board.play, json) ?: JsonNull,
            favouritedAt = star.changedAt?.let { star.at?.let(::JsonPrimitive) ?: JsonNull },
            favouriteChangedAt = star.changedAt,
            tiers = tiers.map { tier ->
                KeptTierDto(
                    uid = tier.uid,
                    position = tier.position,
                    label = tier.label,
                    caption = tier.caption,
                    colorLight = tier.colorLight,
                    colorDark = tier.colorDark,
                    isPool = tier.isPool,
                )
            },
            items = items.mapNotNull { item ->
                val tierUid = uidByTierId[item.tierId] ?: return@mapNotNull null
                KeptItemDto(
                    uid = item.uid,
                    pictureId = images.pictureIdOf(item.imageUrl),
                    tierUid = tierUid,
                    position = item.position,
                    title = keptTitleOf(item),
                    imageUrl = item.imageUrl,
                    source = item.source,
                    deletedAt = item.deletedAt,
                    credit = item.credit,
                    sourceIndex = item.sourceIndex?.takeIf { it in 0 until MAX_SOURCE_CARDS },
                    attribution = item.attribution?.toDto(),
                    pictureFocus = item.focus()?.let { CoverFocusDto(it.x, it.y, it.zoom) },
                )
            },
        )
    }

    private fun keptTitleOf(item: TierItemEntity): String =
        KeptText.cardTitle(item.title, KeptText.isKeptPicture(images.pictureIdOf(item.imageUrl), item.imageUrl))

    private companion object {
        const val COVER_READS_AT_ONCE = 4

        /** For [remember]: this write tells nothing of the account's star. */
        const val UNHEARD = Long.MIN_VALUE

        /** The account copies up to 40 new pictures a write; the rest come with later writes or its daily upkeep. */
        const val COPY_ROUNDS = 3
    }
}

private fun refused(answer: Response<*>, refusal: BoardConflictDto?, title: String, tierCount: Int): Exception {
    val reason = when {
        // Told by the board as well as by the words: an undo can take a board past the cap.
        answer.code() == HTTP_TOO_LARGE && (refusal?.error == TOO_MANY_TIERS || tierCount > TierList.MAX_RANKED_TIERS + 1) ->
            BackupRefusal.Reason.TooManyTiers
        answer.code() == HTTP_TOO_LARGE && refusal?.error == TOO_MANY_TRASHED -> BackupRefusal.Reason.TooManyTrashed
        answer.code() == HTTP_TOO_LARGE && refusal?.error == TOO_MANY_ITEMS -> BackupRefusal.Reason.TooManyCards
        answer.code() == HTTP_TOO_LARGE -> BackupRefusal.Reason.TooLarge
        answer.code() == HTTP_CONFLICT && refusal?.code == TOO_MANY_BOARDS -> BackupRefusal.Reason.TooManyBoards
        answer.code() == HTTP_BAD_REQUEST -> BackupRefusal.Reason.NotAccepted
        else -> return HttpException(answer)
    }
    return RefusedByAccount(BackupRefusal(boardTitle = title, reason = reason), HttpException(answer))
}

private const val HTTP_BAD_REQUEST = 400
private const val HTTP_CONFLICT = 409
private const val HTTP_TOO_LARGE = 413
private const val TOO_MANY_BOARDS = "TOO_MANY_BOARDS"

/** What `/boards` names as the limit in a 413 for a board over its tiers. */
private const val TOO_MANY_TIERS = "Too many tiers"
private const val TOO_MANY_ITEMS = "Too many items"
private const val TOO_MANY_TRASHED = "Too many items in the trash"

/** A write the account turns away for what the board is; trying again changes nothing until the board does. */
internal class RefusedByAccount(val refusal: BackupRefusal, cause: HttpException) : Exception(cause.message, cause)

private const val REFUSAL_SEPARATOR = "\n"
private const val MAX_SOURCE_CARDS = 2000

/** As [AppPreferences.boardRefusal] keeps it. */
internal fun BackupRefusal.encoded(): String = "${reason.name}$REFUSAL_SEPARATOR$boardTitle"

internal fun backupRefusalOf(encoded: String?): BackupRefusal? {
    val (reason, title) = encoded?.split(REFUSAL_SEPARATOR, limit = 2)?.takeIf { it.size == 2 } ?: return null
    val known = BackupRefusal.Reason.entries.firstOrNull { it.name == reason } ?: return null
    return BackupRefusal(boardTitle = title, reason = known)
}

/** The game as it came down, to go back up as it came; text that no longer reads as JSON is not worth a refused board. */
internal fun keptPlay(stored: String?, json: Json): JsonElement? = stored?.let {
    runCatching { json.parseToJsonElement(it) }
        .onFailure { failure -> Timber.w(failure, "A kept game no longer reads") }
        .getOrNull()
}

/**
 * What the account never holds stays as this phone had it: the topic, where a
 * copy came from, what was last published. Without this every pulled change
 * wiped them. The star the account does hold, and the later change of it wins.
 */
internal fun TierListEntity.keepingLocalFieldsOf(here: TierListEntity): TierListEntity {
    val star = laterStar(here.star, BoardStar(favouritedAt, favouriteChangedAt))
    return keepingLocalOnlyFieldsOf(here).copy(favouritedAt = star.at, favouriteChangedAt = star.changedAt)
}

private fun TierListEntity.keepingLocalOnlyFieldsOf(here: TierListEntity) = copy(
    publishedFingerprint = here.publishedFingerprint,
    // The base belongs to the content it came with: theirs when they said one, ours for the same list when they did not.
    publishedRevision = publishedRevision ?: here.publishedRevision.takeIf { publishedId == here.publishedId },
    topicId = topicId ?: here.topicId,
    topicName = here.topicName.takeIf { (topicId ?: here.topicId) == here.topicId },
    newTopicName = here.newTopicName,
    takenFrom = takenFrom ?: here.takenFrom,
    originVersion = originVersion ?: here.originVersion,
    rankingChoice = rankingChoice ?: here.rankingChoice,
    rankingOf = here.rankingOf,
    arrivedFrom = here.arrivedFrom,
    ownerUid = here.ownerUid,
)

private val KeptBoardDto.keptFocus: CoverFocus?
    get() = coverFocus?.takeIf { coverPictureId != null || coverImageUrl != null }
        ?.let { CoverFocus(it.x, it.y, it.zoom).inRange() }

internal fun KeptBoardDto.toEntity(id: Long, uid: String, pathFor: (String) -> String) = TierListEntity(
    id = id,
    title = title,
    deletedAt = deletedAt,
    displayMode = displayMode,
    publishedId = publishedId,
    publishedRevision = publishedRevision?.takeIf { publishedId != null },
    topicId = topicId,
    authorName = authorName,
    category = category,
    // As a card's picture: the path it will live at once fetched.
    coverImageUrl = coverPictureId?.let(pathFor) ?: coverImageUrl,
    coverImageUrls = coverImageUrls.toStoredCoverImageUrls(),
    coverFocusX = keptFocus?.x,
    coverFocusY = keptFocus?.y,
    coverFocusZoom = keptFocus?.zoom,
    uid = uid,
    anonymous = anonymous,
    play = play?.toString(),
    takenFrom = origin?.listId ?: takenFrom,
    originVersion = origin?.version?.takeIf { it >= 0 },
    rankingChoice = RankingChoice.fromWire(rankingChoice)?.wireName,
    favouritedAt = favouritedAt,
    favouriteChangedAt = favouriteChangedAt,
)

/** Before every kept cover was read, a null could clear one this phone never saw; left out, the account keeps it. */
private fun KeepBoardRequestDto.coverAsLearned(learned: Boolean) =
    if (learned || coverPictureId != JsonNull) this else copy(coverPictureId = null)

/** A card naming a tier that is not here is dropped, not guessed at; the account never stores one. */
private fun KeptBoardDto.freshUids() = FreshUids(tiers.map { it.uid }, items.map { it.uid })

internal fun KeptBoardDto.tiers(
    pathFor: (String) -> String,
    renamed: FreshUids? = null,
): List<IncomingTier> {
    val itemsByTierUid = items.groupBy { it.tierUid }
    return tiers.sortedBy { it.position }.mapIndexed { index, tier ->
        IncomingTier(
            tier = TierEntity(
                id = index.toLong(),
                tierListId = 0,
                position = tier.position,
                label = tier.label,
                colorLight = tier.colorLight,
                colorDark = tier.colorDark,
                isPool = tier.isPool,
                caption = tier.caption,
                uid = renamed?.tiers?.get(tier.uid) ?: tier.uid,
            ),
            items = itemsByTierUid[tier.uid].orEmpty().sortedBy { it.position }.map { item ->
                val imageUrl = item.pictureId?.let(pathFor) ?: item.imageUrl
                val focus = item.pictureFocus?.takeIf { imageUrl != null }?.let { CoverFocus(it.x, it.y, it.zoom).inRange() }
                TierItemEntity(
                    tierId = index.toLong(),
                    position = item.position,
                    // The stand-in a card with a picture went up under before the account took nameless ones.
                    title = item.title.takeUnless { it == KeptText.UNTITLED_CARD && KeptText.isKeptPicture(item.pictureId, item.imageUrl) }.orEmpty(),
                    // Written as the path it will live at once fetched; until
                    // then the tile shows the title, like any card without one.
                    imageUrl = imageUrl,
                    source = item.source,
                    deletedAt = item.deletedAt,
                    uid = renamed?.items?.get(item.uid) ?: item.uid,
                    credit = item.credit,
                    sourceIndex = item.sourceIndex?.takeIf { it in 0 until MAX_SOURCE_CARDS },
                    attribution = item.attribution?.toDomain(),
                    focusX = focus?.x,
                    focusY = focus?.y,
                    focusZoom = focus?.zoom,
                )
            },
        )
    }
}

/**
 * The uid [account]'s copy of [uid] takes when [uid] is another owner's board
 * here: the same on every run, so the Forget of [uid] can wait on that copy's Create.
 */
internal fun standInFor(account: String, uid: String): String =
    UUID.nameUUIDFromBytes("$account\n$uid".toByteArray()).toString()

/** Every write goes through here: what it sends is kept first, so a lost answer is still known as ours. */
private suspend fun BoardsApi.keepAsSent(agreements: Agreements, account: String, uid: String, request: KeepBoardRequestDto): Response<KeptBoardRevisionDto> {
    agreements.sending(account, uid, request.fingerprint)
    return keep(uid, request)
}
