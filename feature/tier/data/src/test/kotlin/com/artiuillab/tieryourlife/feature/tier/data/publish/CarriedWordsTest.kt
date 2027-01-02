package com.artiuillab.tieryourlife.feature.tier.data.publish

import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.FakePublishedNotes
import com.artiuillab.tieryourlife.feature.community.domain.model.ListNotes
import com.artiuillab.tieryourlife.feature.community.domain.model.NotesToSend
import com.artiuillab.tieryourlife.feature.community.domain.repository.CarryRequest
import com.artiuillab.tieryourlife.feature.community.domain.repository.Published
import com.artiuillab.tieryourlife.feature.tier.data.sync.Connection
import com.artiuillab.tieryourlife.feature.tier.domain.RecordingTierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardNote
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.sync.OwnPictures
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** An Update finished by a later process shows the words its tap sent, or does not go. */
@OptIn(ExperimentalCoroutinesApi::class)
class CarriedWordsTest {

    private val boards = Boards()
    private val notes = FakePublishedNotes(ListNotes(version = 3, show = true, out = mapOf("a" to "Words")))

    @Test
    fun theWordsOfTheTap_goAgainAfterTheAppWasClosed() = runTest {
        val note = tappedThenClosed()
        val later = Process(this)
        later.carrier.resume(note)
        advanceUntilIdle()

        assertEquals(mapOf("a" to "Words, rewritten"), later.community.sent.single()?.cards)
    }

    @Test
    fun whatIsKeptForLater_isASeal_notTheWords() = runTest {
        val note = tappedThenClosed()

        assertNotNull(note.words)
        assertFalse("Words" in note.toString())
        assertFalse("Words" in note.toData().toString())
        assertEquals(note, note.toData().toNote())
    }

    @Test
    fun wordsChangedSince_waitForTheNextTap() = runTest {
        val note = tappedThenClosed()
        boards.board = films("Something else entirely")

        assertNothingGoes(note)
    }

    @Test
    fun turnedOffSince_nothingGoes() = runTest {
        val note = tappedThenClosed()
        notes.server = notes.server.withChoice(4, show = false, hidden = emptySet())

        assertNothingGoes(note)
    }

    @Test
    fun theChoiceNotHeard_nothingGoes() = runTest {
        val note = tappedThenClosed()
        notes.failure = java.io.IOException("offline")

        assertNothingGoes(note)
    }

    @Test
    fun anUpdateWithNoWords_neverPicksAnyUp() = runTest {
        val note = tappedThenClosed(words = null)
        val later = Process(this)
        later.carrier.resume(note)
        advanceUntilIdle()

        assertEquals(1, later.community.sent.size)
        assertNull(later.community.sent.single())
    }

    private fun TestScope.tappedThenClosed(words: NotesToSend? = NotesToSend.update(boards.board, notes.server)): BackupNote {
        val before = Process(this)
        before.community.waitFor = CompletableDeferred()
        before.carrier.send(CarryRequest(boards.board, OWNER, notes = words))
        runCurrent()
        before.life.cancel()
        return before.kept.single()
    }

    private suspend fun TestScope.assertNothingGoes(note: BackupNote) {
        val later = Process(this)
        later.carrier.resume(note)
        advanceUntilIdle()
        assertTrue(later.community.sent.isEmpty())
        assertEquals(listOf(BOARD), later.dropped)
    }

    private inner class Process(scope: TestScope) {
        val life = Job()
        val community = Community()
        val kept = mutableListOf<BackupNote>()
        val dropped = mutableListOf<Long>()
        private val backup = object : CarryBackup {
            override fun keep(note: BackupNote) {
                kept += note
            }
            override fun drop(boardId: Long) {
                dropped += boardId
            }
        }
        val carrier = BackgroundPublishCarrier(
            boards, community, FakeAccountRepository(FakeAccountRepository.signedIn), FakeAppPreferences(), NoPictures, Online, backup, NoLookout,
            CoroutineScope(scope.coroutineContext + life), BackgroundPublishCarrier.Pauses(), notes = notes,
        )
    }

    private class Community : FakeCommunityRepository() {
        val sent = mutableListOf<NotesToSend?>()
        var waitFor: CompletableDeferred<Result<Published>>? = null

        override suspend fun publishOwned(list: TierList, expectedOwnerUid: String, updateKey: String?, notes: NotesToSend?): Result<Published> {
            sent += notes
            return waitFor?.await() ?: Result.success(Published("pub-1", "fp"))
        }
    }

    private class Boards(var board: TierList = films("Words, rewritten")) : TierRepository by RecordingTierRepository() {
        override suspend fun getTierListById(id: Long): TierList? = board.takeIf { it.id == id }
    }

    private object NoLookout : StrayLookout {
        override fun watch(owner: String, boardUid: String) = Unit
    }

    private object Online : Connection {
        override val available: Flow<Unit> = emptyFlow()
        override fun unmetered(): Boolean = true
        override fun online(): Boolean = true
    }

    private object NoPictures : OwnPictures {
        override fun pictureIdOf(imageUrl: String?): String? = null
        override suspend fun sendNow(pictureIds: List<String>): Set<String> = emptySet()
    }

    private companion object {
        const val BOARD = 7L
        val OWNER = (FakeAccountRepository.signedIn as Account.SignedIn).recordKey

        fun films(words: String) = TierList(
            id = BOARD,
            uid = "board-uid",
            title = "Films",
            publishedId = "pub-1",
            tiers = listOf(Tier(1, "S", "#111111", "#EEEEEE", listOf(TierItem(id = 1, title = "Alien", imageUrl = null, uid = "a", note = CardNote(words, 1, 1))))),
        )
    }
}
