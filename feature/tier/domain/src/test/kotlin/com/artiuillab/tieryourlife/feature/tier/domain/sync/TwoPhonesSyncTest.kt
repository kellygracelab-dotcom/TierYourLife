package com.artiuillab.tieryourlife.feature.tier.domain.sync

import org.junit.Assert.assertEquals
import org.junit.Test

/** An app from before quick sort counts its game without `sorted`, so two phones never agree on one board's fingerprint. */
class TwoPhonesSyncTest {

    private val newer = Phone("new")
    private val older = Phone("old")
    private var kept: RemoteBoard? = null
    private var keptContent = ""
    private var sends = 0

    @Test
    fun `a board counted differently is sent once for each change, not to and fro`() {
        newer.content = "game 1"
        settle()
        assertEquals(1, sends)
        assertEquals("game 1", older.content)

        older.content = "game 2"
        settle()
        assertEquals(2, sends)
        assertEquals("game 2", newer.content)
    }

    @Test
    fun `the older app updated sends its board once more at most`() {
        newer.content = "game 1"
        settle()
        older.content = "game 2"
        settle()

        older.app = "new"
        settle()
        assertEquals(3, sends)
        assertEquals("game 2", newer.content)
    }

    /** Both phones take turns, and then neither has anything left to carry. */
    private fun settle() {
        repeat(TURNS) { listOf(newer, older).forEach { phone -> stepsOf(phone).forEach { carry(it, phone) } } }
        assertEquals(emptyList<SyncStep>(), listOf(newer, older).flatMap(::stepsOf).filterNot { it is SyncStep.Remember })
    }

    private fun carry(step: SyncStep, phone: Phone) = when (step) {
        is SyncStep.Create, is SyncStep.Update -> {
            sends++
            keptContent = phone.content
            val sent = RemoteBoard(BOARD, revision = (kept?.revision ?: 0) + 1, deleted = false, fingerprint = phone.fingerprint)
            kept = sent
            phone.agree(sent.revision, phone.fingerprint)
        }

        is SyncStep.Adopt, is SyncStep.Restore -> {
            phone.content = keptContent
            phone.agree(checkNotNull(kept).revision, kept?.fingerprint)
        }

        is SyncStep.Remember -> phone.agree(step.revision, phone.fingerprint)

        else -> error("not expected here: $step")
    }

    private fun stepsOf(phone: Phone): List<SyncStep> = planSync(
        local = if (phone.content.isEmpty()) emptyList() else listOf(LocalBoard(BOARD, phone.fingerprint)),
        remote = listOfNotNull(kept),
        synced = listOfNotNull(phone.record),
    )

    private class Phone(var app: String) {
        var content = ""
        var record: SyncedBoard? = null
        val fingerprint: String get() = "$app:$content"

        fun agree(revision: Int, remote: String?) {
            record = SyncedBoard(BOARD, revision, fingerprint, remote)
        }
    }

    private companion object {
        const val BOARD = "board-1"
        const val TURNS = 5
    }
}
