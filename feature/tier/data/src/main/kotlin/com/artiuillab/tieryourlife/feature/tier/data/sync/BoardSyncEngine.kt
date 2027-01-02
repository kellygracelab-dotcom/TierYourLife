package com.artiuillab.tieryourlife.feature.tier.data.sync

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.core.network.ExpectedUser
import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.tier.data.local.dao.BoardSyncDao
import com.artiuillab.tieryourlife.feature.tier.data.local.dao.Library
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.BoardSyncEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierItemEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierListEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.image.TierImageStore
import com.artiuillab.tieryourlife.feature.tier.data.remote.api.BoardRemoval
import com.artiuillab.tieryourlife.feature.tier.data.remote.api.BoardsApi
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.BoardConflictDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeepBoardRequestDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptBoardDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptBoardRevisionDto
import com.artiuillab.tieryourlife.feature.tier.data.repository.BoardOwnership
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardPicturePreviews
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
    private val bases = PublishedBases(preferences)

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
        val library = dao.libraryOf(account)
        val boards = library.boards
        unsentMarks(boards, records, fingerprintsOf(library), based = bases.behind(account, boards, records.keys))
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
        if (!preferences.notesLearned(account)) {
            runSuspendCatching { learnNotes(account, remote) }
                .onFailure { failure -> Timber.w(failure, "Not every kept text was read") }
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

    private fun agreesAlready(account: String, step: SyncStep.Remember, fingerprint: String?, record: BoardSyncEntity?): Boolean =
        writtenDownAsItStands(step, fingerprint, record) && agreements.standsFor(account, step.uid)

    private data class Carried(val carried: Int, val refused: Int, val refusal: BackupRefusal?)

    private suspend fun carryAll(steps: List<SyncStep>, fingerprints: Map<String, String>, account: String): Carried {
        val othersHere = dao.allBoards().filter { it.ownerUid != account }.mapTo(mutableSetOf()) { it.uid }
        val (ordered, replaced) = carryingOrder(steps, othersHere)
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

    private suspend fun afterTheBoards(account: String) {
        runSuspendCatching { pictures.pull(account, wantedPictures(account), stopped = { lock.stopAsked }) }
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
        val unlinked = unlinkedBoards(boards)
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
        val read = readAgain(dao.syncRecordsOf(account).filter { it.listUid in fingerprints && remote[it.listUid]?.deleted == false })
        read.forEach { (record, theirs) ->
            if (lock.stopAsked) return
            val incoming = theirs?.takeUnless { it.deleted } ?: return@forEach
            val pictureId = incoming.coverPictureId ?: return@forEach
            if (fingerprints[record.listUid] == record.fingerprint) {
                takeOver(account, incoming, planned = record.fingerprint)
            } else {
                dao.learnCover(record.listUid, images.pathFor(pictureId))
            }
        }
        if (read.none { it.second == null }) preferences.setCoverIdsLearned(account)
    }

    /**
     * A build before cards had words read past them, so a board it took down holds none here and a record saying the
     * two agree. What it read and what it wrote down then differ: each such board is read once more, and its words
     * are put on the cards, beside any written here since.
     */
    private suspend fun learnNotes(account: String, remote: Map<String, RemoteBoard>) {
        val read = readAgain(
            dao.syncRecordsOf(account).filter { it.remoteFingerprint != null && it.remoteFingerprint != it.fingerprint && remote[it.listUid]?.deleted == false },
        )
        read.forEach { (_, theirs) ->
            if (lock.stopAsked) return
            val incoming = theirs?.takeUnless { it.deleted } ?: return@forEach
            dao.together {
                val here = dao.boardByUid(incoming.uid)?.let { dao.itemsOf(it.id) }.orEmpty().associateBy { it.uid }
                incoming.tiers(images::pathFor).flatMap { it.items }.filter { it.note != null }.forEach { theirs ->
                    here[theirs.uid]?.let { ours -> joinedNotes(ours, theirs) }?.let { dao.updateItem(it) }
                }
            }
        }
        if (read.none { it.second == null }) preferences.setNotesLearned(account)
    }

    /** Each record's board as the account has it now; null where it did not come. */
    private suspend fun readAgain(records: List<BoardSyncEntity>): List<Pair<BoardSyncEntity, KeptBoardDto?>> {
        val gate = Semaphore(READS_AT_ONCE)
        return coroutineScope {
            records.map { record ->
                async { record to gate.withPermit { runSuspendCatching { api.board(record.listUid) }.getOrNull() } }
            }.awaitAll()
        }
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
    private suspend fun wantedPictures(account: String): List<String> = picturesToRestore(dao.libraryOf(account), images::pictureIdOf)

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
        val settled = starAgreement(board.star, there, record.favouriteChangedAt)
        val star = settled.star
        if (star != board.star) dao.replaceStar(board.id, star.at, star.changedAt, board.favouritedAt, board.favouriteChangedAt)
        when {
            // An edit since goes up with its own step next run, the star with it.
            settled.goesUp && fingerprintOf(board) == record.fingerprint ->
                send(account, board.uid, basedOn = record.revision, starOnly = true)
            settled.known != record.favouriteChangedAt -> dao.remember(record.copy(favouriteChangedAt = settled.known))
        }
    }

    private suspend fun settleBases(account: String): Int = bases.settle(
        account,
        dao.boardsOf(account),
        dao.syncRecordsOf(account),
        ::fingerprintOf,
        carryOn = { !lock.stopAsked && signedInAs() == account },
    ) { board, record -> send(account, board.uid, basedOn = record.revision, starOnly = true) }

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
            bases.sent(account, board)
            return sendCopies(account, kept, fingerprint, learned)
        }
        // Thrown rather than logged and returned: the run counts it as refused,
        // so the last-synced time stays put and the stuck banner can show.
        val refusal = refusalOf(answer)
        val theirs = refusal?.board?.takeIf { answer.code() == HTTP_CONFLICT } ?: throw refused(answer, refusal, board.title, tiers.size)

        val settled = when (conflictAnswer(theirs, fingerprint, starOnly, merged)) {
            ConflictAnswer.OursCameBack -> {
                val again = request(board, tiers, items, fingerprint, basedOn = theirs.revision).coverAsLearned(learned)
                keepTheLaterStar(account, board, theirs, fingerprint, again)
                true
            }
            ConflictAnswer.LeaveForNextRun -> true
            ConflictAnswer.TryMerge -> agreements.merge(account, theirs, ::settleText).also { merges ->
                if (merges) send(account, uid, basedOn = theirs.revision, merged = true)
            }
            ConflictAnswer.KeepBoth -> false
        }
        if (settled) return

        // Thrown away elsewhere meanwhile: ours was being sent because it
        // changed here, and that outweighs the delete.
        keepBeside(account, theirs)
        val second = api.keepAsSent(agreements, account, uid, request(board, tiers, items, fingerprint, basedOn = theirs.revision).coverAsLearned(learned))
        if (!second.isSuccessful) throw refused(second, refusalOf(second), board.title, tiers.size)
        second.body()?.let { kept ->
            remember(account, uid, kept.revision, fingerprint, accountStar = board.star.changedAt, side = BoardSide(board, tiers, items))
            bases.sent(account, board)
            sendCopies(account, kept, fingerprint, learned)
        }
    }

    /** [board] and [theirs] agree but for the star: each takes the later one, and a later one here goes up again. */
    private suspend fun keepTheLaterStar(account: String, board: TierListEntity, theirs: KeptBoardDto, fingerprint: String, again: KeepBoardRequestDto) {
        val here = board.star
        when (starOnBoth(here, theirs.star)) {
            StarOnBoth.TakeTheirs -> {
                val star = theirs.star
                dao.replaceStar(board.id, star.at, star.changedAt, board.favouritedAt, board.favouriteChangedAt)
                return remember(account, board.uid, theirs.revision, fingerprint, accountStar = theirs.favouriteChangedAt)
            }
            StarOnBoth.Agreed -> return remember(account, board.uid, theirs.revision, fingerprint, accountStar = theirs.favouriteChangedAt)
            StarOnBoth.SendOurs -> Unit
        }
        val answer = api.keepAsSent(agreements, account, board.uid, again)
        if (!answer.isSuccessful) throw refused(answer, refusalOf(answer), board.title, again.tiers.size)
        val kept = answer.body() ?: error("The account kept ${board.uid} but named no revision")
        remember(account, board.uid, kept.revision, fingerprint, accountStar = here.changedAt)
        bases.sent(account, board)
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
            bases.arrived(account, incoming.uid, incoming.publishedRevision)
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
            bases.arrived(account, uid, incoming.publishedRevision)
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

    private fun request(board: TierListEntity, tiers: List<TierEntity>, items: List<TierItemEntity>, fingerprint: String, basedOn: Int?) =
        keepRequest(board, tiers, items, fingerprint, basedOn, deviceName.current(), json, images::pictureIdOf)

    private fun keptTitleOf(item: TierItemEntity): String = keptCardTitle(item, images::pictureIdOf)

    private companion object {
        const val READS_AT_ONCE = 4

        /** For [remember]: this write tells nothing of the account's star. */
        const val UNHEARD = Long.MIN_VALUE

        /** The account copies up to 40 new pictures a write; the rest come with later writes or its daily upkeep. */
        const val COPY_ROUNDS = 3
    }
}

/** Every write goes through here: what it sends is kept first, so a lost answer is still known as ours. */
private suspend fun BoardsApi.keepAsSent(agreements: Agreements, account: String, uid: String, request: KeepBoardRequestDto): Response<KeptBoardRevisionDto> {
    agreements.sending(account, uid, request.fingerprint)
    return keep(uid, request)
}
