package com.artiuillab.tieryourlife.feature.tier.data.sync

import com.artiuillab.tieryourlife.feature.tier.data.local.entity.BoardSyncEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierListEntity
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptBoardDto
import com.artiuillab.tieryourlife.feature.tier.domain.sync.SyncStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The sync run's decisions, without the database or the account around them. */
class SyncDecisionsTest {

    @Test
    fun aRemember_isSkippedOnlyWhenTheRecordSaysExactlyThat() {
        val step = SyncStep.Remember("b", revision = 3)
        val record = record("b", revision = 3, fingerprint = "f", remote = "f")

        assertTrue(writtenDownAsItStands(step, "f", record))
        assertFalse(writtenDownAsItStands(step, "f", null))
        assertFalse(writtenDownAsItStands(step, null, record))
        assertFalse(writtenDownAsItStands(step, "f", record.copy(revision = 2)))
        assertFalse(writtenDownAsItStands(step, "g", record))
        assertFalse(writtenDownAsItStands(step, "f", record.copy(remoteFingerprint = null)))
    }

    @Test
    fun aForgetOfAnotherOwnersUid_goesLast_andWaitsOnItsCopy() {
        val forgetTheirs = SyncStep.Forget("theirs")
        val forgetMine = SyncStep.Forget("mine")
        val create = SyncStep.Create("copy")

        val order = carryingOrder(listOf(forgetTheirs, forgetMine, create), othersHere = setOf("theirs"))

        assertEquals(listOf(forgetMine, create, forgetTheirs), order.steps)
        assertEquals(setOf<SyncStep>(forgetTheirs), order.replaced)
    }

    @Test
    fun aForget_waitsOnItsOwnCopysCreate_orOnAnyWhenTheCopyCannotBeTold() {
        val copy = standInFor("acc", "theirs")

        assertTrue(waitsOnACreate("acc", "theirs", createsFailed = setOf(copy), boardsHere = setOf(copy)))
        assertFalse(waitsOnACreate("acc", "theirs", createsFailed = setOf("other"), boardsHere = setOf(copy)))
        // A copy from before copies were named after their uid: any failed Create holds it.
        assertTrue(waitsOnACreate("acc", "theirs", createsFailed = setOf("other"), boardsHere = emptySet()))
        assertFalse(waitsOnACreate("acc", "theirs", createsFailed = emptySet(), boardsHere = emptySet()))
    }

    @Test
    fun theStandIn_isTheSameEveryRun_andDiffersByAccount() {
        assertEquals(standInFor("acc", "b"), standInFor("acc", "b"))
        assertFalse(standInFor("acc", "b") == standInFor("other", "b"))
    }

    @Test
    fun unsent_marksEdits_stars_bases_andBoardsGoneFromHere() {
        val edited = board("edited")
        val starred = board("starred").copy(favouritedAt = 50, favouriteChangedAt = 50)
        val same = board("same")
        val records = mapOf(
            "edited" to record("edited", fingerprint = "old"),
            "starred" to record("starred", fingerprint = "s", favouriteChangedAt = 10),
            "same" to record("same", fingerprint = "x"),
            "gone" to record("gone", fingerprint = "g"),
        )
        val fingerprints = mapOf("edited" to "new", "starred" to "s", "same" to "x")
        val based = same.copy(publishedId = "p", publishedRevision = 7)

        val marks = unsentMarks(listOf(edited, starred, same), records, fingerprints, based = listOf(based))

        assertEquals(setOf("edited:new", "starred:star:50", "same:base:7", "gone:gone"), marks)
    }

    @Test
    fun unsent_aBoardNeverSent_isAnEdit() {
        assertEquals(setOf("new:f"), unsentMarks(listOf(board("new")), emptyMap(), mapOf("new" to "f"), based = emptyList()))
    }

    @Test
    fun unlinked_isABoardOnceAbleToBePublished_thatClaimsNothing() {
        val boards = listOf(
            board("filed").copy(category = "games"),
            board("unfiled"),
            board("out").copy(category = "games", publishedId = "p"),
            board("ranking").copy(category = "games", rankingOf = "r"),
            board("trashed").copy(category = "games", deletedAt = 1),
        )

        assertEquals(setOf("filed"), unlinkedBoards(boards))
    }

    @Test
    fun anAgreedStar_takesTheLater_andGoesUpOnlyWhenOursIsNews() {
        val ours = BoardStar(at = 100, changedAt = 100)
        val theirs = BoardStar(at = null, changedAt = 40)

        val settled = starAgreement(ours, theirs, recorded = 30)
        assertEquals(ours, settled.star)
        assertEquals(40L, settled.known)
        assertTrue(settled.goesUp)

        val behind = starAgreement(BoardStar(at = 1, changedAt = 20), theirs, recorded = 30)
        assertEquals(theirs, behind.star)
        assertEquals(40L, behind.known)
        assertFalse(behind.goesUp)
    }

    @Test
    fun boardsAgreeingButForTheStar_eachTakeTheLater() {
        assertEquals(StarOnBoth.TakeTheirs, starOnBoth(BoardStar(1, 10), BoardStar(null, 20)))
        assertEquals(StarOnBoth.Agreed, starOnBoth(BoardStar(1, 10), BoardStar(1, 10)))
        assertEquals(StarOnBoth.SendOurs, starOnBoth(BoardStar(1, 30), BoardStar(null, null)))
    }

    @Test
    fun aRefusedWrite_ourOwnBackFirst_thenAStarWaits_thenAMerge_thenBoth() {
        val same = KeptBoardDto(uid = "b", revision = 4, fingerprint = "f")
        val other = KeptBoardDto(uid = "b", revision = 4, fingerprint = "g")

        assertEquals(ConflictAnswer.OursCameBack, conflictAnswer(same, "f", starOnly = true, merged = true))
        // A marker is never our own board, whatever it claims.
        assertEquals(ConflictAnswer.TryMerge, conflictAnswer(same.copy(deleted = true), "f", starOnly = false, merged = false))
        assertEquals(ConflictAnswer.LeaveForNextRun, conflictAnswer(other, "f", starOnly = true, merged = false))
        assertEquals(ConflictAnswer.TryMerge, conflictAnswer(other, "f", starOnly = false, merged = false))
        assertEquals(ConflictAnswer.KeepBoth, conflictAnswer(other, "f", starOnly = false, merged = true))
    }

    private fun board(uid: String) = TierListEntity(title = uid, uid = uid)

    private fun record(uid: String, revision: Int = 1, fingerprint: String, remote: String? = fingerprint, favouriteChangedAt: Long? = null) =
        BoardSyncEntity(account = "acc", listUid = uid, revision = revision, fingerprint = fingerprint, syncedAt = 0, remoteFingerprint = remote, favouriteChangedAt = favouriteChangedAt)
}
