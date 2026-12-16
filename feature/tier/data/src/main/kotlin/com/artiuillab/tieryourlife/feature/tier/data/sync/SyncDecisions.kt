package com.artiuillab.tieryourlife.feature.tier.data.sync

import com.artiuillab.tieryourlife.feature.tier.data.local.entity.BoardSyncEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierListEntity
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptBoardDto
import com.artiuillab.tieryourlife.feature.tier.domain.sync.SyncStep
import java.util.UUID

/**
 * The uid [account]'s copy of [uid] takes when [uid] is another owner's board
 * here: the same on every run, so the Forget of [uid] can wait on that copy's Create.
 */
internal fun standInFor(account: String, uid: String): String =
    UUID.nameUUIDFromBytes("$account\n$uid".toByteArray()).toString()

/** Written down as it stands: every unchanged board was remembered again on each run (Codex AD32). */
internal fun writtenDownAsItStands(step: SyncStep.Remember, fingerprint: String?, record: BoardSyncEntity?): Boolean =
    record != null &&
        fingerprint != null &&
        record.revision == step.revision &&
        record.fingerprint == fingerprint &&
        record.remoteFingerprint == fingerprint

/** The steps in the order they are carried, and which of them wait on a copy's Create. */
internal data class CarryingOrder(val steps: List<SyncStep>, val replaced: Set<SyncStep>)

/**
 * A Forget of a uid another owner holds here goes last: its record was
 * left when this account's copy came down beside that board, and the
 * copy's Create is what stands in for it in the account. With that Create
 * refused, the old uid stays there until a run gets the copy up.
 */
internal fun carryingOrder(steps: List<SyncStep>, othersHere: Set<String>): CarryingOrder {
    val (replaced, rest) = steps.partition { it is SyncStep.Forget && it.uid in othersHere }
    return CarryingOrder(rest + replaced, replaced.toSet())
}

/** On its own copy; a copy from before copies were named after their uid cannot be told, so on any. */
internal fun waitsOnACreate(account: String, uid: String, createsFailed: Set<String>, boardsHere: Set<String>): Boolean {
    val standIn = standInFor(account, uid)
    return if (standIn in boardsHere) standIn in createsFailed else createsFailed.isNotEmpty()
}

/**
 * What is here and not yet in the account, one mark per thing: an edit, a
 * star, a base learned from an Update ([based]: due at once, another device
 * edits from it, QA 14.12), and a board gone from here.
 */
internal fun unsentMarks(
    boards: List<TierListEntity>,
    records: Map<String, BoardSyncEntity>,
    fingerprints: Map<String, String>,
    based: List<TierListEntity>,
): Set<String> {
    val changed = boards.mapNotNull { board ->
        val now = fingerprints.getValue(board.uid)
        "${board.uid}:$now".takeIf { records[board.uid]?.fingerprint != now }
    }
    val starred = boards.mapNotNull { board ->
        val record = records[board.uid] ?: return@mapNotNull null
        "${board.uid}:star:${board.star.changedAt}".takeIf { board.star.isNewerThan(record.favouriteChangedAt) }
    }
    val here = boards.mapTo(mutableSetOf()) { it.uid }
    val gone = records.keys.filterNot { it in here }.map { "$it:gone" }
    return (changed + starred + based.map { "${it.uid}:base:${it.publishedRevision}" } + gone).toSet()
}

/** Boards that may have lost their published list: a board was ever published only with a section chosen. */
internal fun unlinkedBoards(boards: List<TierListEntity>): Set<String> = boards
    .filter { it.publishedId == null && it.rankingOf == null && it.deletedAt == null && it.category != null }
    .mapTo(mutableSetOf()) { it.uid }

/** An agreed board's star: the later of the two, the account's star as last known, and whether ours goes up. */
internal data class StarAgreement(val star: BoardStar, val known: Long?) {
    val goesUp: Boolean get() = star.isNewerThan(known)
}

internal fun starAgreement(here: BoardStar, there: BoardStar, recorded: Long?): StarAgreement =
    StarAgreement(laterStar(here, there), listOfNotNull(recorded, there.changedAt).maxOrNull())

/** Boards that agree but for the star. */
internal enum class StarOnBoth { TakeTheirs, Agreed, SendOurs }

internal fun starOnBoth(here: BoardStar, there: BoardStar): StarOnBoth = when {
    laterStar(here, there) != here -> StarOnBoth.TakeTheirs
    !here.isNewerThan(there.changedAt) -> StarOnBoth.Agreed
    else -> StarOnBoth.SendOurs
}

/** What a write refused for a newer revision in the account does next. */
internal enum class ConflictAnswer {
    /** Our own board coming back: the last write's answer never arrived; same content, so the missed number is taken, the star settled. */
    OursCameBack,

    /** A star alone is no reason for a second board: the edit elsewhere comes first, next run. */
    LeaveForNextRun,

    /** Edited on both sides: merged if the two can be, and sent again. */
    TryMerge,

    /** Theirs kept beside ours, and ours sent over it. */
    KeepBoth,
}

internal fun conflictAnswer(theirs: KeptBoardDto, fingerprint: String, starOnly: Boolean, merged: Boolean): ConflictAnswer = when {
    !theirs.deleted && theirs.fingerprint != null && theirs.fingerprint == fingerprint -> ConflictAnswer.OursCameBack
    starOnly -> ConflictAnswer.LeaveForNextRun
    !merged -> ConflictAnswer.TryMerge
    else -> ConflictAnswer.KeepBoth
}
