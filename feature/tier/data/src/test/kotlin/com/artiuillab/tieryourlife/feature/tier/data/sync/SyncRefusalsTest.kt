package com.artiuillab.tieryourlife.feature.tier.data.sync

import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.BoardConflictDto
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BackupRefusal
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

/** What the account turning a board away says, in the words the banner keeps. */
class SyncRefusalsTest {

    @Test
    fun tooLarge_isToldApartByWhatTheAccountNamed() {
        assertEquals(BackupRefusal.Reason.TooManyTiers, reasonOf(413, BoardConflictDto(error = "Too many tiers")))
        assertEquals(BackupRefusal.Reason.TooManyTrashed, reasonOf(413, BoardConflictDto(error = "Too many items in the trash")))
        assertEquals(BackupRefusal.Reason.TooManyCards, reasonOf(413, BoardConflictDto(error = "Too many items")))
        assertEquals(BackupRefusal.Reason.TooLarge, reasonOf(413, null))
    }

    @Test
    fun tooManyTiers_isAlsoToldByTheBoard_whateverTheWords() {
        val refused = refused(answer(413), null, "Films", tierCount = 100)
        assertEquals(BackupRefusal.Reason.TooManyTiers, (refused as RefusedByAccount).refusal.reason)
    }

    @Test
    fun aFullAccount_andAWriteNotAccepted_areSaid_anythingElseIsTriedAgain() {
        assertEquals(BackupRefusal.Reason.TooManyBoards, reasonOf(409, BoardConflictDto(code = "TOO_MANY_BOARDS")))
        assertEquals(BackupRefusal.Reason.NotAccepted, reasonOf(400, null))
        assertTrue(refused(answer(500), null, "Films", tierCount = 3) is HttpException)
        assertTrue(refused(answer(409), BoardConflictDto(code = "OTHER"), "Films", tierCount = 3) is HttpException)
    }

    @Test
    fun aRefusal_keptAsText_readsBackTheSame() {
        val refusal = BackupRefusal(boardTitle = "Films\nand more", reason = BackupRefusal.Reason.TooManyCards)

        assertEquals(refusal, backupRefusalOf(refusal.encoded()))
        assertNull(backupRefusalOf(null))
        assertNull(backupRefusalOf("NoSuchReason\nFilms"))
        assertNull(backupRefusalOf("TooLarge"))
    }

    private fun reasonOf(code: Int, refusal: BoardConflictDto?): BackupRefusal.Reason {
        val failure = refused(answer(code), refusal, "Films", tierCount = 3)
        val byAccount = failure as RefusedByAccount
        assertEquals("Films", byAccount.refusal.boardTitle)
        return byAccount.refusal.reason
    }

    private fun answer(code: Int): Response<Unit> = Response.error(code, "".toResponseBody())
}
